# MacPanicAgent (Invisible macOS Background Service + Setup App)

Runs completely invisibly in the background via `launchd` (no menu bar icon, no Dock icon) and opens a setup window only when you launch `MacPanicAgent.app` directly.

## Features

- **Zero UI in Background (`--daemon`):** Installed as a `launchd` LaunchAgent (`~/Library/LaunchAgents/com.macpanic.agent.plist`), starting automatically at login with no menu bar or Dock presence.
- **Custom `.app` Location Picker:** During setup, click **Choose .app from Finder...** to point directly to apps in any folder (for example, Zen Browser outside `/Applications`, plus Antigravity). Targets are pre-seeded with `Zen` and `Antigravity` name/bundle defaults and can be customized freely.
- **Two Actions:**
  - `hide` (Single press): Immediately calls `NSRunningApplication.hide()` on matching apps.
  - `kill` (Double press): Immediately hides matching apps **first**, then calls `NSRunningApplication.forceTerminate()` (`SIGKILL` fallback) so windows vanish instantaneously with zero *"Leave this page?"* or *"Save changes?"* prompts.
- **Stale Command Protection:** Ignores commands older than the configured TTL (default `15s`) and deduplicates command IDs.

## Setup

1. Download `MacPanicAgent-macOS.zip` from GitHub Actions artifacts and extract `MacPanicAgent.app` (e.g., into `/Applications`).
2. First launch (unsigned CI build): Right-click `MacPanicAgent.app` → **Open** → **Open**.
3. Pick your `.app` locations (like `Zen.app` and `Antigravity.app`), enter your Relay URL + Auth Token, and click **Save & Install Background Service**.
4. Close the setup window—the background daemon stays running invisibly. Re-open `MacPanicAgent.app` anytime to edit targets or uninstall the service.

## Building Locally (macOS)

```bash
swift build -c release
```
