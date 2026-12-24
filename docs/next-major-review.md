# Glass next major update review

## Executive summary

Ranked by the difference a household is likely to notice. Treat transport security, diagnostic privacy, update integrity and redistribution evidence as public release gates regardless of rank.

| Rank | Change | Expected outcome |
| --- | --- | --- |
| 1 | Measure and protect forward playback time [1] | Fewer interruptions on variable Wi-Fi without exhausting the Stick's heap |
| 2 | Recover a stalled request at the playhead [2] | No missing scenes or indefinite spinner when the buffer empties |
| 3 | Use device and network evidence in autoplay [3] | More first choices and subsequent episodes actually play |
| 4 | Route errors to the right recovery [4] | Expired links get replaced, decoder failures get a compatible player |
| 5 | Preserve resume and match episode artwork [5–6] | Continue Watching opens the expected episode at the right point |
| 6 | Make Up and Back predictable [10–11] | Family members can reach the menu and return to their card |
| 7 | Bound refresh-rate detection [7] | Less blank-screen time before the first frame |
| 8 | Protect addon credentials and viewing data [16–18] | Users can trust setup, playback and support reports |
| 9 | Make first launch escapable and validate sources [12] | An offline TV or subtitle-only addon no longer strands a new user |
| 10 | Validate updates before offering installation [19–20] | A 32-bit Stick gets an installable build without competing with a movie |

**Scope.** Static review of Glass 0.7.1, `glass-main` at `196b460b4`. The branch advanced from 0.7.0 during review with only launcher banner assets and the version change, focusing on the full release variant. I inspected the shipped ExoPlayer class files as well as Kotlin, build configuration, CI, notices and the prior size audit. No device traces, live account tests, new APK measurements or reproduction of the reported stall. Timing and memory examples below are estimates. S means a local change, M a change across a few components, L a policy or architecture change requiring broader validation. Risk describes what the proposed change could break.

**Path key.** Kotlin paths start at `app/src/main/java/com/nuvio/tv/`. The prefix `full/` substitutes `app/src/full/java/com/nuvio/tv/`. For brevity `P/` means `ui/screens/player/`, `H/` means `ui/screens/home/`, and `S/` means `ui/screens/settings/` under the main root. Other repository paths are literal.

## Playback

### 1. Budget the seconds ahead of the playhead

**Impact high · Effort L · Risk high** — extra buffering can cause garbage collection, decoder allocation failures or process death on ARMv7.

**Evidence.** `data/local/PlayerSettingsDataStore.kt` (`playerSettings`, `migrateProfile`) defaults performance mode, custom buffering and parallel connections off. A migration can enable managed budgeting independently. In `P/PlayerRuntimeControllerInitialization.kt` (`initializePlayer`, lines 524–599) that flag only matters inside the custom branch. Fresh Exo playback uses the fork's default builder with 1.5 seconds retained from a keyframe. Check the actual profile and `BUFFER_GATE` before diagnosing an upgraded installation.

`app/build.gradle.kts` (`dependencies`) replaces stock Exo. In `app/libs/lib-exoplayer-release.aar` → `classes.jar` → `androidx.media3.exoplayer.DefaultLoadControl`, inspect `Builder.<init>`, `calculateTargetBufferBytes`, `getDefaultBufferSize` and `shouldContinueLoading`. The fork has 50 s minimum/maximum, 1 s startup, 2 s restart and time priority off. A selected video contributes 131,072,000 bytes, audio 13,107,200 and text another 131,072 if selected. Loading can stop at the byte target well before 50 s.

| Target and aggregate media rate | Gross media time | Approximate forward time with 1.5 s retained |
| --- | ---: | ---: |
| 137.5 MiB video + audio at 40 Mbps | 28.8 s | 27.3 s |
| 137.5 MiB video + audio at 80 Mbps | 14.4 s | 12.9 s |
| Hypothetical 200 MiB at 80 Mbps | 21.0 s | 19.5 s |

Use `bytes × 8 / bits per second`. The 10–20 s intuition is plausible. **The default here is track-based, independent of 2 GB physical RAM.** Retention shares allocations and can extend to a prior keyframe. Peak bitrate, sample queues and seek history change usable seconds. A full 12.9 s cushion at 80 Mbps lasts about 26 s if delivery falls to 40 Mbps. A finite buffer cannot cure a sustained deficit. Nothing here establishes a 20-minute trigger.

The alternatives matter. `S/MemoryBudget.kt` (`snapshotFor`) gives 174 MiB at a hypothetical 384 MiB heap and 100 MiB at 256 MiB. `initializePlayer` subtracts parallel overhead in managed mode. `core/player/BitrateAwareLoadControl.kt` (`calculateTargetBufferBytes`) returns the effective budget regardless of bitrate. Custom defaults include 15 s minimum, 45 s maximum, zero back buffer and a 50 MiB manual target. Time priority is **on**, so 15 s at 80 Mbps can require about 143 MiB even with a smaller target. The target is no hard memory ceiling. Native performance mode has a separate `P/NuvioExoPlayerPerformanceHelper.kt` (`buildLoadControl`) path.

**Fix.** Start with instrumentation in `initializePlayer`'s `onBandwidthEstimate`, `onLoadError`, `onDroppedVideoFrames` and state callbacks. Sample allocated bytes, actual buffered duration, bytes arriving per active transfer second, estimated consumption, heap headroom, GC, decoder, DV conversion, retries and time since first frame into a bounded local history. Distinguish a dry queue from a frozen renderer with data ahead.

Trial a managed preset using measured peak consumption over short windows. Aim for 15–20 s ahead when safe, trim rewind first on constrained heaps, reserve space for UI, parallel chunks and conversion, cap by tested heap headroom, and clamp minimum time to fit that cap with byte priority. Keep startup independent. Test a 3–5 s restart after repeated depletion. At 80 Mbps even 20 s forward costs ~191 MiB before rewind. Offer a smaller source when that cannot fit or delivery stays below consumption. Keep native mode opt-in. In `S/PlaybackBufferNetworkSettings.kt` (`PlaybackBufferNetworkSection`, `CustomBufferControls`) show one recommended preset and effective seconds, put overrides under Advanced and replace the back-buffer estimate based on back/max time with observed consumption.

**Device decision.** Run the same authorized 40 and 80 Mbps remuxes for at least 45 minutes on AFTKRT and Onn. Record OS, ABI, max heap, display and audio route. Compare fresh and migrated profiles, DV7 conversion and plain HEVC, local fast origin and debrid Wi-Fi. Inject 5/10/20 s interruptions near minute 20, then a sustained deficit. Compare first-frame p50/p95 across repeated starts, stalls/hour, stalled seconds, minimum forward time, peak Java/native memory, PSS, GC pauses and dropped frames. Reject a preset that trades rebuffering for kills, skipped content or a material startup regression.

### 2. Recover without seeking over a scene

**Impact high · Effort M · Risk medium** — a corrupt segment may still need an explicit skip.

**Evidence.** `P/PlayerRuntimeControllerInitialization.kt` (`onPlaybackStateChanged`) arms `P/PlayerRuntimeControllerObservers.kt` (`maybeScheduleStallWatchdog`). After 15 s without buffered-position advance, `P/PlayerStallWatchdogPolicy.kt` (`evaluate`) can seek to buffered edge + 250 ms, capped near end. At 10:00 with data to 10:08 this jumps to 10:08.25. With an empty buffer or unknown duration this watchdog has no such recovery. Other network timeouts can still fire.

**Fix.** Use monotonic time and track actual byte progress. For seekable VOD reopen once at the last confirmed position, then refresh the link or offer another source. Share a retry limit with [4]. Reserve skipping for explicit confirmation, handle live streams separately and cancel on stream change. Test empty, ahead, near-end, paused, live and slow-but-advancing fixtures, then interrupt Wi-Fi on both devices.

### 3. Select a stream the current setup can sustain

**Impact high · Effort L · Risk medium** — filenames lie and strict filtering can hide the only usable file.

**Evidence.** `core/player/StreamAutoPlaySelector.kt` (`isPlayable`, `selectAutoPlayStream`, `selectBingeGroupMatch`) accepts a direct URL immediately. First-stream takes the first eligible result and binge matching can precede source filters. `ui/screens/stream/StreamScreenViewModel.kt` (`loadStreams`, local `applySuccess`) also has early and remembered matches. `P/PlayerRuntimeControllerStreams.kt` (`selectEpisodeAutoPlayStream`) reuses the selector. These checks establish availability without testing decoder profile, HDR output, audio route or bandwidth. Manual is the default in `data/local/PlayerSettingsDataStore.kt`.

**Fix.** Apply one compatibility assessment before committing any automatic match. Respect explicit provider restrictions and P2P consent. Prefer cached/direct candidates with supported resolution, codec/profile, display or known DV conversion path, and a usable audio track. Compare size/runtime bitrate plus margin to recent sustained throughput. Keep unknowns visible and preserve user order within tiers. Show “Likely to buffer” or “HDR fallback” in the picker. Try one comparable alternate with resume after failure. Test early and late results, binge/regex and next episode with an incompatible first file, misleading labels and no metadata. Validate real DV profiles and passthrough on each HDMI chain.

### 4. Match recovery and the error screen to the failure

**Impact high · Effort M · Risk medium** — aggressive switching can repeat requests or lose track choices.

**Evidence.** `P/PlayerRuntimeControllerInitialization.kt` (`onPlayerError`) handles several specific failures, then calls engine failover before general retry. `P/PlayerRuntimeControllerEngineFailover.kt` (`maybeAutoSwitchInternalPlayerOnStartupError`) is gated, startup-only and one-shot, reopening the same URL and headers. It receives display text without a typed cause. Auto-switch defaults off in `data/local/PlayerSettingsDataStore.kt` (`playerSettings`). When enabled, an expired URL can waste a player switch. `P/PlayerRuntimeControllerErrorRecovery.kt` (`isPermanentHttpStatus`, `attemptAutoRetry`, `toDisplayMessage`) has useful HTTP hints but also emits decoder diagnostics, cause text and symbolic codes.

**Fix.** Classify before choosing an engine. Refresh an expired link once through its provider, honor rate limits, retry transient I/O at position, and use codec-specific recovery then one alternate engine for decode failures. Preserve language, pause and position on mid-playback switches. Show “This link expired. Choose another stream” with focus on the useful action and sanitized details behind a button. Test 403, 429, timeout, unsupported codec and failure of both engines with a single attempt ledger per play request.

### 5. Keep a resume checkpoint until playback confirms it

**Impact high · Effort M · Risk medium** — a delayed automatic seek can override a manual one.

**Evidence.** `P/PlayerRuntimeControllerObservers.kt` (`tryApplyPendingResumeProgress`, `retryCurrentStreamFromStartAfter416`) clears pending progress if the item is unseekable or a percentage-only target has no duration at application time. HTTP 416 explicitly schedules a restart from zero. `domain/model/WatchProgress.kt` (`resolveResumePosition`) can resolve the percentage once duration arrives. `P/PlayerRuntimeControllerInitialization.kt` (`initializePlayer`, `onPlaybackStateChanged`) consumes a positive initial target early and tries remaining progress at READY. Losing the pending seek is distinct from deleting persisted history.

**Fix.** Hold a session-scoped checkpoint through timeline changes and link renewal. Retry a valid range once after refreshing metadata. Suppress zero-position saves until acknowledged or the viewer selects Start over. Cancel on manual seek, episode change or confirmed live playback. Test percentage-only Trakt progress, late duration, 416 at 42 minutes, background/return and switching to mpv.

### 6. Stop mixing episodes in Continue Watching

**Impact medium · Effort S · Risk low** — a placeholder may briefly replace cached art.

**Evidence.** `H/HomeViewModelContinueWatching.kt` (`loadContinueWatchingPipeline`, lines 429–455) looks up enrichment by content ID. It checks season and episode for title and video ID but copies thumbnail, description and IMDb rating from the cached entry regardless. A newly resumed episode can inherit the previous episode's details while enrichment loads.

**Fix.** Key episode fields by canonical series and episode identity, sharing only series-level artwork and metadata. Test cached E3 plus live E4 with slow or failed enrichment and assert the initial card, details and play target all agree.

### 7. Put a short deadline on optional startup work

**Impact high · Effort M · Risk medium** — abandoning a useful display match can introduce judder or another HDMI blackout.

**Evidence.** `data/local/PlayerSettingsDataStore.kt` (`resolveFrameRateMatchingMode`) defaults to START_STOP. `P/PlayerRuntimeControllerAfrPreflight.kt` (`runAfrPreflightIfEnabled`) checks cache then allows up to 15 s for the HTTP probe within an 18 s total budget. `P/PlayerRuntimeControllerInitialization.kt` (`initializePlayer`) overlaps some work but awaits the job before Exo preparation or mpv initialization. Optional AUTO engine selection also joins metadata for up to 3 s in `resolveAutoInternalPlayerEngine` on ambiguous material. These are limits, not measured delays. `P/PlayerMediaSourceFactory.kt` (`probeMimeType`) uses local inference.

**Fix.** Time source selection, probing, mode change, prepare, first audio and first visible frame separately. Keep cache hits, trial a 2 s cold probe budget and cancel stale work before starting at the current display mode. Allow an explicit accuracy preference. Use available metadata immediately in AUTO. Device-test cold and warm 23.976/24/50/60 Hz starts, slow range responses, cancel and resume. Count blackouts as well as first-frame time.

### 8. Avoid recovering to a silent movie

**Impact high · Effort M · Risk medium** — unwanted downmix or repeated audio restarts.

**Evidence.** `P/PlayerRuntimeControllerInitialization.kt` (`onPlayerError`) also invokes the audio ladder on stuck playback without progress. `P/PlayerAudioFallbackPolicy.kt` (`nextStep`) and `P/PlayerRuntimeControllerErrorRecovery.kt` (`tryNextAudioFallbackStep`) can progress from safe audio and PCM to disabling audio for that URL. `initializePlayer` applies the disabled state when rebuilding.

**Fix.** Require evidence of audio failure before disabling a renderer. Prefer another decodable track in the requested language, then stereo PCM. Offer “Try another audio track” or “Change stream” before continuing silently. Clear the override on route change or explicit retry. Test TrueHD/DTS plus AC-3 alternate, TV speakers, AVR disconnect and a video-only stall on both devices.

### 9. Avoid rebuilding for unused styled subtitles

**Impact medium · Effort M · Risk high** — incorrect subtitle rendering or lost DV conversion.

**Evidence.** `P/PlayerRuntimeControllerTracks.kt` (`maybeAdjustLibassPipelineForTracks`) distinguishes selected ASS for video effects but uses the presence of any ASS/SSA track for desired libass use. When the requested pipeline differs it can release and reinitialize even with subtitles off. It explicitly guards DV effects and can drop libass for conversion. `P/PlayerRuntimeControllerInitialization.kt` (`prepareStreamStartSubtitles`) resets subtitle state on startup.

**Fix.** Where the extractor allows it, decide from selected or forced tracks before preparing, defer optional ASS setup until selected and coalesce pipeline changes into one position-preserving rebuild. Keep DV guards. On-device compare off, forced, styled ASS, PGS and late addon SRT, including language, delay and selection after a seek or engine switch. Count rebuilds and verify colors.

## Remote and first launch

### 10. Send Up at the top to the menu

**Impact high · Effort S · Risk medium** — intercepting every Up would trap focus in grids, dialogs and text fields.

**Evidence.** `MainActivity.kt` (`LegacySidebarScaffold`, `ModernSidebarScaffold`, around lines 1783 and 2186) opens the menu after failed horizontal movement toward the start edge. Modern Up expands the pill without assigning sidebar focus. `H/ModernHomeRowsList.kt` (`ModernHomeRowsList`) can consume first-row Up in preview for an expanded catalog, before the parent sees it.

**Fix.** Share a request-menu action that sets pending focus and opens the correct scaffold. Invoke it on unhandled Up from the topmost navigable content after checking for a valid target above. Have the expanded-row preview explicitly delegate that boundary. Restore the previous card on dismissal. Test both scaffolds, RTL, held keys, a header above row one, Search keyboard, Library filters and overlays. Verify on physical remotes.

### 11. Restore by stable key after rows arrive

**Impact high · Effort M · Risk medium** — late restoration could steal focus from someone already navigating.

**Evidence.** `H/HomeViewModelPresentationPipeline.kt` (`observeModernHomePresentationPipeline`) can emit only two or three catalog rows before a full presentation. `H/ModernHomeContent.kt` (`ModernHomeContent`, lines 459–488) falls back to the first row or index zero when a saved key is missing and marks restoration consumed before focus succeeds. This matters when returning to a partially rebuilt Home.

**Fix.** Keep the saved row/item request until the target is laid out and focused, the user moves, or loading settles with a bounded timeout. On removal use a nearby surviving item. Test Back from details/player with reordered catalogs, late Continue Watching, removed items and key input during loading.

### 12. Give setup a way out and test the source

**Impact high · Effort M · Risk low** — skipping setup could leave an empty Home.

**Evidence.** `ui/screens/onboarding/GlassOnboardingGate.kt` (`decideGlassOnboarding`, `hasNonDefaultAddon`, `currentGlassOnboardingStep`) advances on a non-default URL, including a catalog-only source. `ui/screens/onboarding/GlassOnboardingScreen.kt` (`GlassOnboardingScreen`, `GlassAddonStep`, `GlassTraktStep`) consumes Back and offers Skip at Trakt. Someone without a working source has no equivalent first-step escape.

**Fix.** Offer “Set up later” with a persistent Home setup card, explain that Glass needs a source and Trakt is optional, and show whether the installed manifest offers streams. Give separate recovery for unreachable TV, invalid manifest and no playable results. Keep URL entry when QR fails. Test fresh offline launch, guest Wi-Fi isolation, subtitle-only addon, restart halfway and an existing configured profile.

## Speed, memory and package size

### 13. Remove the cold-start settings wait when diagnostics are disabled

**Impact medium · Effort S · Risk low** — asynchronous initialization can miss very early failures.

**Evidence.** `NuvioApplication.kt` (`onCreate`) calls `core/diagnostics/SentryInitializer.kt` (`start`, `applyEnabled`). The caller blocks on the first DataStore read via `runBlocking(Dispatchers.IO)` before the blank DSN check. The release workflow's `Write local.properties` step in `.github/workflows/glass-build.yml` supplies no DSN.

**Fix.** Return before reading settings for an empty DSN. When configured, observe consent asynchronously with explicit early-crash handling. Benchmark at least ten cold fullRelease launches per device to first focusable card, separating first installation from warm disk cache. Use startup traces before deferring other services.

### 14. Bound work generated by Home focus and detail fades

**Impact medium · Effort M · Risk medium** — stale ratings, visible artwork swaps or more GPU memory.

**Evidence.** With MDBList hero ratings enabled, `H/HomeViewModelMdbListBatchPrefetch.kt` (`batchFetchRatingsForRowAndNext`, `batchFetchRatingsForItems`, `onCatalogRowItemsChanged`) launches one async task per missing item across two rows plus independent arrivals. This is task fan-out even if downstream HTTP is limited. `H/HomeViewModelPresentationPipeline.kt` (`observeModernHomePresentationPipeline`) already debounces and builds off-main. `H/ModernHomeHero.kt` (`ModernHeroMediaLayer`) freezes art during enrichment but changes displayed state during composition. `ui/screens/detail/MetaDetailsScreen.kt` (`BackdropLayer`) reads animated alpha in composition for two potentially overlapping full-screen images. `NuvioApplication.kt` (`newImageLoader`) uses software bitmaps, four parallel bitmap decodes and a 15% cache tier at ≤2 GB.

**Fix.** Deduplicate ratings by provider ID, limit pending work to the visible window plus a few neighbors, cancel stale tasks and batch UI updates. Measure Home recompositions per held-key scroll and detail frames during a backdrop/trailer fade. Trial applying alpha during drawing and committing settled hero URLs in an effect. Keep existing image sizing and seed reuse. Compare two versus four decodes and trim nonvisible images on playback entry. At 1920×1080 one ARGB bitmap alone is ~7.9 MiB. Use Perfetto, image cache hits, GC and p95 frame time on ARMv7 before adopting changes.

### 15. Separate optional engines without losing debrid or fallback playback

**Impact medium · Effort L · Risk high** — removing providers can silently break saved setups.

**Evidence.** `docs/bloat-audit.md` (Ranked size decisions) measured prior compressed v7a / arm64 footprints in bytes. Intel removal has already landed. These figures are neither RAM nor guaranteed APK savings.

| Component | v7a / arm64 | Code evidence and decision |
| --- | ---: | --- |
| Plugin runtime | 995,109 / 1,209,116 | `full/core/build/AppFeaturePolicy.kt` hides plugins, but `data/repository/StreamRepositoryImpl.kt` (`captureSourceConfiguration`, `streamLocalPlugins`) reads manager state. Test a no-runtime implementation and migrate or warn existing users first. |
| P2P | 3,489,898 / 4,425,262 | `ui/screens/stream/StreamScreenViewModel.kt` (`enableP2p`) and `core/torrent/TorrentService.kt` (`startStream`) retain a local engine. Isolate local peer transport from magnet-to-debrid resolution and test a build without native P2P. |
| mpv and assets | 15,884,689 / 16,467,520 | `P/PlayerRuntimeControllerMpv.kt` (`initializeMpvPlayer`) and `P/PlayerRuntimeControllerEngineFailover.kt` (`switchToInternalPlayerEngine`) serve real playback. Keep mpv in the supported release until an equivalent recovery path passes the device matrix. |

**Fix.** Build isolated comparisons under the same signing, R8 and ABI settings. Measure compressed and installed size, cold launch and source success independently. Exercise old profiles, direct HTTPS, cached magnets, uncached sources and an Exo-incompatible file. Avoid publishing ambiguous variants to the current ABI-only selector.

## Public release readiness

### 16. Verify public HTTPS connections

**Impact high · Effort M · Risk medium** — self-hosted servers with private certificates can stop working.

**Evidence.** `core/di/NetworkModule.kt` (`provideAddonPermissiveOkHttpClient`, `provideRetrofit`, `provideAddonApi`) wires a trust-all certificate manager and permissive hostname verifier into addon requests. `P/PlayerPlaybackNetworking.kt` (`createHttpClient`, `playbackHttpClient` interceptor) retries an SSL exception through a similarly permissive client without a local-host restriction. Public addon configuration and signed playback links can therefore travel without verified server identity. GitHub uses a separate validating client via `provideGitHubRetrofit`.

**Fix.** Use platform validation for public traffic, fail closed with an actionable message and support explicit host-scoped certificate trust for private servers. Never carry exceptions across redirects. Test valid, expired, wrong-host and private-CA fixtures for manifests, range requests and redirects. Verify no automatic unverified replay.

### 17. Give viewers a concrete data-sharing summary

**Impact high · Effort M · Risk medium** — withholding optional matching data can reduce subtitle accuracy.

**Evidence.** These are distinct recipients. Availability depends on configured services and user actions.

| Recipient | Data and code path |
| --- | --- |
| Phone and TV on the LAN | `ui/screens/addon/AddonManagerViewModel.kt` (`startQrMode`, `stopQrMode`) embeds the access key in a local HTTP URL. `core/server/AddonConfigServer.kt` (`serve`, `handleAddonUpdate`) checks authorization. The key controls access but HTTP gives no transport confidentiality for setup data. |
| Selected addon hosts | `data/repository/StreamRepositoryImpl.kt` (`getStreamsFromAddon`) sends type and video ID. `data/repository/SubtitleRepositoryImpl.kt` (`fetchSubtitlesFromAddon`, `buildExtraParams`) can include filename, size and video hash in the request path. |
| Direct debrid provider and playback origin | `data/remote/api/RealDebridApi.kt` (`addMagnet`, `unrestrictLink`) accepts magnets or links for authenticated resolution. `P/PlayerPlaybackNetworking.kt` (`createHttpDataSourceFactory`) handles media requests and supplied headers. An addon returning a resolved URL need not invoke Glass's direct API. |
| Connected tracking account | `data/remote/api/TraktApi.kt` (`scrobbleStart`, `scrobbleStop`) sends playback events to Trakt via `core/di/NetworkModule.kt` (`provideTraktRetrofit`). |
| Peers if enabled | `core/torrent/TorrentSettings.kt` (`settings`, `setP2pEnabled`) defaults local P2P off, upload preference on and cache size 2 GB. `app/src/main/res/values/strings.xml` (`p2p_consent_body`) warns of IP visibility but names Nuvio. |
| GitHub | `full/updater/UpdateRepository.kt` (`getLatestUpdate`) requests Glass release metadata from api.github.com, then `full/updater/ApkDownloader.kt` (`download`) retrieves a release asset. See [20] for background behavior. |

**Fix.** Put a concise disclosure beside setup and a persistent Privacy page listing provider, purpose, data, off switch and deletion instructions. Mark QR setup trusted-network-only, expire keys after inactivity and on dismissal, offer TV entry, and minimize addon fields until needed. Explain local uploading separately from debrid. Verify actual destinations with synthetic accounts in a release build, including disconnected profiles and opt-outs.

### 18. Make support useful without exposing the movie or credentials

**Impact high · Effort M · Risk medium** — overly broad removal can hide the cause of a stall.

**Evidence.** `app/build.gradle.kts` (`defaultConfig`, release build fields) and `.github/workflows/glass-build.yml` (`Write local.properties`) leave playback reports unconfigured in the shown workflow and supply no Sentry DSN. `P/PlayerRuntimeControllerPlaybackEvents.kt` (`submitPlaybackIssueReport`) assembles a report. `data/repository/PlaybackIssueReportRepository.kt` (`submit`, `toDto`, `rawLogLine`) rejects a blank base URL. When configured, it hashes URLs but includes title and raw event lines that bypass `cleanText` redaction. `data/remote/api/PlaybackIssueReportApi.kt` (`createPlaybackIssueReport`) posts to the configured host at `api/playback-reports`. Separately, `P/PlayerRuntimeControllerInitialization.kt` (`resolveCurrentStreamMimeType`) logs the full URL. This establishes exposure risk, not proof those log lines were uploaded.

`data/local/SentrySettingsDataStore.kt` (`isEnabled`, `enabled`) defaults true. With a DSN, `core/diagnostics/SentryInitializer.kt` (`applyEnabled`) clears request/user and disables screenshots and default PII, but exception strings and breadcrumbs still need review.

**Fix.** Offer “Show support summary” after a failure and from Settings after restart. Save a short rotating local record with build, ABI, engine, sanitized error class, codec, buffer trend, memory and recovery outcomes. Make it readable by phone photo or a compact offline QR. Exclude titles, filenames, account IDs, URLs, headers and free-form logs by default. Preview before sending, name the recipient and retention period, and request consent before enabling remote crash capture. Keep symbol files per release. Verify with fake signed links and tokens in exceptions, paths and raw events, offline mode, process death and an opt-out network check.

### 19. Reject incompatible and incomplete updates before installation

**Impact high · Effort M · Risk medium** — excessively strict selection could strand older installs.

**Evidence.** `full/updater/AbiSelector.kt` (`chooseBestApkAsset`) honors supported ABI order when possible but accepts a sole APK unconditionally and can fall back to the first known mismatch. `full/updater/UpdateRepository.kt` (`getLatestUpdate`) uses latest for stable and a list for beta. `full/updater/UpdateDownloadStore.kt` (`downloadedFileFor`, `download`, `pendingInstall`) checks optional size on cache reuse, records download success before equivalent initial verification and checks existence/version for pending installs. `full/updater/ApkInstaller.kt` (`install`) delegates to Android, which enforces signing compatibility. A bad selection can still cost a full download and a failed install.

**Fix.** Accept a known supported ABI or explicit compatible universal build, otherwise wait for a complete release. Download to a temporary file, validate size, published digest, package, version and signer lineage before atomic promotion, revalidate pending files and purge invalid copies. Keep Android's installer checks. Test a sole arm64 asset on v7a, missing splits, interrupted download, wrong signer and low storage. Install over signed 0.7.0 and 0.7.1 on both TVs, check actual `Build.SUPPORTED_ABIS` on Onn, cancel and retry the installer and verify profiles and watch progress survive.

### 20. Separate update notifications from background downloads

**Impact medium · Effort S · Risk low** — deferring downloads delays update availability.

**Evidence.** `full/updater/UpdatePreferences.kt` (`updateBannerEnabled`, `autoInstallEnabled`) defaults banners on and auto-install off. `full/updater/UpdateJobService.kt` (`schedulePeriodicCheck`, `checkAndDownload`, `installDownloaded`) schedules every 12 hours on any network and can download a newer unignored build with only banners enabled. Idle installation is separate. This is a possible source of contention, with no evidence it caused the reported stall.

**Fix.** Make “Notify me” metadata-only. Offer automatic download while idle and unmetered, defer during playback, and keep manual download available. Test a new release appearing during playback, dismissal, reboot and low space. Explain the system install permission and provide a manual fallback on Fire OS.

### 21. Protect the signing key and publish complete releases

**Impact high · Effort M · Risk medium** — changing signing automation can interrupt upgrades.

**Evidence.** `.github/workflows/glass-build.yml` (`build`, `Configure signing`, `Check release tag matches app version`, `Create release`) puts signing material in the build job environment. Fork PRs use disposable signing, same-repository PRs use the permanent key. Signature verification prints the certificate digest. Publishing can overwrite assets on an existing release. `README.md` (Glass releases) permits publishing before assets arrive. `app/build.gradle.kts` (`glassVersionCode`) strips prerelease suffixes, so successive betas and stable for the same numeric version share a code.

**Fix.** Use disposable keys for PRs. Restrict permanent signing to a protected release job, verify the expected public certificate fingerprint and package metadata for all three outputs, and retain a tested offline key backup. Stage and verify assets and checksums before publishing together. Avoid replacing released bytes under the same tag. Test beta-to-beta and beta-to-stable installs and reserve monotonically increasing codes before relying on unattended upgrades. Fail release builds with missing required integration configuration or explicitly disable those features.

### 22. Make Glass the unmistakable download and support destination

**Impact high · Effort S · Risk low** — changing compatibility identifiers can disrupt providers.

**Evidence.** `README.md` (header and Android TV APK link) sends visitors to NuvioMedia/NuvioTV releases while `full/updater/UpdateRepository.kt` (`getLatestUpdate`) uses Glass's owner/repo in `app/build.gradle.kts`. `core/di/NetworkModule.kt` (`provideOkHttpClient`) still identifies requests as Nuvio. Build defaults include nuvio.tv login and support links. `full/core/build/AppFeaturePolicy.kt` hides Support Nuvio. A configured fallback URL alone does not establish live traffic.

**Fix.** Lead with Glass's signed Releases, v7a instructions for AFTKRT, Onn ABI guidance, universal fallback, installer screenshots and Glass issue reporting. Audit reachable links in every release locale and disable unowned services unless explicitly supported. Keep upstream credits and stable application identity. Test provider compatibility before changing user agents.

### 23. Ship verifiable attribution and corresponding source

**Impact high · Effort M · Risk medium** — uncertain provenance may require replacing a binary before publication.

**Evidence.** `NOTICE` identifies the GPLv3 fork and points to in-app licensing. `S/LicensesAttributionsScreen.kt` (`glassLicenseItem`, `dataAttributionItems`, `playbackLicenseItems`) includes Glass and provider credits but the playback list contains ExoPlayer and libmpv links. `app/build.gradle.kts` (`dependencies`) consumes local forked AARs. `.github/workflows/glass-build.yml` (`Create release`) uploads APKs. A repository link and upstream project pages alone do not document which patches and build options produced each native binary.

**Fix.** Inventory actual release libraries including Media3 forks, FFmpeg, libass, mpv, libdovi, torrent and plugin components. Record exact source revisions, patches, build instructions, license texts, redistribution requirements and artifact hashes. Publish required corresponding source alongside each tag, add offline notices and verify provider branding and API terms for Glass. Have a second maintainer reconstruct the binaries from published material and review unresolved rights before shipping. This is a verification gap, not a legal conclusion.

## Suggested PR order

Each row is an independently reviewable change. Use the device baseline before changing playback defaults. Keep optional size experiments outside the release critical path.

| PR | Scope | Merge evidence |
| --- | --- | --- |
| 1 | Remove unsafe URL logging and add local support summary [18] | Synthetic credential redaction tests and offline recovery |
| 2 | Capture playback and startup baselines [1, 7] | Matched device traces with no behavior change |
| 3 | Validate addon and playback TLS [16] | Public and private certificate fixture matrix |
| 4 | Fix top-edge Up [10] | Remote tests across scaffolds and overlays |
| 5 | Restore focus after partial loads [11] | Delayed row, removed card and user interruption tests |
| 6 | Keep resume checkpoint through recovery [5] | Late timeline and range failure tests |
| 7 | Scope Continue Watching cache fields [6] | E3 → E4 offline regression fixture |
| 8 | Replace automatic stall skip [2] | Interrupted playback resumes without a jump |
| 9 | Classify errors and bound engine recovery [4] | Retry counts, retained position and actionable dialogs |
| 10 | Add compatibility ranking to automatic selection [3] | Same fixtures pass initial play and next episode |
| 11 | Trial managed forward-buffer preset [1] | 45-minute comparisons pass on both devices |
| 12 | Bound refresh-rate probe [7] | First-frame and display-mode comparison |
| 13 | Repair audio fallback [8] | Speaker and AVR route matrix |
| 14 | Coalesce subtitle rebuilds [9] | DV and styled subtitle fixtures |
| 15 | Add onboarding escape and source validation [12] | Offline and migrated setup walkthrough |
| 16 | Clarify provider consent and QR lifecycle [17] | Destination and expiry checks |
| 17 | Gate remote diagnostics and remove startup wait [13, 18] | Consent tests, symbolicated test crash and cold-launch traces |
| 18 | Limit Home ratings work [14] | Request counts and remote-scroll frame times |
| 19 | Optimize measured backdrop costs [14] | Before/after frame and memory traces |
| 20 | Harden signing and stage complete releases [21] | Protected dry run, known signer and upgrade sequence |
| 21 | Verify updater assets [19] | Negative fixtures and signed upgrades from 0.7.0 and 0.7.1 |
| 22 | Separate update download preferences [20] | No background APK transfer during playback |
| 23 | Correct Glass download and support paths [22] | Fresh install from README through first update |
| 24 | Publish release notices and source manifest [23] | Independent source and license check |
| 25 | Experiment with plugin removal [15] | Profile migration and measured split deltas |
| 26 | Experiment with local P2P removal [15] | Debrid regression suite and measured split deltas |
