import AppKit
import SwiftUI
import UniformTypeIdentifiers

@MainActor
final class SetupViewModel: ObservableObject {
    @Published var config: AgentConfig
    @Published var runningApps: [RunningAppInfo] = []
    @Published var customNameInput: String = ""
    @Published var statusMessage: String = ""
    @Published var isDaemonInstalled: Bool

    init() {
        self.config = ConfigStore.load()
        self.isDaemonInstalled = LaunchAgentManager.isInstalled
        self.runningApps = AppController.runningGUIApps()
    }

    func refreshRunningApps() {
        runningApps = AppController.runningGUIApps()
    }

    func pickAppsFromFinder() {
        let panel = NSOpenPanel()
        panel.title = "Select Applications (.app) to Control"
        panel.message = "Choose any .app bundle (including apps stored outside /Applications)"
        panel.allowedContentTypes = [.applicationBundle]
        panel.canChooseFiles = true
        panel.canChooseDirectories = false
        panel.allowsMultipleSelection = true
        panel.treatsFilePackagesAsDirectories = false

        if panel.runModal() == .OK {
            for url in panel.urls {
                let picked = TargetApp.fromAppBundle(url: url)
                addUniqueTarget(picked)
            }
        }
    }

    func addRunningApp(_ app: RunningAppInfo) {
        let target = TargetApp(
            displayName: app.name,
            bundleId: app.bundleId.isEmpty ? nil : app.bundleId,
            appPath: app.appPath
        )
        addUniqueTarget(target)
    }

    func addCustomName() {
        let trimmed = customNameInput.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty else { return }
        addUniqueTarget(TargetApp(displayName: trimmed, executableName: trimmed))
        customNameInput = ""
    }

    func removeTarget(_ target: TargetApp) {
        config.targets.removeAll { $0.id == target.id }
    }

    func saveAndInstallService() {
        config.serverURL = config.serverURL.trimmingCharacters(in: .whitespacesAndNewlines)
        config.authToken = config.authToken.trimmingCharacters(in: .whitespacesAndNewlines)

        do {
            try ConfigStore.save(config)
            try LaunchAgentManager.installAndStart()
            isDaemonInstalled = true
            statusMessage = "Saved & started invisible background service. You can close this setup window."
        } catch {
            statusMessage = "Error: \(error.localizedDescription)"
        }
    }

    func uninstallService() {
        LaunchAgentManager.uninstall()
        isDaemonInstalled = false
        statusMessage = "Background service stopped and removed from LaunchAgents."
    }

    func testAction(_ action: String) {
        let affected = AppController.execute(action: action, targets: config.targets)
        let label = action == "kill" ? "Hide + Force Quit" : "Hide"
        statusMessage = "Test '\(label)' affected \(affected) running app(s)."
        refreshRunningApps()
    }

    private func addUniqueTarget(_ target: TargetApp) {
        let alreadyExists = config.targets.contains { existing in
            if let ep = existing.appPath, let tp = target.appPath,
               ep.caseInsensitiveCompare(tp) == .orderedSame {
                return true
            }
            if let eb = existing.bundleId, let tb = target.bundleId,
               !eb.isEmpty, eb.caseInsensitiveCompare(tb) == .orderedSame,
               existing.appPath == target.appPath {
                return true
            }
            return false
        }
        if !alreadyExists {
            config.targets.append(target)
        }
    }
}

struct SetupView: View {
    @StateObject private var vm = SetupViewModel()

    var body: some View {
        VStack(alignment: .leading, spacing: 14) {
            HStack {
                VStack(alignment: .leading, spacing: 2) {
                    Text("MacPanic Background Agent Setup")
                        .font(.title3.bold())
                    Text("Runs invisibly via launchd (no Dock or menu bar icon). Re-open this app anytime to edit.")
                        .font(.caption)
                        .foregroundStyle(.secondary)
                }
                Spacer()
                Text(vm.isDaemonInstalled ? "Service: Active" : "Service: Not Installed")
                    .font(.caption.bold())
                    .padding(.horizontal, 8)
                    .padding(.vertical, 4)
                    .background(vm.isDaemonInstalled ? Color.green.opacity(0.2) : Color.orange.opacity(0.2))
                    .clipShape(Capsule())
            }

            Divider()

            VStack(alignment: .leading, spacing: 6) {
                Text("Relay Server URL (wss://... or https://...)")
                    .font(.caption)
                    .foregroundStyle(.secondary)
                TextField("wss://your-relay.example.com/ws", text: $vm.config.serverURL)
                    .textFieldStyle(.roundedBorder)

                Text("Auth Token")
                    .font(.caption)
                    .foregroundStyle(.secondary)
                SecureField("Bearer token", text: $vm.config.authToken)
                    .textFieldStyle(.roundedBorder)

                HStack {
                    Text("Command Expiry (TTL): \(Int(vm.config.maxAgeSeconds))s")
                        .font(.caption)
                        .foregroundStyle(.secondary)
                    Slider(value: $vm.config.maxAgeSeconds, in: 5...60, step: 5)
                }
            }

            Divider()

            HStack {
                Text("Target Apps (\(vm.config.targets.count))")
                    .font(.subheadline.bold())
                Spacer()
                Button("Choose .app from Finder...") {
                    vm.pickAppsFromFinder()
                }
                .buttonStyle(.borderedProminent)
                .controlSize(.small)
            }

            List {
                ForEach(vm.config.targets) { target in
                    HStack {
                        VStack(alignment: .leading, spacing: 2) {
                            Text(target.displayName)
                                .font(.body.weight(.medium))
                            if let path = target.appPath, !path.isEmpty {
                                Text(path)
                                    .font(.caption2)
                                    .foregroundStyle(.secondary)
                            } else if let bid = target.bundleId, !bid.isEmpty {
                                Text("Bundle/Name: \(bid)")
                                    .font(.caption2)
                                    .foregroundStyle(.secondary)
                            } else {
                                Text("Matches app/process name: \(target.displayName)")
                                    .font(.caption2)
                                    .foregroundStyle(.secondary)
                            }
                        }
                        Spacer()
                        Button {
                            vm.removeTarget(target)
                        } label: {
                            Image(systemName: "trash")
                                .foregroundStyle(.red)
                        }
                        .buttonStyle(.plain)
                    }
                }
            }
            .frame(height: 150)

            HStack {
                TextField("Or add app/process name (e.g. Zen, Antigravity)", text: $vm.customNameInput)
                    .textFieldStyle(.roundedBorder)
                Button("Add Name") {
                    vm.addCustomName()
                }
                .controlSize(.small)

                Menu("Add Running App") {
                    Button("Refresh List") {
                        vm.refreshRunningApps()
                    }
                    Divider()
                    ForEach(vm.runningApps) { app in
                        Button("\(app.name) (\(app.appPath ?? app.bundleId))") {
                            vm.addRunningApp(app)
                        }
                    }
                }
                .controlSize(.small)
            }

            Divider()

            HStack {
                Button("Test Hide") {
                    vm.testAction("hide")
                }
                .disabled(vm.config.targets.isEmpty)

                Button("Test Hide + Force Quit", role: .destructive) {
                    vm.testAction("kill")
                }
                .disabled(vm.config.targets.isEmpty)

                Spacer()

                if vm.isDaemonInstalled {
                    Button("Uninstall Service") {
                        vm.uninstallService()
                    }
                }

                Button("Save & Install Background Service") {
                    vm.saveAndInstallService()
                }
                .buttonStyle(.borderedProminent)
            }

            if !vm.statusMessage.isEmpty {
                Text(vm.statusMessage)
                    .font(.caption)
                    .foregroundStyle(.secondary)
            }
        }
        .padding(18)
        .frame(width: 560, height: 560)
    }
}
