import Foundation

struct TargetApp: Codable, Identifiable, Hashable {
    var id: String
    var displayName: String
    var bundleId: String?
    var appPath: String?
    var executableName: String?

    init(
        id: String = UUID().uuidString,
        displayName: String,
        bundleId: String? = nil,
        appPath: String? = nil,
        executableName: String? = nil
    ) {
        self.id = id
        self.displayName = displayName
        self.bundleId = bundleId
        self.appPath = appPath
        self.executableName = executableName
    }

    static func fromAppBundle(url: URL) -> TargetApp {
        let standardizedPath = url.standardizedFileURL.path
        let bundle = Bundle(url: url)
        let info = bundle?.infoDictionary
        let bundleId = bundle?.bundleIdentifier
        let displayName = (info?["CFBundleDisplayName"] as? String)
            ?? (info?["CFBundleName"] as? String)
            ?? url.deletingPathExtension().lastPathComponent
        let executableName = info?["CFBundleExecutable"] as? String

        return TargetApp(
            displayName: displayName,
            bundleId: bundleId,
            appPath: standardizedPath,
            executableName: executableName
        )
    }
}

struct AgentConfig: Codable {
    var serverURL: String
    var authToken: String
    var maxAgeSeconds: Double
    var targets: [TargetApp]

    static var defaultTargets: [TargetApp] {
        [
            TargetApp(displayName: "Zen", bundleId: "app.zen-browser.zen", executableName: "zen"),
            TargetApp(displayName: "Antigravity", executableName: "Antigravity")
        ]
    }

    static var emptyDefault: AgentConfig {
        AgentConfig(
            serverURL: "",
            authToken: "",
            maxAgeSeconds: 15,
            targets: defaultTargets
        )
    }
}

enum ConfigStore {
    static var appSupportDir: URL {
        let base = FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask).first!
        return base.appendingPathComponent("MacPanicAgent", isDirectory: true)
    }

    static var configURL: URL {
        appSupportDir.appendingPathComponent("config.json")
    }

    static var logFileURL: URL {
        appSupportDir.appendingPathComponent("agent.log")
    }

    static func exists() -> Bool {
        FileManager.default.fileExists(atPath: configURL.path)
    }

    static func load() -> AgentConfig {
        guard let data = try? Data(contentsOf: configURL),
              let decoded = try? JSONDecoder().decode(AgentConfig.self, from: data) else {
            return .emptyDefault
        }
        return decoded
    }

    static func save(_ config: AgentConfig) throws {
        try FileManager.default.createDirectory(at: appSupportDir, withIntermediateDirectories: true)
        let encoder = JSONEncoder()
        encoder.outputFormatting = [.prettyPrinted, .sortedKeys]
        let data = try encoder.encode(config)
        try data.write(to: configURL, options: .atomic)
    }
}
