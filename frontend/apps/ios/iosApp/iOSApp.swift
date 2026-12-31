import BackgroundTasks
import FirebaseCore
import FirebaseRemoteConfig
import SwiftUI
import Shared

private final class SwiftIosRemoteConfigBridge: IosRemoteConfigBridge {
    private let remoteConfig: RemoteConfig

    init() {
        let rc = RemoteConfig.remoteConfig()
        let settings = RemoteConfigSettings()
        #if DEBUG
        settings.minimumFetchInterval = 0
        #endif
        rc.configSettings = settings
        rc.setDefaults([
            "nav_back_stack_behavior": "DEDUPLICATE" as NSObject,
            "theme_seed_color_hex": "#2F5597" as NSObject,
            "app_icon_variant": "ORIGINAL" as NSObject,
        ])
        rc.addOnConfigUpdateListener { _, error in
            guard error == nil else { return }
            rc.activate { _, _ in
                IosRemoteConfigBridgeRegistry.shared.notifyUpdated()
            }
        }
        self.remoteConfig = rc
    }

    func fetchAndActivate(onComplete: @escaping (KotlinBoolean) -> Void) {
        remoteConfig.fetchAndActivate { status, _ in
            let activated = status == .successFetchedFromRemote || status == .successUsingPreFetchedData
            onComplete(KotlinBoolean(bool: activated))
        }
    }

    func getString(key: String) -> String? {
        let value = remoteConfig.configValue(forKey: key).stringValue
        return value.isEmpty ? nil : value
    }
}

@main
struct iOSApp: App {
    @Environment(\.scenePhase) private var scenePhase

    init() {
        if FirebaseApp.app() == nil, Bundle.main.path(forResource: "GoogleService-Info", ofType: "plist") != nil {
            FirebaseApp.configure()
        }
        IosRemoteConfigBridgeRegistry.shared.register(bridge: SwiftIosRemoteConfigBridge())
        _ = MainViewControllerKt.doInitIosApp()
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
