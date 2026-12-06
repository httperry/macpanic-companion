# MacPanic Companion

Trigger instant **Hide** (`Cmd+H` behavior) or **Hide first, then Force Quit** (`SIGKILL`, bypassing *"Leave this page?"* and *"Save changes?"* prompts) on pre-selected macOS apps from your Android phone using simultaneous **Volume Up + Volume Down** presses—working both with the screen **ON** and **OFF**, over any internet connection.

## Architecture

```text
[Android Companion] ──HTTPS POST──▶ [Cloud Relay Server] ──WSS Broadcast──▶ [macOS Background Daemon]
 (Vol Up + Vol Down)                 (Token + TTL)                           (Swift launchd Service)
```

- **[`relay/`](relay/README.md)** — Lightweight Node.js HTTP + WebSocket relay server (`POST /trigger`, `WS /ws`).
- **[`mac-agent/`](mac-agent/README.md)** — Native Swift macOS 13+ app (`MacPanicAgent.app`). Launches a one-time setup window (pre-seeded with `Zen` and `Antigravity` plus a Finder `.app` picker for apps stored in any folder), then installs an **invisible `launchd` background service** with zero Dock or menu bar presence.
- **[`android-app/`](android-app/README.md)** — Native Kotlin Android companion app detecting **single** (`1x` pulse) vs. **double** (`2x` pulse) simultaneous `Vol Up + Vol Down` presses across screen-on (`AccessibilityService`) and screen-off (`MediaSession` + silent `AudioTrack` foreground service).

## Free CI Builds via GitHub Actions

- **[`build-mac.yml`](.github/workflows/build-mac.yml)** (`macos-latest`) — Compiles a universal (`arm64` + `x86_64`) `MacPanicAgent.app` and uploads `MacPanicAgent-macOS.zip`.
- **[`build-android.yml`](.github/workflows/build-android.yml)** (`ubuntu-latest`) — Compiles the Android Kotlin app with Gradle and uploads `MacPanicCompanion-debug.apk`.

## Quick Start

1. **Test Android detection first:** Install `MacPanicCompanion-debug.apk`, enable **MacPanic Button Listener** in **Settings → Accessibility**, keep **Listen even when screen is OFF** enabled, and test single vs. double `Vol Up + Vol Down` presses (vibrates `1x` vs. `2x`).
2. **Deploy [`relay/`](relay/README.md)** with a strong `AUTH_TOKEN` environment variable.
3. **Configure [`mac-agent/`](mac-agent/README.md):** Run `MacPanicAgent.app` once, point to your `Zen.app` / `Antigravity.app` locations via Finder, enter your relay URL + token, and click **Save & Install Background Service**.
4. **Enable Relay Sending in Android:** Toggle **Send triggers to Relay Server** ON and save your relay URL + token.
