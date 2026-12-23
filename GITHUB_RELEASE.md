# Publishing a release (for in-app updates)

The app checks `https://api.github.com/repos/{owner}/{repo}/releases/latest`
and offers the attached APK as an in-app update. Rules:

1. This repository must be **public** (the app embeds no GitHub token).
2. Bump `android:versionCode` and `android:versionName` in `AndroidManifest.xml`.
3. Build with `./build.sh` (JDK 17 + Android SDK 34), signing with the **same**
   local `debug.keystore` as every previous release. Never commit the keystore.
4. On GitHub: **Releases -> Draft a new release**.
   - Tag: `vX.Y` exactly matching versionName (e.g. versionName `1.8` -> tag `v1.8`).
   - Title/notes: shown (first part) in the app's update dialog.
   - Attach the APK named exactly **`BatterySaverShaon.apk`**.
   - Publish the release (not draft, not pre-release).
5. In the app: Settings > Updates > Check for updates. The repository is preset
   to `MRShaonY/battery-saver-shaon` (editable there; a user-saved value wins).
