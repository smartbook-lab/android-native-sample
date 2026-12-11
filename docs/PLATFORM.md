# Android native / Kotlin setup

Start with [clone-to-run setup](SETUP.md) for installation, app registration and .env values.

Platform Activity, system browser, secure device handoff and Android Keystore storage.

```sh
# JDK 17+, Android SDK platform 35; configure local.properties or ANDROID_HOME.
./gradlew :app:assembleDebug -PsampleBackendUrl=https://your-sample-backend.example
# Install the resulting debug APK, start the HTTPS Node backend separately:
npm start
```

MainActivity.kt uses ACTION_VIEW to open the system browser. SecureRandom and SHA-256 create device PKCE. Session and pending-flow data are AES-GCM encrypted under a non-exportable Android Keystore key and stored in private SharedPreferences. The app does not bundle an app secret. Network calls use HttpsURLConnection with platform TLS validation, bounded connect/read timeouts and no API redirect following.

Set MOBILE_RETURN_URI=smartbook-android-native-sample://auth/complete on the backend. AndroidManifest.xml registers that scheme/host/path and disables cleartext traffic and backups. The backend URL is a Gradle property compiled as a public URL, never a credential. The sample targets SDK 35 and requires API 24+. For release, configure your app ID/signing and verified App Links with assetlinks.json, then test deep-link interception, cancellation, expired sessions, process recreation and wallet-app return. The included Gradle wrapper is from the existing development workspace and remains under the Gradle wrapper's own license.
