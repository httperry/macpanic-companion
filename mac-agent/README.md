# MacPanicAgent (macOS Swift Menu Bar App)

Native macOS 13+ Swift menu bar app (`LSUIElement`) that connects outbound to your relay server over WebSocket (`WSS`) and executes instant **Force Quit** (`SIGKILL`) or **Hide** (`NSRunningApplication.hide()`) on your pre-selected apps.

## Features

- **Zero-prompt Force Quit:** Uses `NSRunningApplication.forceTerminate()` with `SIGKILL` fallback so browsers/editors cannot block closing with *"Leave this page?"* or *"Save changes?"* dialogs.
- **Instant Hide:** Uses `NSRunningApplication.hide()` (same as `Cmd+H`) with no Accessibility permissions needed.
- **Stale Command Protection:** Rejects commands older than the configured TTL (default `15s`) and deduplicates command IDs so waking your Mac from sleep never executes old triggers.
- **Live App Picker:** Pick running GUI apps via checkboxes or add bundle IDs / app names manually.

## Building Locally (macOS)

```bash
swift build -c release
```

## First Launch from GitHub Actions Artifact

Because CI builds are unsigned (free GitHub Actions without an Apple Developer ID certificate), macOS Gatekeeper may block double-clicking the downloaded `.app` the first time. Right-click `MacPanicAgent.app` → **Open** → **Open** (or run `xattr -dr com.apple.quarantine MacPanicAgent.app`).
