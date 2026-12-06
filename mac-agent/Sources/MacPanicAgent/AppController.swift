import AppKit
import Darwin
import Foundation

struct RunningAppInfo: Identifiable, Hashable {
    let bundleId: String
    let name: String
    let appPath: String?

    var id: String { appPath ?? bundleId }
}

enum AppController {
    /// Enumerates currently running GUI apps (including apps outside /Applications).
    static func runningGUIApps() -> [RunningAppInfo] {
        let selfPid = ProcessInfo.processInfo.processIdentifier
        let selfBundleId = Bundle.main.bundleIdentifier
        var seen = Set<String>()
        var result: [RunningAppInfo] = []

        for app in NSWorkspace.shared.runningApplications {
            guard app.activationPolicy == .regular,
                  app.processIdentifier != selfPid else {
                continue
            }
            let bundleId = app.bundleIdentifier ?? ""
            if !bundleId.isEmpty && bundleId == selfBundleId { continue }

            let appPath = app.bundleURL?.standardizedFileURL.path
            let key = appPath ?? (!bundleId.isEmpty ? bundleId : "\(app.processIdentifier)")
            if seen.contains(key) { continue }
            seen.insert(key)

            let name = app.localizedName
                ?? app.bundleURL?.deletingPathExtension().lastPathComponent
                ?? bundleId
            result.append(RunningAppInfo(bundleId: bundleId, name: name, appPath: appPath))
        }

        return result.sorted { $0.name.localizedCaseInsensitiveCompare($1.name) == .orderedAscending }
    }

    private static func matches(_ app: NSRunningApplication, target: TargetApp) -> Bool {
        if let targetPath = target.appPath?.trimmingCharacters(in: .whitespacesAndNewlines),
           !targetPath.isEmpty {
            let normalizedTarget = URL(fileURLWithPath: targetPath).standardizedFileURL.path.lowercased()
            if let bundlePath = app.bundleURL?.standardizedFileURL.path.lowercased(),
               bundlePath == normalizedTarget || bundlePath.hasPrefix(normalizedTarget + "/") {
                return true
            }
            if let execPath = app.executableURL?.standardizedFileURL.path.lowercased(),
               execPath.hasPrefix(normalizedTarget + "/") {
                return true
            }
        }

        if let targetBundle = target.bundleId?.trimmingCharacters(in: .whitespacesAndNewlines),
           !targetBundle.isEmpty,
           let appBundle = app.bundleIdentifier,
           appBundle.caseInsensitiveCompare(targetBundle) == .orderedSame {
            return true
        }

        let targetExec = target.executableName?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
        let targetName = target.displayName.trimmingCharacters(in: .whitespacesAndNewlines)
        let appName = app.localizedName ?? ""
        let appExec = app.executableURL?.lastPathComponent ?? ""

        if !targetExec.isEmpty {
            if appExec.caseInsensitiveCompare(targetExec) == .orderedSame
                || appName.caseInsensitiveCompare(targetExec) == .orderedSame {
                return true
            }
        }

        if !targetName.isEmpty {
            if appName.caseInsensitiveCompare(targetName) == .orderedSame
                || appExec.caseInsensitiveCompare(targetName) == .orderedSame
                || appName.localizedCaseInsensitiveContains(targetName) {
                return true
            }
        }

        return false
    }

    /// Executes:
    /// - "hide": immediately hides matching apps (Cmd+H equivalent)
    /// - "kill": hides matching apps first so windows vanish instantaneously, then force-terminates (SIGKILL)
    @discardableResult
    static func execute(action: String, targets: [TargetApp]) -> Int {
        guard !targets.isEmpty else { return 0 }

        let selfPid = ProcessInfo.processInfo.processIdentifier
        let selfBundleId = Bundle.main.bundleIdentifier?.lowercased()

        let matchedApps = NSWorkspace.shared.runningApplications.filter { app in
            if app.processIdentifier == selfPid { return false }
            if let bid = app.bundleIdentifier?.lowercased(), bid == selfBundleId { return false }
            return targets.contains { matches(app, target: $0) }
        }

        var affected = 0
        switch action {
        case "hide":
            for app in matchedApps {
                if app.hide() {
                    affected += 1
                }
            }

        case "kill":
            // Hide first so windows vanish immediately without waiting on process teardown.
            for app in matchedApps {
                _ = app.hide()
            }
            for app in matchedApps {
                if !app.forceTerminate() && app.processIdentifier > 0 {
                    Darwin.kill(app.processIdentifier, SIGKILL)
                }
                affected += 1
            }

        default:
            break
        }

        return affected
    }
}
