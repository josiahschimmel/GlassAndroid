<div align="center">

  <img src="assets/brand/app_logo_wordmark.png" alt="Glass" width="300" />

  <p>
    A free, open-source media app for your phone, your desktop, and the TV you already own.
    <br />
    Bring your own sources. Nuvio turns them into a library with artwork, ratings, subtitles, and your place saved on every screen.
  </p>

  [Website](https://nuvio.tv) · [GitHub releases](https://github.com/NuvioMedia/NuvioTV/releases/latest) · [Support Nuvio](https://nuvio.tv/support)

</div>

## Get Nuvio TV

- [Android TV on Google Play](https://play.google.com/store/apps/details?id=com.nuvio.app)
- [Android TV APK](https://github.com/NuvioMedia/NuvioTV/releases/latest)

## Glass releases (in-app updates)

Glass updates itself from this repo's GitHub Releases (`josiahschimmel/GlassAndroid` only).

1. Bump `glassVersionName` in `app/build.gradle.kts` (MAJOR.MINOR.PATCH, e.g. `0.7.1`). `versionCode` is derived from it.
2. Merge that to `glass-main`.
3. Tag it, either way works:
   - **GitHub website/app:** Releases → Draft a new release → "Choose a tag" → type `v0.7.1` → Create new tag on publish,
     target `glass-main` → Publish release. The build attaches the APKs about 15–20 minutes later.
   - **Command line:** `git tag v0.7.1 && git push origin v0.7.1`.

The `Glass build` workflow builds, tests, checks the tag matches the version, and publishes a release with
`armeabi-v7a`, `arm64-v8a` and `universal` APKs. Installed copies find it in the background and show an update
prompt; the user presses Install once. Tags with a `-` (e.g. `v0.8.0-beta.1`) are published as prereleases and only
reach devices on the beta channel.

## Build from source

```bash
git clone https://github.com/NuvioMedia/NuvioTV.git
cd NuvioTV
./gradlew :app:assembleFullDebug
```

Nuvio TV is built with Kotlin, Jetpack Compose, TV Material 3, and Media3. Development requires Android Studio, a JDK, and the Android SDK.

## License

[GNU General Public License v3.0](./LICENSE)
