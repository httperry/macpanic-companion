import AppKit
import SwiftUI

final class SetupAppDelegate: NSObject, NSApplicationDelegate, NSWindowDelegate {
    private var window: NSWindow?

    func applicationDidFinishLaunching(_ notification: Notification) {
        let hostingController = NSHostingController(rootView: SetupView())
        let window = NSWindow(contentViewController: hostingController)
        window.title = "MacPanic Agent Setup"
        window.styleMask = [.titled, .closable, .miniaturizable]
        window.center()
        window.delegate = self
        window.makeKeyAndOrderFront(nil)
        self.window = window

        NSApp.setActivationPolicy(.regular)
        NSApp.activate(ignoringOtherApps: true)
    }

    func applicationShouldTerminateAfterLastWindowClosed(_ sender: NSApplication) -> Bool {
        true
    }
}

if CommandLine.arguments.contains("--daemon") {
    DaemonRunner().run()
} else {
    let app = NSApplication.shared
    let delegate = SetupAppDelegate()
    app.delegate = delegate
    app.run()
}
