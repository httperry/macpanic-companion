import AppKit
import Darwin
import Foundation

struct RunningAppInfo: Identifiable, Hashable {
    let bundleId: String
    let name: String

    var id: String { bundleId }
}

enum AppController {
    /// Returns regular GUI apps currently running, excluding this agent itself.
    static func runningGUIApps() -> [RunningAppInfo] {
        let selfBundleId = Bundle.main.bundleIdentifier
        var seen = Set<String>()
        var result: [RunningAppInfo] = []

        for app in NSWorkspace.shared.runningApplications {
            guard app.activationPolicy == .regular,
                  let bundleId = app.bundleIdentifier,
                  bundleId != selfBundleId,
                  !seen.contains(bundleId) else {
                continue
            }
            seen.insert(bundleId)
            let name = app.localizedName ?? bundleId
            result.append(RunningAppInfo(bundleId: bundleId, name: name))
        }

        return result.sorted { $0.name.localizedCaseInsensitiveCompare($1.name) == .orderedAscending }
    }

    /// Executes "kill" (SIGKILL, no confirmation dialogs) or "hide" (Cmd+H equivalent)
    /// against all running applications matching the user's selected bundle IDs or names.
    @discardableResult
    static func execute(action: String, targets: Set<String>) -> Int {
        guard !targets.isEmpty else { return 0 }

        let loweredTargets = Set(targets.map { $0.trimmingCharacters(in: .whitespacesAndNewlines).lowercased() })
        let selfBundleId = Bundle.main.bundleIdentifier?.lowercased()
        var affected = 0

        for app in NSWorkspace.shared.runningApplications {
            let bundleId = (app.bundleIdentifier ?? "").lowercased()
            let name = (app.localizedName ?? "").lowercased()

            if bundleId == selfBundleId { continue }

            let matches = (!bundleId.isEmpty && loweredTargets.contains(bundleId))
                || (!name.isEmpty && loweredTargets.contains(name))

            guard matches else { continue }

            switch action {
            case "kill":
                // forceTerminate sends SIGKILL via LaunchServices; fall back to POSIX SIGKILL if needed.
                if !app.forceTerminate() && app.processIdentifier > 0 {
                    Darwin.kill(app.processIdentifier, SIGKILL)
                }
                affected += 1
            case "hide":
                if app.hide() {
                    affected += 1
                }
            default:
                break
            }
        }

        return affected
    }
}
