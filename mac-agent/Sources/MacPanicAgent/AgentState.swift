import Foundation
import SwiftUI

@MainActor
final class AgentState: ObservableObject {
    private enum Keys {
        static let serverURL = "macpanic.serverURL"
        static let authToken = "macpanic.authToken"
        static let targets = "macpanic.targets"
        static let maxAgeSeconds = "macpanic.maxAgeSeconds"
    }

    @Published var serverURL: String
    @Published var authToken: String
    @Published var targets: Set<String>
    @Published var maxAgeSeconds: Double
    @Published var status: WebSocketClient.Status = .disconnected
    @Published var runningApps: [RunningAppInfo] = []
    @Published var lastEventText: String = "No commands received yet."

    private let client = WebSocketClient()
    private var seenCommandIDs: [String] = []

    var menuBarIcon: String {
        switch status {
        case .connected: return "bolt.shield.fill"
        case .connecting: return "bolt.shield"
        case .disconnected, .error: return "exclamationmark.shield"
        }
    }

    init() {
        let defaults = UserDefaults.standard
        self.serverURL = defaults.string(forKey: Keys.serverURL) ?? ""
        self.authToken = defaults.string(forKey: Keys.authToken) ?? ""
        self.targets = Set(defaults.stringArray(forKey: Keys.targets) ?? [])
        let savedMaxAge = defaults.double(forKey: Keys.maxAgeSeconds)
        self.maxAgeSeconds = savedMaxAge > 0 ? savedMaxAge : 15

        client.onStatusChange = { [weak self] newStatus in
            self?.status = newStatus
        }
        client.onCommand = { [weak self] msg in
            self?.handleCommand(msg)
        }

        refreshRunningApps()
        if !serverURL.isEmpty && !authToken.isEmpty {
            client.connect(serverURL: serverURL, authToken: authToken)
        }
    }

    func refreshRunningApps() {
        runningApps = AppController.runningGUIApps()
    }

    func saveAndConnect() {
        let defaults = UserDefaults.standard
        defaults.set(serverURL.trimmingCharacters(in: .whitespacesAndNewlines), forKey: Keys.serverURL)
        defaults.set(authToken.trimmingCharacters(in: .whitespacesAndNewlines), forKey: Keys.authToken)
        defaults.set(maxAgeSeconds, forKey: Keys.maxAgeSeconds)
        client.connect(serverURL: serverURL, authToken: authToken)
    }

    func disconnect() {
        client.disconnect()
    }

    func toggleTarget(_ identifier: String) {
        if targets.contains(identifier) {
            targets.remove(identifier)
        } else {
            targets.insert(identifier)
        }
        persistTargets()
    }

    func addCustomTarget(_ raw: String) {
        let trimmed = raw.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty else { return }
        targets.insert(trimmed)
        persistTargets()
    }

    func removeTarget(_ identifier: String) {
        targets.remove(identifier)
        persistTargets()
    }

    func runLocalAction(_ action: String) {
        let count = AppController.execute(action: action, targets: targets)
        let label = action == "kill" ? "Force Quit" : "Hide"
        lastEventText = "\(formattedNow()) — Local \(label) affected \(count) app(s)."
        refreshRunningApps()
    }

    private func persistTargets() {
        UserDefaults.standard.set(Array(targets).sorted(), forKey: Keys.targets)
    }

    private func handleCommand(_ msg: RelayMessage) {
        guard let action = msg.action, action == "kill" || action == "hide" else {
            return
        }

        if let id = msg.id {
            if seenCommandIDs.contains(id) {
                return
            }
            seenCommandIDs.append(id)
            if seenCommandIDs.count > 100 {
                seenCommandIDs.removeFirst()
            }
        }

        // Guard against stale commands arriving after Mac sleep/wake.
        if let ts = msg.timestamp {
            let nowMs = Int64(Date().timeIntervalSince1970 * 1000)
            let ageMs = nowMs - ts
            let maxAgeMs = Int64(maxAgeSeconds * 1000)
            if ageMs > maxAgeMs || ageMs < -60_000 {
                lastEventText = "\(formattedNow()) — Ignored stale '\(action)' (\(ageMs)ms old)."
                return
            }
        }

        let count = AppController.execute(action: action, targets: targets)
        let label = action == "kill" ? "Force Quit" : "Hide"
        lastEventText = "\(formattedNow()) — Remote \(label) affected \(count) app(s)."
        refreshRunningApps()
    }

    private func formattedNow() -> String {
        let formatter = DateFormatter()
        formatter.timeStyle = .medium
        return formatter.string(from: Date())
    }
}
