import Core
import UIKit

/// The app's screens and the ways between them: each screen is built here, knows where its
/// actions lead, and is built again here from its kind when the stack is restored.
///
/// A first start greets with the welcome, what the app is for and what it is not, which leads to
/// choosing passages or straight home. Onboarding offers the shipped translations, those of the
/// interface's language first, and the suggested passages `sources` hands over; `data` saves
/// the chosen ones. Every screen speaks through `strings` and looks as `theme` says, asked each
/// time a screen is built. The screens move on through `navigator`, set once it exists.
@MainActor
final class AppScreens {
    private let theme: () -> Theme
    private let clock: FrameClock
    private let strings: Strings
    private let data: AppData
    private let sources: PickerSources
    var navigator: Navigator<NavigatorView>?

    init(theme: @escaping () -> Theme, clock: FrameClock, strings: Strings, data: AppData, sources: PickerSources) {
        self.theme = theme
        self.clock = clock
        self.strings = strings
        self.data = data
        self.sources = sources
    }

    /// The welcome; with `opening` it plays its opening as it first shows.
    func welcome(opening: Bool = false) -> Screen {
        WelcomeScreen(
            kind: Self.welcomeKind, theme: theme, clock: clock, opening: opening,
            title: strings("welcome_title"),
            intro: strings("welcome_greeting"),
            sections: [
                WelcomeSection(
                    heading: strings("welcome_for"),
                    points: [
                        WelcomePoint(text: strings("welcome_for_offline"), icon: CheckIcon.of),
                        WelcomePoint(text: strings("welcome_for_gradual"), icon: CheckIcon.of),
                        WelcomePoint(text: strings("welcome_for_daily"), icon: CheckIcon.of),
                    ]
                ),
                WelcomeSection(
                    heading: strings("welcome_not"),
                    points: [
                        WelcomePoint(text: strings("welcome_not_game"), icon: CloseIcon.of),
                        WelcomePoint(text: strings("welcome_not_reader"), icon: CloseIcon.of),
                    ]
                ),
            ],
            // Home has no screen in the iPhone app yet: its button does nothing.
            actions: [
                Action(label: strings("welcome_choose_passages")) { [weak self] in
                    guard let self else { return }
                    self.navigator?.push(self.onboarding())
                },
                Action(label: strings("welcome_go_home")) {},
            ]
        )
    }

    /// Choosing what to learn, in the translation `translationId`, or the default one when nil or
    /// not offered; `shownIds`, `chosenIds`, `page`, `openedTopics` and `scrollY` are the
    /// recommendations in sight, the passages chosen, the page in sight, the topics opened and
    /// how far that page was scrolled when it was left.
    func onboarding(
        translationId: String? = nil,
        shownIds: [String] = [],
        chosenIds: [String] = [],
        page: Int = OnboardingScreen.forYou,
        openedTopics: [String] = [],
        scrollY: CGFloat? = nil
    ) -> Screen {
        let translations = ShippedTranslations.inOrder(BookNameLanguage.of(strings.language.code) ?? .english)
        let offered = translationId.flatMap { id in translations.contains { $0.id == id } ? id : nil }
        let data = data
        let sources = sources
        return OnboardingScreen(
            kind: Self.onboardingKind, theme: theme, clock: clock, strings: strings,
            translations: translations,
            translationId: offered ?? ShippedTranslations.chosen(nil, nil, Strings.phoneLanguage),
            loadSuggestions: { sources.loadSuggestions($0) },
            texts: sources.texts,
            suggestionTexts: sources.suggestionTexts,
            save: { translationId, chosen, onSaved in
                let saved = OnMain(onSaved)
                data.savePassages(translationId, chosen) { result in MainActor.assumeIsolated { saved.value(result) } }
            },
            // Home, training, the passage editor and the report form have no screens in the iPhone
            // app yet: once the passages are saved the passage list shows them, and the picker's
            // other buttons do nothing.
            start: { [weak self] in
                guard let self else { return }
                self.navigator?.replace([self.passageList()])
            },
            addOwn: {},
            report: {},
            shownIds: shownIds,
            chosenIds: chosenIds,
            page: page,
            openedTopics: openedTopics,
            restoredScrollY: scrollY
        )
    }

    /// The saved passages. The passage editor, the filters, the picker opened again and the report
    /// form have no screens in the iPhone app yet: their buttons do nothing.
    func passageList(scrollY: CGFloat? = nil) -> Screen {
        let data = data
        return PassageListScreen(
            kind: Self.passageListKind, theme: theme, clock: clock, strings: strings,
            loadPassages: { onLoaded in
                let loaded = OnMain(onLoaded)
                data.loadPassages { result in MainActor.assumeIsolated { loaded.value(result) } }
            },
            chooseOrder: { order, onStored in
                let stored = OnMain(onStored)
                data.chooseOrder(order) { MainActor.assumeIsolated { stored.value() } }
            },
            showWholeText: { id, whole, onStored in
                let stored = OnMain(onStored)
                data.showWholeText(id, whole) { MainActor.assumeIsolated { stored.value() } }
            },
            change: { id, change, onStored in
                let stored = OnMain(onStored)
                data.changePassage(id, change) { MainActor.assumeIsolated { stored.value() } }
            },
            open: { _ in },
            filters: {},
            suggested: {},
            byHand: {},
            report: {},
            restoredScrollY: scrollY
        )
    }

    /// The screen `saved` describes, built again as it was left; nil for a kind this app does not know.
    func create(_ saved: SavedScreen) -> Screen? {
        switch saved.kind {
        case Self.welcomeKind: welcome()
        case Self.onboardingKind:
            onboarding(
                translationId: OnboardingScreen.translationId(saved.state),
                shownIds: OnboardingScreen.shownIds(saved.state),
                chosenIds: OnboardingScreen.chosenIds(saved.state),
                page: OnboardingScreen.page(saved.state),
                openedTopics: OnboardingScreen.openedTopics(saved.state),
                scrollY: OnboardingScreen.scrollY(saved.state)
            )
        case Self.passageListKind: passageList(scrollY: PassageListScreen.scrollY(saved.state))
        default: nil
        }
    }

    static let welcomeKind = "welcome"
    static let onboardingKind = "onboarding"
    static let passageListKind = "passage_list"
}
