# RAJIYA AI (Phases 1-4: foundation, API settings, text chat, Gemini Live voice)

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

## Phases 2-3 additions
- `data/settings`  SettingsStore: API key in EncryptedSharedPreferences, model/language in SharedPreferences
- `data/gemini`    GeminiClient (HttpURLConnection + org.json), GeminiError, models, system prompt
- `data/chat`      ChatMessage, ConversationStore (conversation.json in filesDir)
- `ui/RajiyaViewModel` one activity-scoped ViewModel (settings, key status, chat)
- `ui/settings`, `ui/chat` the two new screens

## Phase 4: Gemini Live voice
- `voice/VoiceController`  owns mic, speaker, WebSocket (OkHttp) and session state; one session at a time
- `voice/MicCapture`       AudioRecord 16 kHz mono PCM16, 40 ms chunks, VOICE_COMMUNICATION, AEC/NS when available
- `voice/SpeakerPlayer`    AudioTrack 24 kHz mono PCM16 streaming playback with instant flush
- `ui/voice/VoiceScreen`   orb, level visualizer, live transcript, start/stop, Stop speaking, error actions
Permissions: INTERNET and RECORD_AUDIO (asked only when the user taps Start, after an explanation).

## Release build
See RELEASE.md for the signed release APK steps (optional signing via keystore.properties).
