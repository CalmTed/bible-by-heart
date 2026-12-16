import Core
import UIKit

/// The one window: its look, its root view and the stack the system keeps while the app is away.
final class SceneDelegate: UIResponder, UIWindowSceneDelegate {
    /// The restoration activity's type, also listed in Info.plist.
    private static let stackActivity = "com.CalmTed.bibleByHeart.stack"
    private static let stackKey = "stack"

    var window: UIWindow?
    private var screens: AppScreens?

    func scene(_ scene: UIScene, willConnectTo session: UISceneSession, options connectionOptions: UIScene.ConnectionOptions) {
        guard let windowScene = scene as? UIWindowScene else { return }
        let window = UIWindow(windowScene: windowScene)
        let root = RootViewController()
        root.savedStack = session.stateRestorationActivity?.userInfo?[Self.stackKey] as? String
        window.rootViewController = root
        window.makeKeyAndVisible()
        self.window = window
        let strings = root.strings
        let data = AppData(
            interfaceLanguage: BookNameLanguage.of(strings.language.code) ?? .english,
            selectedTagName: strings("tag_selected_name"),
            appVersion: Bundle.main.object(forInfoDictionaryKey: "CFBundleShortVersionString") as? String ?? "",
            systemVersion: UIDevice.current.systemVersion,
            storage: .app,
            executor: .forApp(),
            api: AppServer.api,
            caches: .cachesDirectory
        )
        let screens = AppScreens(
            theme: { [weak root] in root?.theme ?? .of(traits: .current, locale: .current) },
            clock: root.clock,
            strings: strings,
            data: data,
            sources: PickerSources(data: data)
        )
        self.screens = screens
        root.start(create: screens.create, first: { [screens.welcome(opening: true)] })
        screens.navigator = root.navigator
    }

    /// The stack as the person left it, kept by the system and given back on the next start,
    /// also after the app was ended while away.
    func stateRestorationActivity(for scene: UIScene) -> NSUserActivity? {
        guard let root = window?.rootViewController as? RootViewController, let stack = root.stackToSave() else {
            return nil
        }
        let activity = NSUserActivity(activityType: Self.stackActivity)
        activity.addUserInfoEntries(from: [Self.stackKey: stack])
        return activity
    }
}

/// Holds the app's root view, the navigator view, and follows the phone's dark mode.
final class RootViewController: UIViewController {
    /// The interface language: the phone's, as no setting is read before the first frame.
    let strings = Strings.current(chosen: nil)
    private(set) lazy var theme = Theme.of(traits: UITraitCollection.current, locale: strings.locale)
    let clock = FrameClock.forApp()
    private lazy var navigatorView = NavigatorView(clock: clock)
    private(set) var navigator: Navigator<NavigatorView>?
    private var backSwipe: BackSwipeGesture?

    /// The stack the system kept from the last run, until the screens are started.
    var savedStack: String?

    override func loadView() {
        view = navigatorView
    }

    override func viewDidLoad() {
        super.viewDidLoad()
        view.accessibilityIdentifier = "root"
        applyTheme()
    }

    /// Puts the saved stack on the display, each screen built by `create` with what it saved,
    /// or `first` when nothing usable was saved.
    func start(create: (SavedScreen) -> Screen?, first: () -> [Screen]) {
        let restored = savedStack.flatMap { saved in
            SavedStack.restore(saved) { entry in
                let screen = create(entry)
                screen?.restoreViews(entry.views)
                return screen
            }
        }
        savedStack = nil
        let navigator = Navigator(screens: restored ?? first(), display: navigatorView)
        self.navigator = navigator
        backSwipe = BackSwipeGesture(navigator: navigator, view: navigatorView)
    }

    /// The stack to keep while the app is away: the screens, or still the one the system kept
    /// when the screens have not started yet.
    func stackToSave() -> String? {
        guard let navigator else { return savedStack }
        return SavedStack.save(navigator.screens.map { $0.saved() })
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
