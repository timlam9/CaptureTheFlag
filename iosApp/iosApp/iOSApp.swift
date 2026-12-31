import SwiftUI
import GoogleSignIn
import Shared

@main
struct iOSApp: App {

    init() {
        MainViewControllerKt.startApp(socialLogin: SocialLogin.make())
    }

    var body: some Scene {
        WindowGroup {
            ComposeView()
                .ignoresSafeArea()
                .statusBarHidden()
                .onOpenURL { GIDSignIn.sharedInstance.handle($0) }
        }
    }
}

struct ComposeView: UIViewControllerRepresentable {

    func makeUIViewController(context: Context) -> UIViewController {
        MainViewControllerKt.MainViewController()
    }

    func updateUIViewController(_ uiViewController: UIViewController, context: Context) {}
}
