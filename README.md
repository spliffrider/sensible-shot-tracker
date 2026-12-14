# Sensible · Offline darts practice

**[Download the Android APK](https://github.com/spliffrider/sensible-shot-tracker/releases/latest/download/Sensible.apk)** · [Quick tester guide](docs/TESTING.md) · [Release notes and checksum](https://github.com/spliffrider/sensible-shot-tracker/releases/latest)

Sensible is a single-player darts practice app. It uses the rear camera to estimate the score of each dart on a standard red and green bristle board. It runs locally on Android without an account, internet access, subscriptions or ads.

**Camera scoring is experimental.** Check each turn before you save it. A single view can miss a dart or read the wrong bed, especially with overlapping flights, low contrast, shadows or a moving phone. A physical board and the Galaxy S22 Ultra still need testing.

## Watch the demo

[Full walkthrough · 34 seconds (MP4)](https://github.com/spliffrider/sensible-shot-tracker/releases/download/v0.2.0/Sensible-Darts-Emulator.mp4) · [Scoring close-up · 13 seconds (MP4)](https://github.com/spliffrider/sensible-shot-tracker/releases/download/v0.2.0/Sensible-Darts-Live.mp4)

The walkthrough shows where to tap to set up the board, how Sensible counts each dart and how to save a turn. We recorded the released APK on an Android 15 emulator using a simulated dartboard video as the camera feed.

<p align="center">
  <a href="https://github.com/spliffrider/sensible-shot-tracker/releases/download/v0.2.0/Sensible-Darts-Emulator.mp4"><img src="docs/screens/live-darts.gif" width="360" alt="Sensible scores treble 20, double 6 and bull automatically. The total rises from 60 to 72 to 122."></a>
</p>

<details>
<summary>Home screen, simulation and score correction</summary>

<p>
  <img src="docs/screens/dart-home.png" width="30%" alt="Start a camera session or a simulation">
  <img src="docs/screens/dart-turn.png" width="30%" alt="Simulated three-dart turn with 122 points">
  <img src="docs/screens/dart-correction.png" width="30%" alt="Correct an individual dart">
</p>

</details>

## Try it

- **Without a board**, choose **Try a simulated turn**. Tap **Show dart** three times. The expected result is T20, D6 and Bull for 122. The reader processes generated images. Simulated turns stay out of your history.
- **With a board**, choose **Start live camera**. Hold the phone steady with the full double ring visible. On an empty board, mark the outer edge of doubles 20, 6, 3 and 11. Hold a finger down to magnify the image before confirming each mark.
- **During play**, wait for the score after each dart. Tap a result to correct it or the next slot to add a missed reading. After three darts, remove them and check the empty board for another turn. If you move the phone, restart setup.
- **After play**, tap **Finish** to keep individual scores, total and average. You can edit the title, notes and tags or add a photo later. A draft can be resumed with a clear board. History shows your average and best completed turn.

This test build covers three-dart practice. Match rules such as 501, multiple profiles, manual backup and online features are outside this release. The camera view is processed in memory. The app saves no camera video. Practice records and any photo you choose stay in app-private storage. Uninstalling or clearing app data removes them. Users upgrading from 0.1.0 can still open their previous demo samples separately.

## Verification

Debug and release lint passed. Tests on Android 15 emulators covered permission denial, rejection of a non-board scene, manual correction and an offline camera trial. In that trial an MJPEG video of a synthetic dartboard was supplied to the Android rear camera. From the four setup touches onward, the app recorded T20, D6 and Bull automatically. These are controlled software tests. They do not measure accuracy on real boards.

The standalone Java checks cover the board layout, simulated scoring across all twenty sectors, faint dart points, obstruction, duplicate prevention and clearing the board. From the project root in PowerShell with a JDK on PATH, run the following commands.

```powershell
$src = 'app/src/main/java/be/sensible/scorebook'
New-Item -ItemType Directory -Force tmp/darts-test | Out-Null
javac -encoding UTF-8 -d tmp/darts-test "$src/Dartboard.java" "$src/DartsCalibration.java" "$src/DartReader.java" "$src/PracticeBoard.java" tools/DartsTest.java tools/DartFrames.java
java -cp tmp/darts-test be.sensible.scorebook.DartsTest
java -cp tmp/darts-test be.sensible.scorebook.DartFrames tmp/darts-test
```

The last command exports the four generated frames for emulator testing. The board model uses approximate standard scoring boundaries from the [WDF playing rules](https://site.dartswdf.com/wp-content/uploads/2020/05/2018-02-28_WDF_Playing_and_Tournament_Rules_rev20.pdf#page=6) and [standard dartboard dimensions](https://www.degruyterbrill.com/de/document/doi/10.1515/jqas-2023-0084/downloadAsset/suppl/j_jqas-2023-0084_suppl_001.pdf#page=1). The app cannot adjudicate close calls at the wire.

## Build

Use JDK 17, Android SDK platform 36, Android Build Tools 36.0.0, Android Gradle Plugin 8.13.2 and the included Gradle 8.13 wrapper. The prototype targets API 36. Its build minimum is API 26. The supported-device list for a wider release is still open.

For Windows, set `JAVA_HOME` and `ANDROID_HOME` to your JDK and Android SDK. From the project root run the following command in PowerShell.

```powershell
.\tools\Build-Demo.ps1
```

On the original development machine the script picks up the project-local JDK and SDK. Use `-Offline` there to reuse the cached build dependencies. On a new computer the first Gradle run may need to download the build tools. Android Studio can also open the project root. For a debug build use `gradlew.bat :app:assembleDebug` on Windows or `./gradlew :app:assembleDebug` on macOS and Linux.

The Windows script creates a local demo signing key on its first run and verifies the APK signature and alignment. The result and SHA-256 checksum go in `output/apk`. Keep the original `.signing` folder private and backed up to sign compatible updates. The source archive deliberately excludes keys, passwords, machine paths, build caches and SDKs. A separately generated key cannot update the installed copy in place.
