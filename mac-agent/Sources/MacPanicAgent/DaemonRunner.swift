import Foundation

final class DaemonRunner {
    private let client = WebSocketClient()
    private var config: AgentConfig
    private var seenCommandIDs: [String] = []

    init() {
        self.config = ConfigStore.load()
    }

    func run() -> Never {
        log("Starting MacPanicAgent background daemon (targets=\(config.targets.count))")

        client.onStatusChange = { [weak self] status in
            self?.log("WebSocket status: \(status.label)")
        }

        client.onCommand = { [weak self] msg in
            self?.handleCommand(msg)
        }

        if !config.serverURL.isEmpty && !config.authToken.isEmpty {
            client.connect(serverURL: config.serverURL, authToken: config.authToken)
        } else {
            log("Missing serverURL or authToken in \(ConfigStore.configURL.path). Waiting for setup.")
        }

        RunLoop.main.run()
        fatalError("RunLoop exited unexpectedly")
    }

    private func handleCommand(_ msg: RelayMessage) {
        // Reload config on each command so edits from setup take effect immediately.
        config = ConfigStore.load()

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

        if let ts = msg.timestamp {
            let nowMs = Int64(Date().timeIntervalSince1970 * 1000)
            let ageMs = nowMs - ts
            let maxAgeMs = Int64(config.maxAgeSeconds * 1000)
            if ageMs > maxAgeMs || ageMs < -60_000 {
                log("Ignored stale '\(action)' command (\(ageMs)ms old)")
                return
            }
        }

        let affected = AppController.execute(action: action, targets: config.targets)
        log("Executed '\(action)' on \(affected) running app(s)")
    }

    private func log(_ message: String) {
        let timestamp = ISO8601DateFormatter().string(from: Date())
        print("[\(timestamp)] \(message)")
        fflush(stdout)
    }
}
