import Core
import UIKit

/// Asked once before anything leaves the phone for the account: what is kept there, and that the
/// server can read it. `choose` hears "Keep them in my account" (`SyncChoice.on`) or "Not now".
@MainActor
final class SyncQuestionScreen: Screen {
    private let theme: () -> Theme
    private let clock: FrameClock
    private let strings: Strings
    private let choose: (SyncChoice) -> Void
    private var allParts: [UIView] = []

    init(kind: String, theme: @escaping () -> Theme, clock: FrameClock, strings: Strings, choose: @escaping (SyncChoice) -> Void) {
        self.theme = theme
        self.clock = clock
        self.strings = strings
        self.choose = choose
        super.init(kind: kind)
    }

    override func createView() -> UIView {
        let theme = theme()
        let column = ActionColumn(theme: theme, restorationId: "sync_question")
        let title = Label(theme: theme, style: .title, text: strings("sync_question_title"))
        title.accessibilityTraits = .header
        column.addContent(title)
        for text in ["sync_question_what", "sync_question_read", "sync_question_delete"] {
            column.addContent(Label(theme: theme, style: .body, text: strings(text), color: theme.palette.textSecond), top: Metrics.spaceM)
        }
        let answers: [(SyncChoice, String)] = [(.on, "sync_question_keep"), (.notNow, "sync_question_not_now")]
        for (i, (choice, label)) in answers.enumerated() {
            let button = Button(theme: theme, clock: clock, kind: i == 0 ? .primary : .secondary, title: strings(label)) { [weak self] in
                self?.choose(choice)
            }
            column.addAction(button, top: i == 0 ? ActionColumn.firstActionSpace : Metrics.spaceM)
        }
        allParts = column.parts()
        return column
    }

    override func parts() -> [UIView] { allParts }
}
