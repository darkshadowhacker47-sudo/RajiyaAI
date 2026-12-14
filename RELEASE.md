# Building a signed release APK

Debug builds need no signing. Release signing is optional: without `keystore.properties`,
`assembleRelease` still works and produces an **unsigned** APK.

## 1. Create a signing key (once)

In Termux, from the project folder:

```
mkdir -p release
keytool -genkeypair -v -keystore release/rajiya-release.jks -alias rajiya \
  -keyalg RSA -keysize 2048 -validity 10000
```

`keytool` asks for a keystore password, a key password and some name fields. Use the same
password for both, and write them down.

**Back up `release/rajiya-release.jks` and its passwords** somewhere safe (not in the project
folder, not in git). If you lose them you cannot publish updates under the same package name.

## 2. Tell Gradle where the key is

```
cp keystore.properties.example keystore.properties
nano keystore.properties
```

Fill in `storePassword` and `keyPassword`. `storeFile` is relative to the project root.

## 3. Build

```
./gradlew assembleRelease --no-daemon
```

Output:
- `app/build/outputs/apk/release/app-release.apk`: signed, when `keystore.properties` exists
- `app/build/outputs/apk/release/app-release-unsigned.apk`: unsigned, when it does not

## 4. Check the signature (optional)

```
$HOME/android-sdk/build-tools/35.0.0/apksigner verify --print-certs \
  app/build/outputs/apk/release/app-release.apk
```

Then copy it to Downloads and install:

```
cp app/build/outputs/apk/release/app-release.apk ~/storage/downloads/RajiyaAI-release.apk
```

## Before every new release

- Increase `versionCode` (an integer) in `app/build.gradle.kts`. Android refuses to install an
  update with the same or a lower number.
- Update `versionName` to match, for example `0.2.0`.

## Notes

- Shrinking (`isMinifyEnabled`) is off. Turn it on only after a release build has been tested
  end to end on a device, with the ProGuard rules updated for the libraries in use.
- `keystore.properties` and `release/` are in `.gitignore`. Keep them out of any shared folder.
- The Gemini API key is stored on the device and sent from the app. That is fine for personal
  use. For a public release, route requests through your own backend so the key never ships in
  the APK.
