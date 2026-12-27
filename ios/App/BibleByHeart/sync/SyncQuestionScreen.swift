import Core
import UIKit

/// Asked once before anything leaves the phone for the account: what is kept there, and that the
/// server can read it. `choose` hears "Keep them in my account" (`SyncChoice.on`) or "Not now". With
/// another account in `asked`, the phone holds another account's records, and it asks whose they are first: the same
/// person's join this account (`OtherRecords.add`), someone else's leave the phone (`OtherRecords.remove`).
/// A history removed from this phone is said to come back.
/// The sword stands in the room above the words, as on the welcome.
@MainActor
final class SyncQuestionScreen: Screen {
    /// The sword's share of the screen's height.
    private static let pictureShare: CGFloat = 0.16

    private let theme: () -> Theme
    private let clock: FrameClock
    private let strings: Strings
    private let asked: SyncQuestion
    private var other: OtherAccount? { asked.other }
    private let choose: (SyncChoice, OtherRecords?) -> Void
    private var allParts: [UIView] = []

    init(
        kind: String, theme: @escaping () -> Theme, clock: FrameClock, strings: Strings, asked: SyncQuestion,
        choose: @escaping (SyncChoice, OtherRecords?) -> Void
    ) {
        self.theme = theme
        self.clock = clock
        self.strings = strings
        self.asked = asked
        self.choose = choose
        super.init(kind: kind)
    }

    override func createView() -> UIView {
        let theme = theme()
        let p = theme.palette
        let column = ActionColumn(theme: theme, restorationId: "sync_question")
        let height = Float(UIScreen.main.bounds.height * Self.pictureShare)
        column.addContent(ArtworkView(Sword.of(trainedToday: true, lineColor: p.accent), theme: theme, height: height))
        let title = Label(theme: theme, style: .title, text: strings(other == nil ? "sync_question_title" : "sync_question_other_title"))
        title.accessibilityTraits = .header
        column.addContent(title, top: Metrics.spaceXXL)
        var texts = ["sync_question_what", "sync_question_read", "sync_question_delete"]
        if let other {
            let unsynced = other.unsynced == 0 ? "" : " " + strings.plural("sync_question_other_unsynced", other.unsynced)
            let kept = Label(theme: theme, style: .body, text: strings("sync_question_other_kept") + unsynced)
            column.addContent(kept, top: Metrics.spaceM)
            texts = ["sync_question_other_someone", "sync_question_what", "sync_question_read"]
        }
        if other == nil, asked.historyReturns {
            column.addContent(Label(theme: theme, style: .body, text: strings("sync_question_history")), top: Metrics.spaceM)
        }
        for text in texts {
            column.addContent(Label(theme: theme, style: .body, text: strings(text), color: p.textSecond), top: Metrics.spaceM)
        }
        for (i, answer) in answers.enumerated() {
            let button = Button(theme: theme, clock: clock, kind: i == 0 ? .primary : .secondary, title: strings(answer.label)) {
                [weak self] in self?.choose(answer.choice, answer.records)
            }
            column.addAction(button, top: i == 0 ? ActionColumn.firstActionSpace : Metrics.spaceM)
        }
        allParts = column.parts()
        return column
    }

    private var answers: [(label: String, choice: SyncChoice, records: OtherRecords?)] {
        if other == nil { return [("sync_question_keep", .on, nil), ("sync_question_not_now", .notNow, nil)] }
        return [
            ("sync_question_other_mine", .on, .add), ("sync_question_other_not_mine", .on, .remove),
            ("sync_question_not_now", .notNow, nil),
        ]
    }

    override func parts() -> [UIView] { allParts }
}
