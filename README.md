# MacPanic Companion

Trigger instant **Force Quit** (`SIGKILL`, bypassing *"Leave this page?"* and *"Save changes?"* prompts) or **Hide** (`Cmd+H` behavior) on pre-selected macOS apps from your Android phone using volume-button combinations over any internet connection.

## Architecture

```text
[Android Companion] ──HTTPS POST──▶ [Cloud Relay Server] ──WSS Broadcast──▶ [macOS Menu Bar Agent]
  (Kotlin App)                       (Node.js + ws)                           (Swift AppKit/SwiftUI)
```

- **[`relay/`](relay/README.md)** — Lightweight Node.js HTTP + WebSocket relay server. Deployable on any free cloud tier (Render, Fly.io, Railway, VPS) with Docker or Node 18+.
- **[`mac-agent/`](mac-agent/README.md)** — Native Swift macOS 13+ menu bar app (`MacPanicAgent.app`). Connects outbound via `URLSessionWebSocketTask`, ignores stale commands (>15s old), and runs `NSRunningApplication.forceTerminate()` (`SIGKILL`) or `hide()` on your chosen apps.
- **[`android-app/`](android-app/README.md)** — Native Kotlin Android companion app using `AccessibilityService` to detect volume-key sequences anywhere while the screen is on and trigger the relay over HTTPS.

## Free CI Builds via GitHub Actions

This repository includes two workflows in `.github/workflows/`:
- **`build-mac.yml`** (`macos-latest`) — Compiles the Swift agent with SPM, packages `MacPanicAgent.app`, and uploads `MacPanicAgent-macOS.zip` as a workflow artifact.
- **`build-android.yml`** (`ubuntu-latest`) — Compiles the Android Kotlin app with Gradle and uploads `MacPanicCompanion-debug.apk` as a workflow artifact.

Push to `main` (or `master`), or trigger a workflow manually from the **Actions** tab, then download the compiled `.zip` and `.apk` directly from the run's **Artifacts** section.

## Quick Start

1. **Deploy [`relay/`](relay/README.md)** with a strong `AUTH_TOKEN` environment variable.
2. **Download & run `MacPanicAgent.app`** from GitHub Actions artifacts (on first launch on macOS, right-click → **Open** to bypass Gatekeeper for unsigned builds). Enter your relay `wss://...` URL, auth token, and check the apps you want to target.
3. **Install `MacPanicCompanion-debug.apk`** on Android, enter your relay `https://...` URL and auth token, and enable **MacPanic Button Listener** under **Settings → Accessibility**.
4. Press your configured volume button sequence (default: `Up → Up → Down` to Force Quit, `Down → Down → Down` to Hide).
