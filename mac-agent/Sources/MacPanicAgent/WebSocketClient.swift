import Foundation

struct RelayMessage: Decodable {
    let type: String
    let id: String?
    let action: String?
    let timestamp: Int64?
}

final class WebSocketClient {
    enum Status: Equatable {
        case disconnected
        case connecting
        case connected
        case error(String)

        var label: String {
            switch self {
            case .disconnected: return "Disconnected"
            case .connecting: return "Connecting..."
            case .connected: return "Connected"
            case .error(let message): return "Error: \(message)"
            }
        }
    }

    private let session: URLSession
    private var task: URLSessionWebSocketTask?
    private var pingTimer: Timer?
    private var reconnectWorkItem: DispatchWorkItem?
    private var shouldReconnect = false
    private var backoffSeconds: TimeInterval = 2

    private var serverURLString: String = ""
    private var authToken: String = ""

    var onStatusChange: ((Status) -> Void)?
    var onCommand: ((RelayMessage) -> Void)?

    init() {
        let config = URLSessionConfiguration.default
        config.waitsForConnectivity = true
        self.session = URLSession(configuration: config)
    }

    func connect(serverURL: String, authToken: String) {
        disconnect()
        self.serverURLString = serverURL.trimmingCharacters(in: .whitespacesAndNewlines)
        self.authToken = authToken.trimmingCharacters(in: .whitespacesAndNewlines)

        guard !self.serverURLString.isEmpty, !self.authToken.isEmpty else {
            notifyStatus(.disconnected)
            return
        }

        self.shouldReconnect = true
        self.backoffSeconds = 2
        openSocket()
    }

    func disconnect() {
        shouldReconnect = false
        reconnectWorkItem?.cancel()
        reconnectWorkItem = nil
        stopPingTimer()
        task?.cancel(with: .goingAway, reason: nil)
        task = nil
        notifyStatus(.disconnected)
    }

    private func normalizedWebSocketURL(from raw: String) -> URL? {
        var normalized = raw
        if normalized.hasPrefix("https://") {
            normalized = "wss://" + normalized.dropFirst("https://".count)
        } else if normalized.hasPrefix("http://") {
            normalized = "ws://" + normalized.dropFirst("http://".count)
        } else if !normalized.hasPrefix("ws://") && !normalized.hasPrefix("wss://") {
            normalized = "wss://" + normalized
        }

        guard var components = URLComponents(string: normalized) else { return nil }
        if components.path.isEmpty || components.path == "/" {
            components.path = "/ws"
        }
        return components.url
    }

    private func openSocket() {
        guard shouldReconnect else { return }
        guard let url = normalizedWebSocketURL(from: serverURLString) else {
            notifyStatus(.error("Invalid server URL"))
            return
        }

        notifyStatus(.connecting)

        var request = URLRequest(url: url)
        request.timeoutInterval = 20
        request.setValue("Bearer \(authToken)", forHTTPHeaderField: "Authorization")

        let wsTask = session.webSocketTask(with: request)
        self.task = wsTask
        wsTask.resume()
        startPingTimer()
        receiveNext(for: wsTask)
    }

    private func receiveNext(for wsTask: URLSessionWebSocketTask) {
        wsTask.receive { [weak self] result in
            guard let self else { return }
            guard self.task === wsTask else { return }

            switch result {
            case .success(let message):
                self.backoffSeconds = 2
                switch message {
                case .string(let text):
                    self.handleText(text)
                case .data(let data):
                    if let text = String(data: data, encoding: .utf8) {
                        self.handleText(text)
                    }
                @unknown default:
                    break
                }
                self.receiveNext(for: wsTask)

            case .failure(let error):
                self.stopPingTimer()
                self.notifyStatus(.error(error.localizedDescription))
                self.scheduleReconnect()
            }
        }
    }

    private func handleText(_ text: String) {
        guard let data = text.data(using: .utf8),
              let msg = try? JSONDecoder().decode(RelayMessage.self, from: data) else {
            return
        }

        if msg.type == "welcome" {
            notifyStatus(.connected)
            return
        }

        if msg.type == "command" {
            notifyStatus(.connected)
            DispatchQueue.main.async { [weak self] in
                self?.onCommand?(msg)
            }
        }
    }

    private func startPingTimer() {
        DispatchQueue.main.async { [weak self] in
            self?.pingTimer?.invalidate()
            self?.pingTimer = Timer.scheduledTimer(withTimeInterval: 25, repeats: true) { [weak self] _ in
                guard let self, let currentTask = self.task else { return }
                currentTask.sendPing { [weak self] error in
                    if let error {
                        self?.notifyStatus(.error(error.localizedDescription))
                        currentTask.cancel(with: .abnormalClosure, reason: nil)
                        self?.scheduleReconnect()
                    }
                }
            }
        }
    }

    private func stopPingTimer() {
        DispatchQueue.main.async { [weak self] in
            self?.pingTimer?.invalidate()
            self?.pingTimer = nil
        }
    }

    private func scheduleReconnect() {
        guard shouldReconnect else { return }
        reconnectWorkItem?.cancel()

        let delay = backoffSeconds
        backoffSeconds = min(backoffSeconds * 2, 30)

        let item = DispatchWorkItem { [weak self] in
            self?.openSocket()
        }
        reconnectWorkItem = item
        DispatchQueue.main.asyncAfter(deadline: .now() + delay, execute: item)
    }

    private func notifyStatus(_ status: Status) {
        DispatchQueue.main.async { [weak self] in
            self?.onStatusChange?(status)
        }
    }
}
