# MacPanic Companion (Android Kotlin App)

Kotlin Android app that detects **simultaneous Volume Up + Volume Down** presses (single vs. double) both when the **screen is ON** and when the **screen is OFF**, and vibrates accordingly.

## Gestures

- **Single `Vol Up + Vol Down` press** → **1 crisp vibration** (triggers **Hide** when relay sending is enabled).
- **Double `Vol Up + Vol Down` press** (two presses within `500ms`) → **2 strong vibrations** (triggers **Hide first, then Force Quit** when relay sending is enabled).

By default, **Send triggers to Relay Server** is turned **OFF** so you can test single vs. double press detection and vibrations locally first.

## How Screen-ON & Screen-OFF Detection Work

- **Screen ON (`PanicAccessibilityService`):** Enable **MacPanic Button Listener** under **Settings → Accessibility** to read hardware `KEYCODE_VOLUME_UP` and `KEYCODE_VOLUME_DOWN` presses directly across all apps.
- **Screen OFF (`ScreenOffVolumeService`):** Runs a foreground `mediaPlayback` service that activates a silent `AudioTrack` + `MediaSession` (`VolumeProvider`) only while the display is off, allowing Android to deliver volume button events even with the screen locked. When the screen turns back on, the audio session pauses automatically so normal media and volume controls stay unaffected.

> **Device Note:** Screen-off volume routing depends on Android's `MediaSession` focus—if another media app (such as Spotify) is actively playing audio, that app owns the media session. Use the live **Last raw input** counter in the app to verify how your specific device reports screen-off volume presses.

## Building

Debug APKs are built automatically by `.github/workflows/build-android.yml`, or locally via:

```bash
gradle assembleDebug
```
