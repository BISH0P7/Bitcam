# BitCam

**A native Android camera built for control, clarity, and everyday use.**

BitCam is an offline-first Android camera application focused on practical photography and video tools. It combines a Jetpack Compose interface with CameraX, manual camera controls, video options, a Pixel Retro mode, and device-aware capability detection.

> **Project status:** Active development. Features and device support can vary with Android version and camera hardware.

## Highlights

- **Native Android experience** built with Kotlin and Jetpack Compose.
- **CameraX pipeline** for camera preview, image capture, and video workflows.
- **Pro controls** with dedicated manual-control UI.
- **Video options** through a focused advanced video screen.
- **Pixel Retro mode** for a distinct capture style.
- **Hardware-aware support** that checks device camera capabilities instead of assuming every device supports every feature.
- **Offline-first approach** for core camera use.

Actual availability of camera features depends on the device manufacturer, camera HAL, Android version, and supported CameraX capabilities.

## Tech stack

| Area | Technology |
| --- | --- |
| Language | Kotlin |
| UI | Jetpack Compose, Material 3 |
| Camera | AndroidX CameraX |
| Async work | Kotlin Coroutines |
| Preferences | DataStore Preferences |
| Image metadata | AndroidX ExifInterface |
| Build system | Gradle Kotlin DSL |
| Tests | JUnit, AndroidX Test, Robolectric |

## Project structure

```text
BitCam/
├── app/
│   ├── src/
│   │   ├── main/
│   │   │   ├── java/com/example/
│   │   │   │   ├── camera/       # Camera engine, analysis, sensors and audio meter
│   │   │   │   ├── data/         # Hardware probing, media and settings
│   │   │   │   ├── model/        # Camera and device capability models
│   │   │   │   └── ui/           # Compose components, screens and theme
│   │   │   └── AndroidManifest.xml
│   │   ├── test/                 # Local unit tests
│   │   └── androidTest/          # Instrumented tests
│   └── build.gradle.kts
├── gradle/
│   ├── libs.versions.toml        # Central dependency and plugin versions
│   └── wrapper/
├── .github/workflows/            # Continuous integration
├── build.gradle.kts
└── settings.gradle.kts
```

## Requirements

- Android Studio with support for the project's Android Gradle Plugin.
- JDK 17 for the Gradle build.
- Android SDK Platform 37 and the required SDK build tools.
- A physical Android device is recommended for camera testing. Emulators may not expose the same camera capabilities as real hardware.

The project uses Gradle Wrapper. Prefer the checked-in wrapper over installing a separate Gradle version.

## Build locally

Clone the repository:

```bash
git clone https://github.com/BISH0P7/Bitcam.git
cd Bitcam
```

Build the debug APK:

**Linux / macOS**
```bash
chmod +x gradlew
./gradlew --no-daemon assembleDebug
```

**Windows**
```powershell
.\gradlew.bat --no-daemon assembleDebug
```

Run local unit tests:

```bash
./gradlew --no-daemon testDebugUnitTest
```

Run Android lint:

```bash
./gradlew --no-daemon lintDebug
```

Run the complete local verification sequence:

```bash
./gradlew --no-daemon testDebugUnitTest lintDebug assembleDebug
```

The debug APK is normally generated at:

```text
app/build/outputs/apk/debug/app-debug.apk
```

## Continuous integration

GitHub Actions runs the Android verification workflow on pushes to `main`, pull requests targeting `main`, and manual dispatches.

The workflow:

1. Checks out the repository.
2. Installs JDK 17 and the Android SDK.
3. Creates the project-specific local debug keystore when it is not present (the existing Gradle signing configuration is left unchanged).
4. Runs unit tests and Android lint.
5. Builds the debug APK.
6. Uploads the APK as a workflow artifact when all verification steps pass.

Open the **Actions** tab in GitHub to inspect a run and download its APK artifact. A green workflow means the configured checks completed successfully; it does not replace testing camera behavior on physical devices.

## Configuration and secrets

The repository includes an `.env.example` template for optional Gemini configuration. Copy it to `.env` only if the relevant functionality is enabled and configure your own key locally.

- Never commit API keys, service-account files, signing credentials, or private configuration.
- Do not put production signing credentials in source control.
- The CI workflow creates only a development/debug keystore; it does not sign a production release.
- Google Services configuration is optional in the current Gradle setup and is configured to warn when the file is absent.

## Device compatibility

Camera hardware differs significantly between Android devices. Resolution, frame rates, manual exposure/focus, lens selection, stabilization, and other camera features are not guaranteed on every device. BitCam's hardware-aware capability checks are intended to help the app adapt to the device rather than promise unsupported controls.

For meaningful validation, test capture, recording, permissions, orientation changes, and supported manual controls on the target physical devices.

## Contributing

1. Fork the repository.
2. Create a focused branch for your change.
3. Make the smallest safe change that solves the problem.
4. Run unit tests, lint, and the debug build.
5. Open a pull request and include the device / Android version for camera-related changes.

Please include reproducible steps, relevant logs, and device details when reporting a bug. Avoid attaching private keys, personal media, or sensitive device information.

## License

No license has been declared in this repository yet. Unless a license is added, the source remains subject to the default copyright rules; do not assume it is available for redistribution or reuse.

---

**Repository:** [github.com/BISH0P7/Bitcam](https://github.com/BISH0P7/Bitcam)
