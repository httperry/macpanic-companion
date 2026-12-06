import AppKit
import SwiftUI

struct SettingsView: View {
    @ObservedObject var state: AgentState
    @State private var customTargetInput: String = ""

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            HStack {
                Circle()
                    .fill(statusColor)
                    .frame(width: 9, height: 9)
                Text(state.status.label)
                    .font(.headline)
                    .lineLimit(1)
                Spacer()
                Button("Reconnect") {
                    state.saveAndConnect()
                }
                .controlSize(.small)
            }

            Divider()

            VStack(alignment: .leading, spacing: 6) {
                Text("Relay Server URL")
                    .font(.caption)
                    .foregroundStyle(.secondary)
                TextField("wss://your-relay.example.com/ws", text: $state.serverURL)
                    .textFieldStyle(.roundedBorder)

                Text("Auth Token")
                    .font(.caption)
                    .foregroundStyle(.secondary)
                SecureField("Bearer token", text: $state.authToken)
                    .textFieldStyle(.roundedBorder)

                HStack {
                    Text("Command TTL: \(Int(state.maxAgeSeconds))s")
                        .font(.caption)
                        .foregroundStyle(.secondary)
                    Slider(value: $state.maxAgeSeconds, in: 5...60, step: 5)
                    Button("Save") {
                        state.saveAndConnect()
                    }
                    .buttonStyle(.borderedProminent)
                    .controlSize(.small)
                }
            }

            Divider()

            HStack {
                Text("Target Apps (\(state.targets.count) selected)")
                    .font(.subheadline.bold())
                Spacer()
                Button("Refresh") {
                    state.refreshRunningApps()
                }
                .controlSize(.small)
            }

            ScrollView {
                VStack(alignment: .leading, spacing: 4) {
                    ForEach(state.runningApps) { app in
                        Toggle(isOn: Binding(
                            get: { state.targets.contains(app.bundleId) },
                            set: { _ in state.toggleTarget(app.bundleId) }
                        )) {
                            VStack(alignment: .leading, spacing: 1) {
                                Text(app.name)
                                    .font(.body)
                                Text(app.bundleId)
                                    .font(.caption2)
                                    .foregroundStyle(.secondary)
                            }
                        }
                        .toggleStyle(.checkbox)
                    }

                    let offlineTargets = state.targets
                        .filter { target in !state.runningApps.contains(where: { $0.bundleId == target }) }
                        .sorted()

                    if !offlineTargets.isEmpty {
                        Divider().padding(.vertical, 4)
                        Text("Saved (not currently running)")
                            .font(.caption)
                            .foregroundStyle(.secondary)
                        ForEach(offlineTargets, id: \.self) { target in
                            HStack {
                                Text(target)
                                    .font(.caption)
                                    .lineLimit(1)
                                Spacer()
                                Button {
                                    state.removeTarget(target)
                                } label: {
                                    Image(systemName: "xmark.circle.fill")
                                        .foregroundStyle(.secondary)
                                }
                                .buttonStyle(.plain)
                            }
                        }
                    }
                }
                .frame(maxWidth: .infinity, alignment: .leading)
            }
            .frame(height: 170)

            HStack {
                TextField("Add bundle ID or app name", text: $customTargetInput)
                    .textFieldStyle(.roundedBorder)
                Button("Add") {
                    state.addCustomTarget(customTargetInput)
                    customTargetInput = ""
                }
                .controlSize(.small)
            }

            Divider()

            HStack {
                Button("Test Hide") {
                    state.runLocalAction("hide")
                }
                .disabled(state.targets.isEmpty)

                Button("Test Force Quit", role: .destructive) {
                    state.runLocalAction("kill")
                }
                .disabled(state.targets.isEmpty)

                Spacer()

                Button("Quit Agent") {
                    NSApplication.shared.terminate(nil)
                }
            }

            Text(state.lastEventText)
                .font(.caption2)
                .foregroundStyle(.secondary)
                .lineLimit(2)
        }
        .padding(14)
        .frame(width: 370)
    }

    private var statusColor: Color {
        switch state.status {
        case .connected: return .green
        case .connecting: return .orange
        case .disconnected: return .gray
        case .error: return .red
        }
    }
}
