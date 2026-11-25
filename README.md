# AudacityAndroid

Android application project (`com.audacityandroid`) built with Kotlin and Jetpack Compose.

## Tech Stack

- **Language:** Kotlin `2.1.0` (JVM target 17)
- **UI Framework:** Jetpack Compose + Material 3 (Compose BOM `2025.10.01`)
- **Build System:** Gradle `9.0.0` / Android Gradle Plugin `8.13.0`
- **Android SDK:** `compileSdk 36`, `minSdk 21`, `targetSdk 34`

## Project Structure

```text
AudacityAndroid/
├── app/
│   ├── build.gradle.kts
│   ├── proguard-rules.pro
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── kotlin/com/audacityandroid/
│       │   ├── MainActivity.kt
│       │   └── ui/theme/
│       │       ├── Color.kt
│       │       ├── Theme.kt
│       │       └── Type.kt
│       └── res/
├── gradle/
│   ├── libs.versions.toml
│   └── wrapper/
├── build.gradle.kts
├── gradle.properties
├── gradlew
├── gradlew.bat
└── settings.gradle.kts
```

## Build Instructions

1. Ensure the Android SDK is configured via `ANDROID_HOME` or `local.properties`.
2. Build a debug APK:
   ```bash
   ./gradlew assembleDebug
   ```
