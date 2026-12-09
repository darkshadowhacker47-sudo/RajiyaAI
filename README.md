# RAJIYA AI (Phase 1: foundation + home screen)

Independent native Android project (Kotlin, Jetpack Compose, Material 3). No code, assets or
dependencies are shared with any other project.

## Build (Android Studio)
1. Install Android Studio (Ladybug 2024.2 or newer) with the Android SDK 35 platform.
2. File > Open > select this `RajiyaAI` folder, then let Gradle sync finish
   (it downloads Gradle 8.9 and all dependencies; internet required).
3. Pick a device or emulator (Android 8.0 / API 26 or newer) and press Run.

## Debug APK
- Android Studio: Build > Build Bundle(s) / APK(s) > Build APK(s)
- Command line (after the first sync created the wrapper): `./gradlew assembleDebug`
  Output: `app/build/outputs/apk/debug/app-debug.apk`

Note: `gradlew` / `gradle-wrapper.jar` are not included; Android Studio can generate them
(or run `gradle wrapper --gradle-version 8.9` once if you have Gradle installed).

## Package layout
- `core/model`   shared state enums (ConnectionStatus, VoiceState)
- `navigation`   routes and NavHost
- `ui/theme`     colors, typography, theme
- `ui/components` reusable Compose pieces (orb, visualizer, buttons, chip, header)
- `ui/home`, `ui/about`, `ui/placeholder` screens
