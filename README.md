# Sensible · Offline Android demo

**[Download the Android APK](https://github.com/spliffrider/sensible-shot-tracker/releases/latest/download/Sensible.apk)** · [Release notes and checksum](https://github.com/spliffrider/sensible-shot-tracker/releases/latest)

Sensible is a native Android prototype for browsing two sample sessions offline. The APK includes both photos and fictional scores. No account or internet connection is needed after download.

## Try it in a minute

Open the APK on your Android phone and install **Sensible**. Pick either session in History, tap **Edit title**, change the name and save. Close the app and reopen it offline.

Did the new title stick? Let the person who sent you the link know if anything felt confusing. A quick message is enough.

<p>
  <img src="docs/screens/history.png" width="30%" alt="Sensible home screen with two demo sessions">
  <img src="docs/screens/portrait.png" width="30%" alt="Portrait session photo and example scores">
  <img src="docs/screens/landscape.png" width="30%" alt="Landscape session photo and example scores">
</p>

Titles are local to this installation. Uninstalling the demo or clearing its app data removes edits.

## Scope

- The app shows two dated records, their photos, point values, totals and averages. The portrait example starts at 87/100 and the landscape example at 73/100.
- The example values are fixed independently of the images. The APK requests no permissions. It has no camera processing, live scoring, video import, cloud service or purchase flow.
- This build only lets you edit titles. Creating personal sessions, notes, tags, full statistics and manual backup and restore are outside this prototype.
- The demo uses its own package identifier, `be.sensible.scorebook.demo`. Android backup and device transfer are disabled for the demo data.

## Source

The project uses native Java and Android XML layouts with no external runtime dependencies.

- `app/src/main/java/be/sensible/scorebook` contains the home and detail activities, the two fixed records and an app-private preference store.
- `app/src/main/res/drawable-nodpi` contains the supplied JPEGs at their original resolution.
- `app/src/main/res/values` and `values-night` define the Pine palette.
- `tools/Build-Demo.ps1` runs lint, builds and signs the test APK on Windows.

## Build

Use JDK 17, Android SDK platform 36, Android Build Tools 36.0.0, Android Gradle Plugin 8.13.2 and the included Gradle 8.13 wrapper. The prototype targets API 36. Its build minimum is API 26. The supported-device list for a wider release is still open.

For Windows, set `JAVA_HOME` and `ANDROID_HOME` to your JDK and Android SDK. From the project root run the following command in PowerShell.

```powershell
.\tools\Build-Demo.ps1
```

On the original development machine the script picks up the project-local JDK and SDK. Use `-Offline` there to reuse the cached build dependencies. On a new computer the first Gradle run may need to download the build tools. Android Studio can also open the project root. For a debug build use `gradlew.bat :app:assembleDebug` on Windows or `./gradlew :app:assembleDebug` on macOS and Linux.

The Windows script creates a local demo signing key on its first run and verifies the APK signature and alignment. The result and SHA-256 checksum go in `output/apk`. Keep the original `.signing` folder private and backed up to sign compatible updates. The source archive deliberately excludes keys, passwords, machine paths, build caches and SDKs. A separately generated key cannot update the installed copy in place.

## Checks performed on 14 December 2026

The signed release installed and launched in airplane mode on an Android 15 emulator. Both photos opened with their original proportions. Checks covered the title editor, blank input, cancellation, navigation, full-screen photo view, light and dark themes, and keeping two independent titles through a force-stop and a full offline reboot.

Debug and release lint passed. The installed APK matched the signed file by SHA-256. Physical device testing is pending.
