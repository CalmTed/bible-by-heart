import Core
import UIKit

/// Shown once, on the start that moved only the old app's daily copy because its newer data could
/// not be read: a short calm note naming when the copy is from, that the day streak is kept, and
/// a way to send a report. `copiedAt` is when the copy was last changed, nil if it never was;
/// `reason` says why the newer data could not be read.
@MainActor
final class CopyMovedScreen: Screen {
    private let theme: () -> Theme
    private let clock: FrameClock
    private let strings: Strings
    let copiedAt: Int64?
    let reason: String
    private let next: () -> Void

    private(set) lazy var actions: [Action] = [
        Action(label: strings("copy_moved_continue")) { [weak self] in self?.next() },
        Action(label: strings("copy_moved_report")) { [weak self] in self?.report() },
    ]

    private weak var root: UIView?
    private var allParts: [UIView] = []

    init(
        kind: String,
        theme: @escaping () -> Theme,
        clock: FrameClock,
        strings: Strings,
        copiedAt: Int64?,
        reason: String,
        next: @escaping () -> Void
    ) {
        self.theme = theme
        self.clock = clock
        self.strings = strings
        self.copiedAt = copiedAt
        self.reason = reason
        self.next = next
        super.init(kind: kind)
    }

    override func createView() -> UIView {
        let theme = theme()
        let column = ActionColumn(theme: theme, restorationId: "copy_moved")
        column.addContent(Label(theme: theme, style: .title, text: strings("copy_moved_title")))
        column.addContent(Label(theme: theme, style: .body, text: body(), color: theme.palette.textSecond), top: Metrics.spaceS)
        for (i, action) in actions.enumerated() {
            let button = Button(theme: theme, clock: clock, kind: i == 0 ? .primary : .secondary, title: action.label, onPress: action.run)
            column.addAction(button, top: i == 0 ? ActionColumn.firstActionSpace : Metrics.spaceM)
        }
        allParts = column.parts()
        root = column
        return column
    }

    private func body() -> String {
        guard let copiedAt else { return strings("copy_moved_body_undated") }
        let dates = DateFormatter()
        dates.locale = strings.locale
        dates.dateStyle = .long
        dates.timeStyle = .short
        return strings.format("copy_moved_body", dates.string(from: Self.date(copiedAt)))
    }

    override func parts() -> [UIView] { allParts }

    override func save(into state: inout JsonObject) {
        if let copiedAt { state[Self.copiedAtKey] = .integer(copiedAt) }
        state[Self.reasonKey] = .string(reason)
    }

    /// The report names the copy's time in UTC, so it reads the same wherever it is read.
    private func report() {
        guard let root else { return }
        let instant = ISO8601DateFormatter()
        if let copiedAt, copiedAt % 1000 != 0 { instant.formatOptions.insert(.withFractionalSeconds) }
        let lines = [reason.isEmpty ? nil : reason, copiedAt.map { "copy: \(instant.string(from: Self.date($0)))" }]
        ReportSheet.open(
            from: root,
            subject: strings("copy_moved_report_subject"),
            intro: strings("copy_moved_report_intro"),
            reason: lines.compactMap { $0 }.joined(separator: "\n")
        )
    }

    private static func date(_ millis: Int64) -> Date { Date(timeIntervalSince1970: Double(millis) / 1000) }

    private static let copiedAtKey = "copied_at"
    private static let reasonKey = "reason"

    /// The copy's time `save` wrote, or nil.
    static func copiedAt(_ state: JsonObject) -> Int64? {
        guard case .integer(let at)? = state[copiedAtKey] else { return nil }
        return at
    }

    /// The reason `save` wrote.
    static func reason(_ state: JsonObject) -> String {
        guard case .string(let reason)? = state[reasonKey] else { return "" }
        return reason
    }
}
