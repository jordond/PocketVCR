import Combine
import KotlinModules
import SwiftUI

struct ComposeView: UIViewControllerRepresentable {
    func makeUIViewController(context: Context) -> some UIViewController {
        ViewControllerKt.ViewController()
    }
    func updateUIViewController(_ uiViewController: UIViewControllerType, context: Context) {}
}

/// Holds what the Compose screens ask of the system bars. SwiftUI owns them, so it has to be told.
final class DisplayModel: ObservableObject {
    @Published var systemBarsHidden = false

    init() {
        IosDisplay.shared.observeSystemBars { [weak self] hidden in
            self?.systemBarsHidden = hidden.boolValue
        }
    }
}

struct ContentView: View {
    @StateObject private var display = DisplayModel()

    var body: some View {
        ComposeView()
            .ignoresSafeArea()
            .statusBarHidden(display.systemBarsHidden)
            .persistentSystemOverlays(display.systemBarsHidden ? .hidden : .automatic)
    }
}

/// UIKit asks the application delegate which orientations are allowed. Answering with what the
/// Compose screens asked for is what makes a fullscreen orientation hold.
final class AppDelegate: NSObject, UIApplicationDelegate {
    func application(
        _ application: UIApplication,
        supportedInterfaceOrientationsFor window: UIWindow?
    ) -> UIInterfaceOrientationMask {
        UIInterfaceOrientationMask(rawValue: UInt(IosDisplay.shared.orientations))
    }

    func application(
        _ application: UIApplication,
        didFinishLaunchingWithOptions launchOptions: [UIApplication.LaunchOptionsKey: Any]? = nil
    ) -> Bool {
        // First, so a failure in anything after it is reported.
        IosCrashReporting.shared.start()
        IosExportBackgroundRegistration.shared.register()
        IosDisplay.shared.observeOrientations {
            for case let scene as UIWindowScene in UIApplication.shared.connectedScenes {
                for window in scene.windows {
                    window.rootViewController?.setNeedsUpdateOfSupportedInterfaceOrientations()
                }
            }
        }
        return true
    }
}

@main
struct iosApp: App {
    @UIApplicationDelegateAdaptor(AppDelegate.self) private var appDelegate

    var body: some Scene {
        WindowGroup {
            ContentView()
        }
    }
}
