import SwiftUI

@main
struct MacPanicAgentApp: App {
    @StateObject private var state = AgentState()

    var body: some Scene {
        MenuBarExtra("MacPanic", systemImage: state.menuBarIcon) {
            SettingsView(state: state)
        }
        .menuBarExtraStyle(.window)
    }
}
