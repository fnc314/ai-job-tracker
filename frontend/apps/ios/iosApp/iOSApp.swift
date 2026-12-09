import SwiftUI
import Shared

@main
struct iOSApp: App {
    init() {
        MainViewControllerKt.initIosApp()
    }

    var body: some Scene {
        WindowGroup {
            ContentView()
        }
    }
}