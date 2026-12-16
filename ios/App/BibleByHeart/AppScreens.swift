import Core
import UIKit

/// The app's screens and the ways between them: each screen is built here, knows where its
/// actions lead, and is built again here from its kind when the stack is restored.
///
/// A first start greets with the welcome, what the app is for and what it is not, which leads to
/// choosing passages or straight home. Every screen speaks through `strings` and looks as
/// `theme` says, asked each time a screen is built.
@MainActor
final class AppScreens {
    private let theme: () -> Theme
    private let clock: FrameClock
    private let strings: Strings

    init(theme: @escaping () -> Theme, clock: FrameClock, strings: Strings) {
        self.theme = theme
        self.clock = clock
        self.strings = strings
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
            // The passage picker and home have no screens in the iPhone app: these buttons do nothing.
            actions: [
                Action(label: strings("welcome_choose_passages")) {},
                Action(label: strings("welcome_go_home")) {},
            ]
        )
    }

    /// The screen `saved` describes, built again as it was left; nil for a kind this app does not know.
    func create(_ saved: SavedScreen) -> Screen? {
        switch saved.kind {
        case Self.welcomeKind: welcome()
        default: nil
        }
    }

    static let welcomeKind = "welcome"
}
