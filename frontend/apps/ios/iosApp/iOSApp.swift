import BackgroundTasks
import SwiftUI
import Shared

@main
struct iOSApp: App {
    @Environment(\.scenePhase) private var scenePhase

    init() {
        MainViewControllerKt.initIosApp()
        BGTaskScheduler.shared.register(
            forTaskWithIdentifier: IosBackgroundSyncScheduler.companion.REFRESH_TASK_IDENTIFIER,
            using: nil
        ) { task in
            guard let refreshTask = task as? BGAppRefreshTask else {
                task.setTaskCompleted(success: false)
                return
            }
            let cancel = IosBackgroundSyncSchedulerKt.performIosBackgroundRefresh { success in
                refreshTask.setTaskCompleted(success: success.boolValue)
            }
            refreshTask.expirationHandler = {
                cancel()
                refreshTask.setTaskCompleted(success: false)
            }
        }
    }

    var body: some Scene {
        WindowGroup {
            ContentView()
        }
        .onChange(of: scenePhase) { _, newPhase in
            switch newPhase {
            case .active:
                IosBackgroundSyncSchedulerKt.onIosScenePhaseChanged(isActive: true)
            case .background:
                IosBackgroundSyncSchedulerKt.onIosScenePhaseChanged(isActive: false)
            default:
                break
            }
        }
    }
}
