# MacPanic Companion (Android Kotlin App)

Kotlin Android app that listens for Volume button combinations via `AccessibilityService` and sends an authenticated `POST /trigger` request to your MacPanic relay server.

## Default Combos

- **Force Quit (`kill`):** `Vol Up → Vol Up → Vol Down` within 1.5s
- **Hide (`hide`):** `Vol Down × 3` within 1.5s

Both combos can be changed in the app UI (including simultaneous `Vol Up + Vol Down`).

## Notes on Android Key Interception

- Works anywhere on the device while the screen is **ON** once **MacPanic Button Listener** is enabled in **Settings → Accessibility**.
- By default, volume presses pass through normally so your phone's volume buttons continue working as expected. Toggle **Suppress volume slider** in the app if you prefer blocking volume changes entirely.
- **Screen-off limitation:** Standard Android `AccessibilityService`s do not receive hardware volume key events when the screen is turned off.

## Building

Open `android-app/` in Android Studio or build via Gradle:

```bash
gradle assembleDebug
```

Debug APKs are also built automatically by `.github/workflows/build-android.yml`.
