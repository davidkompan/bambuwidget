# Bambu Widget for Android

Plain Java app built without Gradle, using the Android tools packaged by Ubuntu / Debian.

```bash
sudo apt-get install aapt android-sdk-platform-23 dalvik-exchange apksigner zipalign openjdk-17-jdk
export BW_KS_PASS='your keystore password'     # creates release.keystore on the first build
./build.sh                                     # → build/BambuWidget.apk
```

Compiled against API 23 (minimum Android 6.0 / API 23), `targetSdkVersion` 33 (34 would require a
`foregroundServiceType` for the Garmin watch service, which the API 23 platform cannot compile). Newer APIs (notification channels,
custom notification styles) are called through reflection.

`tools/gen_layouts.py` generates the themed widget / notification layouts (`res/layout*/{widget,row,col}_*.xml`)
and progress bar drawables; run it after editing the templates.

The live preview of the watch face in the released APK is added when the release is built, it is not part of this repository or its
license. Without it the app shows the pictures in `assets/previews`. The folder holds sample pictures of the Garmin watch face: style and number of printers, `low` is the always-on display.

**Signing key.** Keep `release.keystore` and its password private and backed up. They are not part of the repository
(see `.gitignore`). Android installs an update over an existing app only if both are signed with the same key.

## Releases

The signing key is not stored in this repository, so the released APK is built and signed outside of it and attached to the release
by hand. Raise `versionCode` and `versionName` in `AndroidManifest.xml` and add `docs/release-notes/v<versionName>.md` first.
