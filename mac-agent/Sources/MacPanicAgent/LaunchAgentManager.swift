import Foundation

enum LaunchAgentManager {
    static let label = "com.macpanic.agent"

    static var launchAgentsDir: URL {
        FileManager.default.homeDirectoryForCurrentUser
            .appendingPathComponent("Library/LaunchAgents", isDirectory: true)
    }

    static var plistURL: URL {
        launchAgentsDir.appendingPathComponent("\(label).plist")
    }

    static var isInstalled: Bool {
        FileManager.default.fileExists(atPath: plistURL.path)
    }

    static func currentExecutablePath() -> String {
        Bundle.main.executableURL?.standardizedFileURL.path
            ?? ProcessInfo.processInfo.arguments.first
            ?? "/Applications/MacPanicAgent.app/Contents/MacOS/MacPanicAgent"
    }

    static func installAndStart() throws {
        try FileManager.default.createDirectory(at: launchAgentsDir, withIntermediateDirectories: true)
        try FileManager.default.createDirectory(at: ConfigStore.appSupportDir, withIntermediateDirectories: true)

        let exePath = currentExecutablePath()
        let logPath = ConfigStore.logFileURL.path

        let plist: [String: Any] = [
            "Label": label,
            "ProgramArguments": [exePath, "--daemon"],
            "RunAtLoad": true,
            "KeepAlive": true,
            "StandardOutPath": logPath,
            "StandardErrorPath": logPath
        ]

        let data = try PropertyListSerialization.data(fromPropertyList: plist, format: .xml, options: 0)
        try data.write(to: plistURL, options: .atomic)

        // Reload cleanly into the user's GUI launchd domain.
        _ = runLaunchctl(["unload", plistURL.path])
        let loadResult = runLaunchctl(["load", "-w", plistURL.path])
        if loadResult != 0 {
            throw NSError(
                domain: "LaunchAgentManager",
                code: Int(loadResult),
                userInfo: [NSLocalizedDescriptionKey: "launchctl load failed with exit code \(loadResult)"]
            )
        }
    }

    static func uninstall() {
        _ = runLaunchctl(["unload", "-w", plistURL.path])
        try? FileManager.default.removeItem(at: plistURL)
    }

    @discardableResult
    private static func runLaunchctl(_ args: [String]) -> Int32 {
        let process = Process()
        process.executableURL = URL(fileURLWithPath: "/bin/launchctl")
        process.arguments = args
        process.standardOutput = Pipe()
        process.standardError = Pipe()
        do {
            try process.run()
            process.waitUntilExit()
            return process.terminationStatus
        } catch {
            return -1
        }
    }
}
