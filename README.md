# RAJIYA AI — Phase 1 (Project Foundation)

Jarvis-style personal AI assistant for Android. This is the Phase 1 foundation:
Gradle setup, Material 3 dark theme, navigation skeleton and the futuristic home screen.

## Files
- settings.gradle.kts, build.gradle.kts, gradle.properties, .gitignore
- app/build.gradle.kts, app/proguard-rules.pro
- app/src/main/AndroidManifest.xml (INTERNET only; RECORD_AUDIO comes in Phase 4)
- app/src/main/res/values/strings.xml, themes.xml
- MainActivity.kt
- ui/theme/Color.kt, Theme.kt
- ui/navigation/Route.kt, RajiyaNavHost.kt
- ui/components/PlaceholderScreen.kt
- ui/home/HomeScreen.kt (animated orb, sound-wave visualizer, navigation buttons)

## Build
1. Install Android Studio (Ladybug or newer) with JDK 17.
2. Open the RajiyaAI folder. Let Gradle sync. Android Studio creates the Gradle wrapper.
   Or from a terminal: `gradle wrapper --gradle-version 8.7`
3. Run: `./gradlew assembleDebug`
4. Debug APK: app/build/outputs/apk/debug/app-debug.apk

## Status
- Not yet compiled in this environment (no Android SDK available here). Expect to confirm the build on your machine.
- Chat, Voice, Settings and About are placeholders until Phases 2–4.
- No launcher icon yet; Android will show the default icon.
