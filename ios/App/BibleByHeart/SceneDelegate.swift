import Core
import UIKit

/// The one window: its look, its root view and the stack the system keeps while the app is away.
///
/// The person's language, theme and default translation apply from the first frame: the window
/// shows only once they are read, and on a fresh start once the old app's data is moved and the
/// first screen known (see `StartRoute`), so the launch screen stays up meanwhile and the person
/// never sees a screen that is not theirs. Disk work stays off the main thread.
final class SceneDelegate: UIResponder, UIWindowSceneDelegate {
    /// The restoration activity's type, also listed in Info.plist.
    private static let stackActivity = "com.CalmTed.bibleByHeart.stack"
    private static let stackKey = "stack"

    var window: UIWindow?
    private var screens: AppScreens?

    /// The root built for the window while its first screen is found; shown once it is.
    private var pending: RootViewController?

    /// The stack the system kept, while the look is read, so a save meanwhile does not lose it.
    private var savedWhileReading: String?

    /// The app's data of the screens shown, to send the waiting reports on a return.
    private var data: AppData?

    /// The pickers' text queues of the screens shown, fetched again when the phone comes online.
    private var sources: PickerSources?

    /// Sends the waiting reports and fetches the waiting text again whenever the phone comes
    /// online, also when the app starts online.
    private var onlineWatch: OnlineWatch?

    /// The texts of the app as last built, which the reminders are written in.
    private var strings: Strings?

    /// Text shared from another app through the share extension, until the screens show to open it.
    private var waitingShare: String?

    func sceneWillEnterForeground(_ scene: UIScene) {
        data?.sendWaitingReports()
        // Coming back to the app syncs once the person agreed, or sends the statistics they turned on.
        data?.sync.ask()
        data?.sendStatistics()
        // A day may have been trained or passed while away: the reminders are set again.
        if let data, let strings { Reminders.arm(data, strings: strings) }
    }

    func scene(_ scene: UIScene, willConnectTo session: UISceneSession, options connectionOptions: UIScene.ConnectionOptions) {
        guard let windowScene = scene as? UIWindowScene else { return }
        window = UIWindow(windowScene: windowScene)
        let saved = session.stateRestorationActivity?.userInfo?[Self.stackKey] as? String
        savedWhileReading = saved
        waitingShare = connectionOptions.urlContexts.lazy.compactMap { SharedLink.text($0.url) }.first
        AppData.readSettings(.app) { read in
            let look = (try? read.get()).map(Look.of) ?? Look()
            MainActor.assumeIsolated { [weak self] in self?.open(look, saved: saved) }
        }
    }

    /// Builds the screens in `look` and puts the `saved` stack on the window, or the start's own
    /// route when nothing usable was saved.
    @MainActor
    private func open(_ look: Look, saved: String?) {
        let root = RootViewController(look: look)
        root.onNewColors = { [weak self] in self?.relook() }
        root.savedStack = saved
        savedWhileReading = nil
        pending = root
        let strings = root.strings
        let data = AppData(
            interfaceLanguage: BookNameLanguage.of(strings.language.code) ?? .english,
            selectedTagName: strings("tag_selected_name"),
            appVersion: AppVersion.build,
            systemVersion: UIDevice.current.systemVersion,
            storage: .app,
            executor: .forApp(),
            api: AppServer.api,
            caches: .cachesDirectory,
            oldFolders: OldAppStorage.folders(
                applicationSupport: .applicationSupportDirectory,
                documents: .documentsDirectory,
                bundleId: Bundle.main.bundleIdentifier ?? ""
            ),
            server: AppServer.server,
            vault: TokenVault(),
            oldSession: OldAppKeychain()
        )
        self.data = data
        self.strings = strings
        Reminders.arm(data, strings: strings)
        let sources = PickerSources(data: data)
        self.sources = sources
        // Reports written offline go once the API answers: at the start, on each return, and
        // each time the phone comes online.
        data.sendWaitingReports()
        // A session moved from the old app learns its name and email once the server answers.
        data.completeAccount()
        // What a sync wrote may move the next reminder. Opening the app syncs once the person agreed.
        data.syncWrote = { [weak self] in
            MainActor.assumeIsolated {
                guard let self, let data = self.data, let strings = self.strings else { return }
                Reminders.arm(data, strings: strings)
            }
        }
        data.sync.ask()
        data.sendStatistics()
        if onlineWatch == nil {
            onlineWatch = OnlineWatch { [weak self] in
                self?.data?.sendWaitingReports()
                self?.sources?.retry()
                self?.data?.sync.ask()
                self?.data?.sendStatistics()
            }
        }
        let screens = AppScreens(
            theme: { [weak root] in root?.theme ?? .of(traits: .current, locale: .current) },
            clock: root.clock,
            strings: strings,
            data: data,
            sources: sources,
            newPassageTranslation: { ShippedTranslations.chosen(look.defaultTranslationId, look.language, Strings.phoneLanguage) },
            relook: { [weak self] in self?.relook() }
        )
        self.screens = screens
        if root.restore(create: screens.create) { return show(root, screens) }
        data.findStart { found in
            MainActor.assumeIsolated { [weak self] in
                guard let self, self.pending === root else { return }
                let moved = (try? found.get()).map { Look.of($0.settings) }
                // The move brought the old app's look: the screens are built again in it.
                if let moved, moved != look { return self.open(moved, saved: nil) }
                root.start([screens.first(StartRoute.of(found.map { $0.route }))])
                self.show(root, screens)
                // The start may have moved the old app's sign-in just now.
                data.completeAccount()
            }
        }
    }

    /// Builds the app again in the look as stored now, the stack as it is: after a change of
    /// language or theme, a restored backup, a removal or the day's colors, every screen shows the state as it is.
    @MainActor
    private func relook() {
        guard let root = window?.rootViewController as? RootViewController else { return }
        let saved = root.stackToSave()
        savedWhileReading = saved
        AppData.readSettings(.app) { read in
            let look = (try? read.get()).map(Look.of) ?? Look()
            MainActor.assumeIsolated { [weak self] in self?.open(look, saved: saved) }
        }
    }

    @MainActor
    private func show(_ root: RootViewController, _ screens: AppScreens) {
        pending = nil
        screens.navigator = root.navigator
        window?.rootViewController = root
        window?.makeKeyAndVisible()
        openWaitingShare()
    }

    /// A link opened while the app runs: shared text opens the passage editor. Any other link is ignored.
    func scene(_ scene: UIScene, openURLContexts contexts: Set<UIOpenURLContext>) {
        guard let text = contexts.lazy.compactMap({ SharedLink.text($0.url) }).first else { return }
        waitingShare = text
        openWaitingShare()
    }

    /// Opens the text shared from another app once, on top of the screens shown: the passage editor
    /// with the address and verse it carried. Before the screens show, showing them opens it.
    @MainActor
    private func openWaitingShare() {
        guard let text = waitingShare, let screens, let navigator = screens.navigator else { return }
        waitingShare = nil
        navigator.push(screens.sharedPassage(parseSharedPassage(text, KnownTranslation.shipped)))
    }

    /// The stack as the person left it, kept by the system and given back on the next start,
    /// also after the app was ended while away.
    func stateRestorationActivity(for scene: UIScene) -> NSUserActivity? {
        let root = window?.rootViewController as? RootViewController ?? pending
        guard let stack = root?.stackToSave() ?? savedWhileReading else { return nil }
        let activity = NSUserActivity(activityType: Self.stackActivity)
        activity.addUserInfoEntries(from: [Self.stackKey: stack])
        return activity
    }
}

/// The person's interface language, nil for the phone's, theme, text size and the translation a
/// new passage starts in, as stored.
struct Look: Equatable, Sendable {
    var language: AppLanguage?
    var appearance: Appearance = .system
    var scriptureSize: ScriptureSize = .medium
    var defaultTranslationId: String?

    static func of(_ settings: Settings) -> Look {
        Look(
            language: settings.language,
            appearance: settings.appearance,
            scriptureSize: settings.scriptureSize,
            defaultTranslationId: settings.defaultTranslationId
        )
    }
}

/// Holds the app's root view, the navigator view, and follows the phone's dark mode in the
/// person's look.
final class RootViewController: UIViewController {
    private let look: Look
    let strings: Strings
    private(set) var theme: Theme
    let clock = FrameClock.forApp()
    private lazy var navigatorView = NavigatorView(clock: clock)
    private(set) var navigator: Navigator<NavigatorView>?
    private var backSwipe: BackSwipeGesture?

    /// Runs on a new day when the screens' colors are no longer the day's.
    var onNewColors: () -> Void = {}

    /// Whether the screens were built in Easter's red.
    private let isRed = Easter.isRed(SeasonDay.get())

    /// The stack the system kept from the last run, until the screens are started.
    var savedStack: String?

    init(look: Look) {
        self.look = look
        strings = Strings.current(chosen: look.language)
        theme = Self.theme(look, traits: UITraitCollection.current, locale: strings.locale)
        super.init(nibName: nil, bundle: nil)
    }

    required init?(coder: NSCoder) { nil }

    private static func theme(_ look: Look, traits: UITraitCollection, locale: Locale) -> Theme {
        Theme.of(traits: traits, appearance: look.appearance, scriptureSize: look.scriptureSize, locale: locale)
    }

    override func loadView() {
        view = navigatorView
    }

    override func viewDidLoad() {
        super.viewDidLoad()
        view.accessibilityIdentifier = "root"
        // Easter's red comes and goes with the day, also while the app stays open.
        view.addSubview(
            DayFollower { [weak self] in
                guard let self, self.isRed != Easter.isRed(SeasonDay.get()) else { return }
                self.onNewColors()
            })
        applyTheme()
    }

    /// Puts the saved stack on the display, each screen built by `create` with what it saved;
    /// false, and nothing put, when nothing usable was saved.
    func restore(create: (SavedScreen) -> Screen?) -> Bool {
        let restored = savedStack.flatMap { saved in
            SavedStack.restore(saved) { entry in
                let screen = create(entry)
                screen?.restoreViews(entry.views)
                return screen
            }
        }
        savedStack = nil
        guard let restored else { return false }
        start(restored, opens: false)
        return true
    }

    /// Puts `stack` on the display, its top opened anew when `opens`.
    func start(_ stack: [Screen], opens: Bool = true) {
        // While the navigator is still being made, it shows the top of `stack`.
        navigatorView.wayBack = { [weak self, weak first = stack.first] screen in
            guard screen !== (self?.navigator?.screens.first ?? first) else { return nil }
            return { [weak self] in self?.navigator?.back() }
        }
        let navigator = Navigator(screens: stack, display: navigatorView, opens: opens)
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
            theme = Self.theme(look, traits: traitCollection, locale: theme.locale)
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
