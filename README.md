# Audacity Android

Landscape desktop-window-style multi-track audio editor and recorder for Android (`com.audacityandroid`), replicating the Windows Audacity UI/UX, toolbars, track controls, and Preferences structure with a native C++17 NDK DSP/FFT engine.

## Tech Stack

- **Language & UI:** Kotlin `2.1.0`, Jetpack Compose + Material 3 (`Compose BOM 2025.10.01`), locked to `sensorLandscape`
- **Native DSP Engine:** C++17 NDK (`libaudacity_dsp.so` prebuilt for `arm64-v8a`, `armeabi-v7a`, `x86_64`)
- **Android Audio & Media:** `AudioTrack`, `AudioRecord`, `MediaExtractor`, `MediaCodec`, `MediaMuxer`
- **Build System:** Gradle `9.0.0` / Android Gradle Plugin `8.13.0`, `compileSdk 36`, `minSdk 26`, `targetSdk 34`

## Key Features

- **Windows Audacity Desktop UI:** Menu bar (`File`, `Edit`, `Select`, `View`, `Transport`, `Tracks`, `Generate`, `Effect`, `Analyze`, `Tools`, `Extra`, `Help`), Transport bar, Tools bar (`Selection`, `Envelope`, `Draw`, `Zoom`, `Multi-Tool`), Recording & Playback segmented dB meters, Edit bar, Audio Setup bar, Play-at-Speed bar, Snapping/Sync-Lock, and bottom Selection Toolbar with selectable timecode formats.
- **Themes:** `Dark`, `Light`, `Classic`, and `High Contrast` palettes matching Audacity's theme color definitions.
- **Multi-Track Workspace:** Waveform, Waveform (dB), STFT Spectrogram, and Multi-view modes, clip header drag, Mute/Solo, Gain/Pan sliders, track height resizing, pinch-to-zoom, Label Track, Undo/Redo History window, and Mixer Board.
- **Native C++ DSP, Generators & Analyzers:** Radix-2 FFT & STFT Spectrogram, Plot Spectrum, 2-step Noise Reduction, Tone, Chirp, Noise (White/Pink/Brownian), Silence, Rhythm Track, Pluck, Amplify, Normalize, Compressor, Limiter, Bass & Treble, 10-band Graphic EQ, Echo, Reverb, Phaser, Wahwah, Distortion, Fade In/Out, Invert, Reverse, Change Speed/Pitch/Tempo, Truncate Silence, Click Removal, Find Clipping, Silence Finder, and Contrast Analysis.
- **Full Windows Preferences Dialog:** All 18 categories (`Audio Settings`, `Playback`, `Recording`, `MIDI Devices`, `Quality`, `Interface`, `Tracks`, `Track Behaviors`, `Spectrograms`, `Import / Export`, `Extended Import`, `Directories`, `Warnings`, `Effects`, `Keyboard`, `Mouse`, `Modules`, `Application`) persisted via `SharedPreferences`.
- **Import / Export & Projects:** WAV (16/24-bit PCM, 32-bit float), AIFF, M4A (AAC), Raw PCM, Android `MediaCodec` audio import, Metadata Tags Editor, and `.audproj` save/open.
- **Note:** Desktop-only third-party binary plugins (`VST3`, `LV2`, `AU`, `LADSPA`, `Nyquist`) are not supported on Android.

## Project Structure

```text
AudacityAndroid/
├── app/
│   ├── build.gradle.kts
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── cpp/
│       │   ├── CMakeLists.txt
│       │   ├── audacity_dsp.cpp
│       │   └── fft.h
│       ├── jniLibs/
│       │   ├── arm64-v8a/libaudacity_dsp.so
│       │   ├── armeabi-v7a/libaudacity_dsp.so
│       │   └── x86_64/libaudacity_dsp.so
│       ├── kotlin/com/audacityandroid/
│       │   ├── MainActivity.kt
│       │   ├── audio/
│       │   ├── dsp/
│       │   ├── model/
│       │   ├── prefs/
│       │   ├── state/
│       │   └── ui/
│       └── res/
├── gradle/
├── build.gradle.kts
├── gradle.properties
├── gradlew
└── settings.gradle.kts
```

## Build Instructions

1. Configure the Android SDK via `ANDROID_HOME` or `local.properties`.
2. Build the debug APK:
   ```bash
   ./gradlew assembleDebug
   ```
