# Glass fullRelease size and startup audit

**Scope** · [glass-main at b711ee375](https://github.com/josiahschimmel/GlassAndroid/commit/b711ee37598f450dbf0d506306013cab7feefdac) · Fire TV Stick 4K Max AFTKRT (32-bit ARMv7 userland) and Onn 4K Pro. Select APKs by supported Android ABI. Keep v7a for the Stick. Check `adb shell getprop ro.product.cpu.abilist` on the Onn before assuming arm64.

**Recommendation.** Remove x86 and x86_64 from both the split list and the universal APK. This removes **57,426,387 compressed native bytes** without removing any ARM library. Already split ARM downloads get zero benefit from dropping Intel. The remaining SAFE work is dead source cleanup. The best cold-start experiments are lazy client creation and skipping Sentry settings I/O when unconfigured. Both need device tests.

## CI measurements

[Baseline job](https://github.com/josiahschimmel/GlassAndroid/actions/runs/50287438251/job/155108815488) · [temporary read-only inventory](https://github.com/josiahschimmel/GlassAndroid/blob/a029d61db2ff585bd475ece025aae9858fc1a3a9/apk_inventory.py). The initial [main run](https://github.com/josiahschimmel/GlassAndroid/actions/runs/50285507545) timed out in TraktProgressServiceFailureTest. The diagnostic PR reran the unmodified app and tests on the same base with ZIP inspection after assembly. CI runs `:app:testFullReleaseUnitTest` then `:app:assembleFullRelease` under Java 17 with real DV flags. It verifies signatures, package metadata and required libraries. This baseline workflow uploaded only universal and arm64, so the report reads **all** outputs on the runner before upload. No artifact archive sizes are used.

**Base update.** During the audit [#11](https://github.com/josiahschimmel/GlassAndroid/pull/11) enabled the updater and added v7a uploads. The [0.7.0 glass-main build at a5e093682](https://github.com/josiahschimmel/GlassAndroid/actions/runs/50287887180/job/155110342979) measured **154,049,515 universal, 69,132,887 v7a and 71,063,745 arm64 bytes**. Use those totals for the [cleanup comparison](https://github.com/josiahschimmel/GlassAndroid/pull/14). The detailed tables here record the Phase 1 build before that independent change.

All numbers are bytes. Pairs give **ZIP payload / uncompressed** from Python ZipFile central directory entries (equivalent to `unzip -lv`). Totals are actual APK file lengths. ZIP headers, alignment, directory and signing block are the residual. DEX and resource categories are identical across the three APKs. Other entries include manifest and metadata. Legacy JNI packaging compresses libraries. Uncompressed sums are neither RAM nor total installed size.

| Component | universal | armeabi-v7a | arm64-v8a |
| --- | --- | --- | --- |
| **Signed APK** | 154,043,647 | 69,127,015 | 71,057,877 |
| lib/armeabi-v7a | 25,548,834 / 53,003,664 | 25,548,834 / 53,003,664 | — |
| lib/arm64-v8a | 27,479,802 / 62,540,096 | — | 27,479,802 / 62,540,096 |
| lib/x86 | 28,258,507 / 66,659,128 | — | — |
| lib/x86_64 | 29,167,880 / 71,773,344 | — | — |
| `classes*.dex` | 14,029,194 / 34,646,784 | 14,029,194 / 34,646,784 | 14,029,194 / 34,646,784 |
| resources.arsc | 7,919,444 / 7,919,444 | 7,919,444 / 7,919,444 | 7,919,444 / 7,919,444 |
| res/ | 18,016,560 / 19,005,413 | 18,016,560 / 19,005,413 | 18,016,560 / 19,005,413 |
| assets/ | 3,232,069 / 6,945,067 | 3,232,069 / 6,945,067 | 3,232,069 / 6,945,067 |
| Other entries | 233,903 / 855,284 | 233,903 / 855,284 | 233,903 / 855,284 |
| ZIP and signing overhead | 157,454 | 147,011 | 146,905 |

## Ranked size decisions

Ordered by compressed universal footprint. Only the Intel row measures entries removable in the SAFE ABI change. Rows overlap it. Other rows show current footprints. SAFE means no intended ARM behavior change, NEEDS TESTING requires a separate experiment, RISKY can lose playback, data or integrations.

| Change or footprint | Universal | v7a | arm64 | Risk | Decision |
| --- | --- | --- | --- | --- | --- |
| mpv and assets | 58,113,692 | 15,884,689 | 16,467,520 | RISKY | Would remove recovery and software playback. Separate plan below. |
| Drop both Intel ABIs | 57,426,387 | 0 | 0 | SAFE | ARM-only target. No x86 emulator build. |
| P2P | 16,276,398 | 3,489,898 | 4,425,262 | RISKY | Settings hidden, TorrentService still wired. |
| NextLib | 14,856,328 | 3,638,165 | 3,602,611 | RISKY | Keep frame-rate detection. |
| libass | 5,097,233 | 1,193,301 | 1,244,281 | RISKY | Keep styled subtitles. |
| Plugin runtime | 4,933,000 | 995,109 | 1,209,116 | RISKY | Only if installed plugin flows are replaced. |
| FFmpeg audio | 3,791,510 | 925,892 | 947,287 | RISKY | Required. |
| AV1 | 2,877,521 | 735,990 | 736,458 | NEEDS TESTING | Profile fallback first. |
| Dolby Vision | 2,857,294 | 643,834 | 697,287 | RISKY | Real bridge required. |
| C++ runtime | 1,783,504 | 400,909 | 454,850 | RISKY | Shared dependency, no independent saving. |
| MPEG-H | 1,342,156 | 317,661 | 328,140 | RISKY | Audio coverage. |
| Sentry | 1,108,515 | 245,203 | 277,481 | NEEDS TESTING | Evaluate an SDK-free build with working diagnostics settings. |
| IAMF | 397,829 | 87,854 | 97,873 | RISKY | Audio coverage. |
| Other JNI | 27,159 | 6,097 | 7,016 | NEEDS TESTING | Transitive libraries, no demonstrated unused entry. |
| Media3 allocator | 11,259 | 2,607 | 2,995 | RISKY | Used by fork. |

The separate x86 and x86_64 files are 71,836,259 and 72,745,792 bytes (144,582,051 less CI output, not additional user savings). Combined Intel libraries are 138,432,472 unpacked bytes. In AGP 8.13.2, ApplicationVariantFactory creates a universal output without a split filter. PackageAndroidArtifact.getAcceptedAbis falls back to the variant ABI filters there. Changing only splits.abi.include can leave prebuilt Intel JNI in universal. Share the two ARM names with ndk.abiFilters for APK builds. Preserve bundle behavior.

## Every native entry

Compressed / unpacked bytes by ABI from the universal APK, sorted by summed compressed size. The per-ABI totals reconcile to the split measurements. Risk follows the owning feature above.

| Library | Consumer | armeabi-v7a | arm64-v8a | x86 | x86_64 |
| --- | --- | --- | --- | --- | --- |
| libavcodec.so | mpv FFmpeg audio and video codecs | 6,055,042 / 11,639,864 | 6,174,687 / 12,145,968 | 6,359,457 / 13,913,624 | 7,016,921 / 16,374,448 |
| libnuvio_engine.so | TorrentService P2P session and streaming | 3,489,898 / 7,535,892 | 4,425,262 / 11,024,400 | 4,184,603 / 10,803,036 | 4,176,635 / 11,521,552 |
| libmediainfo.so | NextLib static FFmpeg, FrameRateUtils preflight probing | 3,638,165 / 7,511,480 | 3,602,611 / 8,136,288 | 3,814,131 / 9,403,588 | 3,801,421 / 9,365,960 |
| libmpv.so | mpv playback core, rendering and control | 2,330,965 / 5,243,976 | 2,413,306 / 5,805,512 | 2,525,039 / 5,943,432 | 2,496,974 / 5,957,632 |
| libavfilter.so | mpv FFmpeg filter graph | 1,568,193 / 3,453,344 | 1,805,170 / 4,270,696 | 1,945,521 / 4,733,280 | 2,061,952 / 5,321,944 |
| libavformat.so | mpv FFmpeg demux, protocols and mux | 1,639,910 / 3,208,980 | 1,625,580 / 3,460,200 | 1,722,335 / 3,520,104 | 1,667,956 / 3,580,576 |
| libasskt.so | Nuvio libass ASS/SSA subtitle rendering | 1,193,301 / 2,752,212 | 1,244,281 / 2,998,496 | 1,339,024 / 3,180,896 | 1,320,627 / 3,107,056 |
| libffmpegJNI.so | Media3 FFmpeg audio extension, including DTS | 925,892 / 1,683,720 | 947,287 / 1,814,080 | 951,181 / 1,851,424 | 967,150 / 1,956,184 |
| libconscrypt_jni.so | Conscrypt TLS provider for CloudStream | 637,270 / 1,279,936 | 818,001 / 2,099,504 | 904,100 / 2,254,740 | 967,380 / 2,501,448 |
| libgav1JNI.so | Media3 libgav1 AV1 video extension | 735,990 / 1,615,904 | 736,458 / 1,632,320 | 612,084 / 1,687,936 | 792,989 / 2,162,784 |
| libdovi_bridge.so | DV conversion bridge, real static libdovi on ARM | 643,834 / 1,253,864 | 697,287 / 1,749,736 | 788,897 / 1,798,088 | 727,276 / 1,798,352 |
| libxml2.so | XML support for libavformat | 555,294 / 1,265,516 | 568,371 / 1,375,024 | 582,971 / 1,343,756 | 592,805 / 1,379,176 |
| libswscale.so | mpv FFmpeg pixel conversion and scaling | 332,811 / 777,612 | 480,803 / 1,122,296 | 461,288 / 1,299,376 | 531,549 / 1,551,248 |
| libc++_shared.so | Shared C++ runtime including libasskt and mpv | 400,909 / 963,028 | 454,850 / 1,374,336 | 465,336 / 1,255,932 | 462,409 / 1,337,488 |
| libquickjs.so | QuickJS JavaScript plugin runtime | 357,839 / 562,676 | 391,115 / 815,480 | 437,202 / 865,260 | 420,093 / 886,472 |
| libmpeghJNI.so | Media3 MPEG-H audio extension | 317,661 / 760,736 | 328,140 / 796,296 | 350,364 / 843,800 | 345,991 / 854,408 |
| libavutil.so | mpv FFmpeg utilities | 324,599 / 649,576 | 321,439 / 732,240 | 327,532 / 740,600 | 349,523 / 888,472 |
| libsentry.so | Sentry native SDK | 239,933 / 505,236 | 271,519 / 773,984 | 298,221 / 795,816 | 275,286 / 758,272 |
| libiamf.so | IAMF audio implementation called by libiamfJNI | 85,762 / 183,516 | 95,494 / 222,720 | 104,928 / 236,004 | 102,457 / 240,352 |
| libswresample.so | mpv FFmpeg audio resampling | 45,078 / 90,120 | 43,346 / 96,696 | 49,608 / 108,944 | 55,582 / 137,896 |
| libplayer.so | mpv JNI entry points and surface glue | 11,239 / 24,384 | 12,968 / 34,576 | 12,599 / 29,388 | 12,939 / 33,280 |
| libsentry-android.so | Sentry Android native crash integration | 5,270 / 13,060 | 5,962 / 18,280 | 6,249 / 16,028 | 6,075 / 17,800 |
| libandroidx.graphics.path.so | AndroidX graphics path iteration | 4,064 / 7,252 | 4,386 / 10,096 | 4,782 / 9,284 | 4,614 / 10,760 |
| libavdevice.so | mpv FFmpeg device I/O | 3,183 / 7,152 | 3,475 / 9,216 | 3,617 / 8,048 | 3,690 / 9,248 |
| libmedia3_exoplayer_jni.so | Nuvio Media3 native allocator and sample queue | 2,607 / 5,344 | 2,995 / 7,816 | 2,761 / 6,124 | 2,896 / 7,664 |
| libdatastore_shared_counter.so | AndroidX DataStore multi-process shared version counter | 2,033 / 4,416 | 2,630 / 7,112 | 2,330 / 5,148 | 2,320 / 6,224 |
| libiamfJNI.so | Media3 IAMF audio bridge (full) | 2,092 / 4,868 | 2,379 / 6,728 | 2,347 / 5,472 | 2,370 / 6,648 |

### What removing mpv could save

The readelf DT_NEEDED graph starts at libplayer and libmpv. Count the ten exclusive entries libplayer, libmpv, libavcodec, libavdevice, libavfilter, libavformat, libavutil, libswscale, libswresample and libxml2. The mpv-android-lib 0.1.12 AAR also supplies cacert.pem (128,703 / 225,076) and subfont.ttf (2,889,672 / 6,365,592). NuvioMpvSurfaceView calls Utils.copyAssets. Assets count once per APK.

| APK | mpv-only native entries | With mpv assets once |
| --- | --- | --- |
| armeabi-v7a | 12,866,314 / 26,360,524 | 15,884,689 / 32,951,192 |
| arm64-v8a | 13,449,145 / 29,052,424 | 16,467,520 / 35,643,092 |
| x86 | 13,989,967 / 31,640,552 | 17,008,342 / 38,231,220 |
| x86_64 | 14,789,891 / 35,233,920 | 17,808,266 / 41,824,588 |
| universal | 55,095,317 / 122,287,420 | 58,113,692 / 128,878,088 |

On an ARM-only universal APK the same entries would account for 29,333,834 compressed bytes. These are exact removable entry payloads. Exclude libc++_shared even though the mpv AAR supplies it. **libasskt needs it** and a compatible provider must remain. NextLib embeds its own FFmpeg, libffmpegJNI does not link these libav libraries, and the DV static archive is inside the bridge. R8 changes, resource pooling, packaging overhead and replacement dependencies require an actual removal build to measure a net delta. No such build is part of this audit.

## Where playback depends on mpv

The default in `PlayerSettingsDataStore` is EXOPLAYER with extension priority 1 (on). The build excludes stock Media3 common, datasource, datasource-okhttp, extractor, exoplayer and HLS and supplies those six Nuvio AARs locally. The separate native Nuvio torrent engine is a different dependency.

**AUTO and failover are independent.** From `PlayerRuntimeControllerInitialization.resolveAutoInternalPlayerEngine`, HDR, HDR10+, DV or Dolby Vision hints win first and use Exo. Otherwise kitsu:, mal: and anilist: IDs go straight to MVP_PLAYER. Metadata can cost up to 3 s of waiting on the existing fetch. Anime genre or animation from Japan selects mpv, everything else Exo. Manual engine choice overrides this. `PlayerRuntimeControllerEngineFailover` allows one automatic switch in either direction before first frame when allowed and the separate auto-switch preference is on (default off). There is also a manual switch, including the fatal error action for decoder init/decoding failure, unsupported format, capability exceeded and unsupported container or manifest. See also `PlayerRuntimeControllerErrorRecovery` and `PlayerRuntimeControllerMpvEvents`.

There is **no extension-to-mpv routing table**. An MKV, MP4 or HLS URL can use either path. No filename suffix alone proves an exclusive decoder requirement. The following is the compatibility surface to preserve, including features with partial Exo equivalents.

- **Video and demux.** `MpvHi10pFallback` checks filename, description, name and URL for hi10 or 10-bit AVC/x264/H.264 without HEVC. It only applies within mpv and is opt-in. `NuvioMpvSurfaceView` forces gpu-next, hardware decoding off and hr-seek=no. A hardware HEVC Main10 decoder does not imply H.264 High 10. The packaged Media3 FFmpeg AAR contains only an audio renderer. Losing software High 10 is a real risk. mpv also has independent libavformat probing, FFmpeg software paths and hardware modes (auto-safe, direct, copy, legacy and disabled). Its hwdec list is H.264, HEVC, MPEG-4, MPEG-2 video, VP8, VP9 and AV1. That list is neither an exclusivity list nor a guarantee that every profile plays. Test unusual containers, broken indexes, mixed timestamps, alternate manifests and files exceeding hardware limits.
- **Subtitles.** Embedded and external/addon tracks, cached sub-add, forced/off/language selection and persistence across switches, native ASS/SSA styling and fonts, codepage handling, margins, size, outline, background, bold, position, shadow, SDH filtering and delay. Automatic sync on mpv analyzes container timing and can write and select a retimed external file. Exo has separate libass and sidecar paths. Compare complex karaoke, embedded fonts, RTL, SRT/WebVTT, bitmap subs and track changes after seeking.
- **Audio and transport.** AudioTrack/OpenSL ES, preferred tracks, volume boost, audio delay, Bluetooth channel policy, HTTP headers, CA file, demux cache limits (64 MiB each forward/back, limits rather than idle allocations), speed, pause/resume, keyframe versus exact seek, native chapter list versus Exo's HTTP Matroska probe, stream changes and startup watchdog. Test DTS/core/HD, TrueHD, E-AC-3, multichannel PCM and silent-track recovery on TV speakers, HDMI and Bluetooth.
- **Integration.** Surface recreation, aspect, frame-rate preflight, media session and remote controls, media info and statistics, server track mapping, party synchronization, resume position, progress, next episode, track restoration and error UI have engine-specific branches. See `PlayerRuntimeControllerMpv*`, `MpvMediaSessionPlayer`, `PlayerRuntimeControllerChapters`, `...AutomaticSubtitleSync`, `...EngineFailover`, `...Party` and `PlayerScreen`. External player handoff is separate.

### Future Exo-only PR — RISKY

1. Build an opt-in comparison variant first. On AFTKRT in a 32-bit process and the actual Onn firmware, replay the same URLs and local fixtures through both engines. Log time to first frame, dropped frames, AV drift, selected decoders, RSS, stalls, seeks, track changes, resume and errors. Include anime/High 10, HDR10+, Dolby Vision profiles and fallback, HLS/DASH, TS, MKV, MP4, authenticated streams, the subtitle/audio matrix above and failed Exo starts. Do not log tokens or URLs.
2. Keep Media3 forks, DV, NextLib, libass, FFmpeg audio and both ARM builds. Establish a tested replacement for High 10 and fallback-only streams or explicitly retain mpv. A hardware-only change or the FFmpeg **audio** renderer cannot cover High 10. Migrate AUTO/MVP_PLAYER preferences and in-flight overrides, replace switch/retry UI, remove engine-specific settings, session and track bridges only after parity. Keep external playback available.
3. Remove the mpv dependency, assets and matching keep rules only in that follow-up. Supply compatible shared C++ per ABI, check every ELF dependency and load libass on both devices. Coordinate the current CI requirement for libmpv separately. Rebuild signed APKs, compare exact deltas and retain the dual-engine release as rollback if any playback gate fails.

### Decoder decision

| Candidate | Fire TV Stick 4K Max (AFTKRT) | Onn 4K Pro | Decision |
|---|---|---|---|
| AV1 video | [Model report](https://github.com/edde746/plezy/issues/2643) identifies hardware AV1. [Profile](https://github.com/frederikemmer/MediaLyze/issues/162) ties AFTKRT to the 2nd gen Max. | [S905X4 report](https://github.com/yuliskov/SmartTube/issues/3610) and [playback observations](https://github.com/ClassicOldSong/moonlight-android/issues/316) support AV1 with client caveats. The [newer jarvis2 codec list](https://github.com/jellyfin/jellyfin-androidtv/issues/5609) separately shows c2.amlogic.av1.decoder. | NEEDS TESTING. Software generally unnecessary for supported Main 8/10-bit streams. Retain fallback for profile/size/driver failures. ARMv7 software 4K is unlikely to sustain real time. |
| MPEG-H 3D Audio | No verified hardware decoder | No verified hardware decoder | RISKY. Needed for MPEG-H-only tracks without a usable platform path. Rare incidence is not proof of absence. |
| IAMF immersive audio | No verified hardware decoder | No verified hardware decoder | RISKY. Keep for IAMF-only presentation and channel rendering. AV1 video support says nothing about IAMF. |
| FFmpeg audio | Required for Fire DTS decoding | Fallback and downmix coverage | RISKY. Retain unconditionally. The packaged decoder list in app/libs/README.md includes dca, mlp, TrueHD, AC-3 and E-AC-3. |

Hardware evidence comes from public reports. No device tests were run. Recheck MediaCodecList on the exact firmware for hardware acceleration and format support at the target profile, resolution and rate, verify the actual renderer selected and listen to the output. Do not equate passthrough with decoding. The fork's DefaultRenderersFactory class references Libgav1VideoRenderer, MpeghAudioRenderer, LibiamfAudioRenderer and FfmpegAudioRenderer by name. `HardwareVideoDecoderSelector` filters platform software choices only when hardware accepts the format. The extension path is separate. The full flavor adds IAMF and CI uses the FFmpeg AAR by default.

## What hidden features still cost

The table is ranked by **retained DEX instruction bytes** on this build. These are measured code footprints, not estimates of the APK delta if a feature is removed. The diagnostic used R8 mapping to match original class names (case-insensitive, first match) and summed 2 × code_item.insns_size per encoded method. This excludes strings, annotations, tables, resources and ZIP compression. Broad matches such as plugin, diagnostic and ktor also count unrelated classes containing those substrings. Inlining, obfuscation and merged classes can move costs between groups. A blank measurement means unisolated. Native totals below use compressed v7a / arm64 entry bytes and overlap the native inventory. Shared networking, DI, Compose, profile and image libraries are not charged to every row.

| Group | Instructions | Native v7a / arm64 | Risk | Reachability, dependencies and launch work |
| --- | --- | --- | --- | --- |
| Plugin runtime | 702,282 | 995,109 / 1,209,116 | RISKY | Settings and nav hidden. Saved scrapers and playback remain live. See below. |
| Account, profile and backend | 659,662 | — | RISKY | Supabase Auth/Postgrest/Storage/Realtime, Ktor OkHttp and serialization remain on startup and sync paths despite hidden management. |
| Sentry | 340,340 | 245,203 / 277,481 | NEEDS TESTING | Advanced toggle visible. Sentry Android SDK, NDK, interceptor and Gradle plugin remain. Blocking preference read at launch, no configured CI DSN. |
| Simkl | 258,656 | — | RISKY | Hidden Tracking row and source choices. Hilt registry, auth/sync storage, OkHttp, history writer, anime preference collector and authenticated refresh survive. |
| MDBList | 194,786 | — | RISKY | Tracking, source and integration rows hidden. Same registry, auth, library and progress paths via OkHttp. Resume refresh can run for old sessions. |
| Debrid | 150,144 | — | RISKY | Integration gate false. Provider clients, HTTP configuration and stream filters remain. No dedicated launch timer identified. |
| Jellyfin and Emby | 109,460 | — | RISKY | Content discovery gate hides server settings. HTTP catalog, stored connections, item resolution and state projection survive. |
| Debug settings and diagnostics | 83,840 | — | NEEDS TESTING | Release hides Debug, compose highlighter and member tier. The group includes live diagnostics. JankStats and stats HUD remain, runtime tracing and UI tooling are debug-only. No standalone debug launch screen. |
| P2P | 58,602 | 3,489,898 / 4,425,262 | RISKY | GLASS_SHOW_P2P_SETTINGS false, default off. TorrentService creates NuvioEngine on demand, not as a standing launch session. |
| Supporters, donations and membership | 17,368 | — | NEEDS TESTING | About and route gated off, including membership panel. Retrofit/Moshi wall and support link share networking. MainActivity still uses MemberAccessRepository for themes and avatars, reads cached access and schedules refresh. |
| Playback reports | 16,684 | — | RISKY | Advanced diagnostics toggle and player report actions reachable, default off. Empty CI URL blocks submission. Retrofit/Moshi also serves auth diagnostics. No report upload at startup. |

- **Plugin detail.** Full sets FEATURE_PLUGINS_ENABLED true even though AppFeaturePolicy hides the plugin route and autoplay choice. PluginDataStore defaults true. StreamRepositoryImpl, StreamScreenViewModel and PlayerRuntimeControllerStreams read stored state. PluginManager is injected by StartupSyncService. PluginRuntimeHooks stores application/activity context on launch. ExternalExtensionLoader defers Conscrypt provider installation, NiceHttp base client and 50 MiB disk-cache limit to first use. CloudStream v4.7.0, QuickJS, NiceHttp, Conscrypt, jsoup, Jackson Kotlin/databind and crypto-js are real dependencies. Also count 631,662 bytes of Jackson and 123,944 of jsoup instructions separately. A future disabled build needs no-op bindings, saved-state migration and regression tests for installed scrapers, shared cookies and stream discovery. Do not remove standard addons.
- **Other gates.** GLASS_SHOW_AUTH_QR_ON_FIRST_LAUNCH skips the initial QR screen. SettingsCatalog hides account, profiles and experience. NuvioNavHost still registers account, QR and profile routes. MainActivity retains onboarding, stored layouts, profile selection and PIN paths. Watch Party is conditional on availability, with auth collection on construction and session timers during use. GLASS_SHOW_APP_ICON_PICKER hides the picker, yet launcher activities still reference variant icons and banners. Keep these resources (NEEDS TESTING, no confirmed saving). Trailer playback (internal and external), IMDb logo, custom server connections and external playback keep-alive are enabled in full. Essential-mode UI restrictions do not prove dead code.
- **Updater boundary.** The full source set still includes the updater and JobService. AppFeaturePolicy disabled About updates and scheduling at the Phase 1 revision. After #11, MainActivity creates UpdateViewModel, which reads preferences and checks on release launch when the banner is enabled (default true). Job 10020 runs at a nominal 12 h interval with banner or auto-install enabled. 10022 requests a check now and 10021 handles eligible idle installs (auto-install default off). RISKY to prune, no savings claimed. Preserve attribution and licenses regardless of supporter UI.

## Cold start and idle on ARMv7

These are prioritized **estimates for profiling**. No TVs were attached. A 60 Hz frame is 16.7 ms. Budget roughly 1–6 frames (17–100 ms) for a cold class-heavy DI/client initialization and 0.3–2 frames (5–33 ms) per blocking cold preference read on slow flash. These are sensitivity ranges using frame budgets, not measured latencies, and the work overlaps. No cold-start or FPS improvement is attributed to smaller downloads.

| Priority and risk | Work traced | What to measure or change later |
|---|---|---|
| 1 · RISKY | NuvioApplication initializes MemoryBudget (heap and RAM) before super.onCreate. Hilt injects six fields there. StartupSyncService alone has 19 direct constructor dependencies including AuthManager, PluginManager, profile, addon, watch and library services. Auth/Postgrest transitively need SupabaseModule's blocking runBlocking(IO) client creation plus ServerConfigurationStore.loadActive(). ProfileManager starts seven eager state flows. | Largest synchronous candidate, 17–100 ms hypothesis. Measure first-use costs and defer nonessential sync dependencies with providers only after proving account, offline and profile correctness. Keep memory budget ordering. Singleton scope alone does not imply eager construction. |
| 2 · NEEDS TESTING | SentryInitializer.start blocks for enabled.first() on IO before checking the DSN, then collects changes. Default enabled, manifest auto-init false, no DSN in this workflow. Locale tag is read synchronously so attachBaseContext sees it. ImagePerformancePreferences opens prefs. | Test a blank-DSN fast return before the Sentry read (one 5–33 ms candidate), preserving configured builds. Measure locale separately, avoid moving it past first render. |
| 3 · NEEDS TESTING | MainActivity has 22 injected fields including the tracking registry, auth, profiles, membership, trailer pool and party. Startup waits for onboarding, layout, profile and tracking state. TrailerPlayerPool observes three settings flows. SimklAnimeIdPreferenceHolder starts a DataStore collector, ServerUserStateProjection collects catalog.detailsLoaded on IO. | Class loading and first emissions can compete with rendering. Trace first composition and first focus. The latter two collectors are event-driven, no network timer implied. |
| 4 · NEEDS TESTING | Coil builds on demand, uses software bitmaps, RGB565 by default, 15/20/25% heap tiers, 200 MiB disk limit and four parallel bitmap decodes. MainActivity starts JankStats and logs slow frames, re-enabling on resume. HeroCarousel has a 20 s initial delay then 10 s advances. AmbientSlideshow animates while shown, holds slides 10 s and polls empty state every 500 ms. | Profile allocations, GC and render thread while navigating and after idle. Compare lower decode concurrency and sampling jank logs, with image quality and time-to-poster gates. The disk limit is not resident memory. |
| 5 · RISKY | TraktProgressService merges an immediate refresh, signals and a 60 s ticker with failure backoff up to 10 min. Circuit, authorization, activity fingerprints and freshness control actual requests. Resume requests device registration, foreground sync, membership refresh and authenticated provider refresh. | Up to 60 base ticker wakeups/hour per live service. Measure requests versus no-op ticks, test lifecycle gating against Continue Watching and external-player return. |
| 6 · NEEDS TESTING | AndroidTvChannelSyncService.start checks Leanback and schedules persisted JobScheduler 10010 if absent (15 min, any network). Reconciles cached Continue Watching on IO, debounces changes, skips foreground updates and reconciles on background. Boot/initialize-programs requests immediate 10011. | Nominal four periodic opportunities/hour, OS batching applies. Check actual launcher support and binder work before suppressing. No direct WorkManager enqueue in app sources. ProfileInstaller is retained for baseline profiles. |
| 7 · NEEDS TESTING | StartupSyncService observes auth, pulls on FullAccount and cancels on sign-out. MainActivity starts/stops a 15 min surface timer with visibility. Foreground pulls have 2.5 s delay and 2 min minimum freshness interval. MemberAccessRepository eagerly observes state and checks staleness every 15 min, network gated on full account. | Four timer ticks/hour each when active. Distinguish logged-out wakeups from network calls. PluginSyncScheduler coalesces queued work, it is not a periodic poll. Pairing polls, torrent work and playback keep-alive depend on user activity. |

Use the existing NuvioStartupBenchmark (five cold iterations with baseline profile if available) and NuvioFrameMetricsBenchmark as starting points. Validate with at least 20 alternating release cold launches per device, same profile, artwork and network conditions. Force-stop without clearing data, use `adb shell am start -W` and Perfetto (main thread waits, disk, binder, CPU, frame timeline). Compare median and p95 time to first frame and usable D-pad focus. Repeat a fixed row scroll, then 30 minutes foreground idle and 30 minutes on launcher. Record `dumpsys gfxinfo`, `meminfo`, `jobscheduler`, request counts and GC, separately signed out and linked. Check 32-bit address space and live memory on AFTKRT, not just APK size.

## Source cleanup and release shrinking

The following quantities are **source bytes**. Removing already-shrunk items can have zero download and runtime gain. The reachability check covered all app source sets, XML including v31, Gradle scripts, manifests, profiles, tracked text and local AAR XML, resource symbols and class files. No production resource getIdentifier lookup was found. Recheck with `git grep -w` at the base revision, excluding declarations and translation comments.

| Rank | Finding | Risk and action |
|---|---|---|
| 1 | Two SHA-256-identical tv_banner.png files in drawable and drawable-nodpi (2,843,362), ic_chevron_compact_left.png (538), raw/sidebar_home.svg (2,391), sidebar_plugin.svg (3,455), trakt_tv_glyph.svg (695) | SAFE to remove 2,850,441 source bytes. No references. Manifest banners use mipmap/banner variants. The v31 splash uses app_logo_mark, which must stay. No unreferenced mipmap, layout or font file found. |
| 2 | app/libs/lib-ui-release.aar (432,116) is unreferenced. Media3 UI comes from Maven. | NEEDS TESTING for vendored build maintenance, zero APK gain. Leave player inputs alone. |
| 3 | NuvioTopBar (2,489), AuthSignInScreen (3,307), SyncCodeClaimScreen (8,695) and SyncCodeGenerateScreen (8,403) | SAFE to remove 22,894 bytes of uncalled composables. Only their declarations and private helpers, no route, preview, DI registration or reflection target. Account/AuthSignIn/AuthQrSignIn routes use AuthQrSignInScreen. Retain account infrastructure. |
| 4 | 253 of 3,342 default string keys appear only once as word tokens across app Kotlin, Java and nontranslated XML including declarations. Examples include about_privacy_policy, auth_qr_code_title and cd_back. All 253 have translated counterparts. | NEEDS TESTING. This conservative scan flags candidates, not proof of absence in dependencies. No strings or translations removed. Retain raw/ic_player_audio_outline.svg (921, no direct reference) under the player exclusion. |
| 5 | Duplicate fullImplementation crypto-js:4.2.0 (literal and libs.crypto.js), unused catalog entries for androidx-compose-ui-tooling, androidx-compose-ui-tooling-preview, androidx-tv-foundation, androidx-activity-compose, media3-exoplayer, media3-datasource, media3-datasource-okhttp, media3-extractor, quickjs-kt, cloudstream-library and plugin android-library | SAFE. Remove the duplicate declaration and unused aliases plus orphan versions tvFoundation, activityCompose and quickjsKt. Gradle resolves the duplicate once, aliases alone package nothing. CloudStream still uses versions.cloudstream. Tooling, Activity and Android library plugin have literal declarations. QuickJS uses a local AAR. |
| 6 | Stock media3-exoplayer-hls declaration is globally excluded. RecyclerView has no direct import but Media3 UI 1.8.0 requires it at runtime and Glass pins 1.4.0. AppCompat supplies the theme. SplashScreen, ProfileInstaller, TV provider, Coil GIF/SVG/cache-control, Haze, Markdown, JankStats and the full plugin stack have consumers or initialization roles. | NEEDS TESTING. Keep version pins and renderer inputs. An import scan misses resources, initializers and reflection. No proven standalone runtime dependency removal here. |

### Translation inventory

There are 38 qualified values directories under app/src/main/res, **37 locales totaling 9,483,617 bytes** and values-v31 (396 bytes of splash theme). Values below sum regular file lengths per directory, in bytes. AAPT2 compiles and pools them in resources.arsc with dependencies and default values. Do not subtract XML sizes from APK totals. Language splitting is disabled for in-app switching. Dropping locales is RISKY and out of scope.

| Directory | Bytes | Directory | Bytes | Directory | Bytes |
|---|---:|---|---:|---|---:|
| values-ar | 285,728 | values-hr | 275,792 | values-ru | 333,456 |
| values-b+es+419 | 311,539 | values-hu | 318,070 | values-sk | 301,538 |
| values-b+sr+Latn | 264,405 | values-in | 188,403 | values-sl | 180,197 |
| values-bg | 388,294 | values-it | 286,263 | values-sq | 256,772 |
| values-bn | 451,057 | values-iw | 331,886 | values-sv | 125,288 |
| values-bs | 106,064 | values-ja | 317,926 | values-ta | 289,858 |
| values-cs | 234,758 | values-lt | 72,396 | values-tr | 305,827 |
| values-da | 214,652 | values-nl | 261,665 | values-uk | 277,898 |
| values-de | 177,351 | values-no | 79,291 | values-vi | 330,111 |
| values-el | 395,821 | values-pl | 300,994 | values-zh-rCN | 252,452 |
| values-es | 309,550 | values-pt-rBR | 298,175 | values-zh-rTW | 254,189 |
| values-fr | 320,235 | values-pt-rPT | 226,695 |  |  |
| values-hi | 100,817 | values-ro | 58,204 |  |  |

### Release effectiveness and keep rules

Release uses proguard-android-optimize.txt plus app/proguard-rules.pro, isMinifyEnabled and isShrinkResources. CI ran minifyFullReleaseWithR8, convertShrunkResourcesToBinaryFullRelease and optimizeFullReleaseResources. The mapping file is read by the inventory. The packaged resource and DEX sizes above reflect the optimized output. No unshrunk comparison build was made, so these checks do not quantify the total savings from R8.

There is **no blanket keep of com.nuvio.tv.\*\*** in app/proguard-rules.pro. The similarly named include in app/build.gradle.kts is the baseline profile filter. Rank follow-up experiments by retained instruction bytes, not guessed reductions.

| Rule family | Related DEX instructions | Risk | Validation |
| --- | --- | --- | --- |
| `kotlin.**`, `kotlinx.coroutines.**` | 1,386,702 | RISKY | Very wide. Test Kotlin reflection, serializers, coroutines and dynamically loaded extensions. |
| `androidx.media3.**`, `androidx.media.**`, legacy Exo | 1,380,546 | RISKY | Subpackage keeps duplicate parent rules. Protect JNI field layouts and dynamically discovered renderers. |
| CloudStream, NiceHttp, lagradost.api, QuickJS and core.plugin | 702,282 | RISKY | External extensions resolve host classes by name. Keepclassmembers often repeats whole-class keeps. |
| Supabase and `io.ktor.**` | 659,662 | RISKY | Audit serializers, auth, WebSockets and storage before narrowing. |
| `com.fasterxml.jackson.**` | 631,662 | RISKY | Kotlin reflection and plugin DTOs. |
| OkHttp and Okio | 291,620 | RISKY | Public types shared with plugins. |
| `org.jsoup.**` | 123,944 | RISKY | External scraper compatibility. |
| `is.xyz.mpv.**` | 78,632 | RISKY | JNI callbacks and engine bridges. |

Unisolated, NEEDS TESTING — Moshi and `**JsonAdapter`, remote APIs/DTOs, domain models, Fragment/AppCompat, NanoHTTPD and core.server. Check actual reflective use before narrowing. Torrent and com.nuvio.engine keeps are RISKY due to JNI. The grouped instruction counts above also include related callers and do not measure the marginal cost of a rule.

Keep the release rules unchanged here. For each experiment inspect merged configuration, usage, seeds, mapping, resources report and -whyareyoukeeping output. Test the actual minified APK on both TVs for reflection, serialization, JNI loading, saved plugin compatibility, sign-in, subtitles and playback. JVM tests and assembly alone do not exercise these contracts.
