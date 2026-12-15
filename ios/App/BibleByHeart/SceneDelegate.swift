import Core
import UIKit

/// The one window: its look and its root view. The screens arrive with the navigator view.
final class SceneDelegate: UIResponder, UIWindowSceneDelegate {
    var window: UIWindow?

    func scene(_ scene: UIScene, willConnectTo session: UISceneSession, options connectionOptions: UIScene.ConnectionOptions) {
        guard let windowScene = scene as? UIWindowScene else { return }
        let window = UIWindow(windowScene: windowScene)
        let root = RootViewController()
        window.rootViewController = root
        window.makeKeyAndVisible()
        self.window = window
    }
}

/// Holds the app's root view and follows the phone's dark mode.
final class RootViewController: UIViewController {
    private(set) var theme = Theme.of(traits: UITraitCollection.current, locale: .current)

    override func viewDidLoad() {
        super.viewDidLoad()
        view.accessibilityIdentifier = "root"
        applyTheme()
    }

    override func traitCollectionDidChange(_ previous: UITraitCollection?) {
        super.traitCollectionDidChange(previous)
        if traitCollection.userInterfaceStyle != previous?.userInterfaceStyle {
            theme = Theme.of(traits: traitCollection, locale: theme.locale)
            applyTheme()
        }
    }

    override var preferredStatusBarStyle: UIStatusBarStyle {
        theme.isDark ? .lightContent : .darkContent
    }

    private func applyTheme() {
        view.backgroundColor = theme.color(theme.palette.background)
        setNeedsStatusBarAppearanceUpdate()
    }
}
