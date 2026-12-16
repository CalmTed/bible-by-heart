import Core
import UIKit

/// Shown on a start when the old app's data is there but could not be moved: says calmly that
/// nothing is lost, and offers to try again, to send a report, or to go on for now. The old data
/// is only ever read, so it stays as it was whatever the person picks.
///
/// `tryAgain` runs the move again and calls back with the new reason when it missed again; on a
/// miss the screen stays and says so. `missedAgain` is true for a screen built again after such a try.
@MainActor
final class MoveMissedScreen: Screen {
    private let theme: () -> Theme
    private let clock: FrameClock
    private let strings: Strings
    private let tryAgain: (_ onMissedAgain: @escaping (String) -> Void) -> Void
    private let later: () -> Void

    private(set) var reason: String

    /// True while a try runs: the buttons wait for it.
    private(set) var trying = false

    /// True after a try that missed again.
    private(set) var missedAgain: Bool

    private(set) lazy var actions: [Action] = [
        Action(label: strings("move_missed_try_again")) { [weak self] in self?.runTry() },
        Action(label: strings("move_missed_report")) { [weak self] in self?.report() },
        Action(label: strings("move_missed_later")) { [weak self] in self?.later() },
    ]

    private weak var root: UIView?
    private var status: UIView?
    private var buttons: [Button] = []
    private var allParts: [UIView] = []

    init(
        kind: String,
        theme: @escaping () -> Theme,
        clock: FrameClock,
        strings: Strings,
        reason: String,
        missedAgain: Bool,
        tryAgain: @escaping (_ onMissedAgain: @escaping (String) -> Void) -> Void,
        later: @escaping () -> Void
    ) {
        self.theme = theme
        self.clock = clock
        self.strings = strings
        self.reason = reason
        self.missedAgain = missedAgain
        self.tryAgain = tryAgain
        self.later = later
        super.init(kind: kind)
    }

    private func runTry() {
        if trying { return }
        trying = true
        render()
        tryAgain { [weak self] newReason in
            guard let self else { return }
            reason = newReason
            trying = false
            missedAgain = true
            render()
        }
    }

    override func createView() -> UIView {
        let theme = theme()
        let p = theme.palette
        let column = ActionColumn(theme: theme, restorationId: "move_missed")
        column.addContent(Label(theme: theme, style: .title, text: strings("move_missed_title")))
        column.addContent(Label(theme: theme, style: .body, text: strings("move_missed_body"), color: p.textSecond), top: Metrics.spaceS)
        let status = Label(theme: theme, style: .body, text: strings("move_missed_again"))
        self.status = status
        column.addContent(status, top: Metrics.spaceM)
        buttons = actions.enumerated().map { i, action in
            let button = Button(theme: theme, clock: clock, kind: i == 0 ? .primary : .secondary, title: action.label, onPress: action.run)
            column.addAction(button, top: i == 0 ? ActionColumn.firstActionSpace : Metrics.spaceM)
            return button
        }
        allParts = column.parts()
        root = column
        render()
        return column
    }

    private func render() {
        status?.isHidden = !missedAgain
        buttons.forEach { $0.isEnabled = !trying }
    }

    override func parts() -> [UIView] { allParts }

    override func save(into state: inout JsonObject) {
        state[Self.reasonKey] = .string(reason)
        state[Self.missedAgainKey] = .boolean(missedAgain)
    }

    private func report() {
        guard let root else { return }
        ReportSheet.open(
            from: root,
            subject: strings("move_missed_report_subject"),
            intro: strings("move_missed_report_intro"),
            reason: reason
        )
    }

    private static let reasonKey = "reason"
    private static let missedAgainKey = "missed_again"

    /// The reason `save` wrote.
    static func reason(_ state: JsonObject) -> String {
        guard case .string(let reason)? = state[reasonKey] else { return "" }
        return reason
    }

    /// Whether `save` found a try that missed again.
    static func missedAgain(_ state: JsonObject) -> Bool {
        guard case .boolean(let again)? = state[missedAgainKey] else { return false }
        return again
    }
}
