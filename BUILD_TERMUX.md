# Build in Termux
1. `pkg update && pkg install openjdk-17 gradle aapt2 wget unzip`
2. Android SDK: download "Command line tools only" (Linux) from developer.android.com/studio, then
       mkdir -p ~/sdk/cmdline-tools && unzip commandlinetools-*.zip -d ~/sdk/cmdline-tools
       mv ~/sdk/cmdline-tools/cmdline-tools ~/sdk/cmdline-tools/latest
       yes | ~/sdk/cmdline-tools/latest/bin/sdkmanager "platforms;android-34" "build-tools;34.0.0"
3. Unzip the project into Termux home, then make a Gradle 8.7 wrapper:
       mkdir ~/w && cd ~/w && touch settings.gradle && gradle wrapper --gradle-version 8.13
       cp -r gradlew gradle ~/DarkAI/ && cd ~/DarkAI
       echo "sdk.dir=$HOME/sdk" > local.properties
       echo "android.aapt2FromMavenOverride=/data/data/com.termux/files/usr/bin/aapt2" >> gradle.properties
4. `./gradlew assembleDebug`
5. APK: app/build/outputs/apk/debug/app-debug.apk
       termux-setup-storage
       cp app/build/outputs/apk/debug/app-debug.apk ~/storage/downloads/
   Open it from Downloads and allow installation.

Troubleshooting: aapt2 errors mean Termux's aapt2 is missing or incompatible with platform 34.
Out of memory: lower -Xmx in gradle.properties to 1024m.
