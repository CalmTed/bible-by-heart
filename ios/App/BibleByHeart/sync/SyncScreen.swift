import Core
import UIKit

/// Sync with the account, opened by its row in the settings: how it stands, when it last went to the
/// end, and when the last one stopped, why, what to do about it and what came back from the server.
/// "Sync now" syncs; "Turn off sync" asks once, then runs `turnOff`. It follows each step of `sync`.
/// The bug runs `report`.
@MainActor
final class SyncScreen: Screen {
    private let theme: () -> Theme
    private let clock: FrameClock
    private let strings: Strings
    private let sync: SyncDriver
    private let turnOff: () -> Void
    let report: () -> Void
    private var allParts: [UIView] = []
    private var following: News.Following?
    private var state: Label?
    private var stopped: Fold?
    private var advice: Label?
    private var detail: Label?
    private var now: Button?

    init(
        kind: String, theme: @escaping () -> Theme, clock: FrameClock, strings: Strings, sync: SyncDriver,
        turnOff: @escaping () -> Void, report: @escaping () -> Void
    ) {
        self.theme = theme
        self.clock = clock
        self.strings = strings
        self.sync = sync
        self.turnOff = turnOff
        self.report = report
        super.init(kind: kind)
    }

    override func createView() -> UIView {
        let theme = theme()
        let p = theme.palette
        let column = ActionColumn(theme: theme, restorationId: "sync")
        let title = Label(theme: theme, style: .title, text: strings("settings_sync"))
        title.accessibilityTraits = .header
        column.addContent(
            ReportButton.titleRow(
                theme: theme, clock: clock, strings: strings, title: title, open: { [weak self] in self?.report() },
                back: makeBackButton(theme: theme, clock: clock, strings: strings)))
        let state = Label(theme: theme, style: .body, color: p.textSecond)
        column.addContent(state, top: Metrics.spaceM)

        let advice = Label(theme: theme, style: .body)
        let detail = Label(theme: theme, style: .caption, color: p.textSecond)
        let heading = Label(theme: theme, style: .bodyStrong, text: strings("sync_stopped_title"), color: p.attention)
        let stopped = UIStackView(arrangedSubviews: [heading, advice, detail])
        stopped.axis = .vertical
        stopped.spacing = CGFloat(Metrics.spaceS)
        stopped.isLayoutMarginsRelativeArrangement = true
        let pad = CGFloat(Metrics.spaceM)
        stopped.directionalLayoutMargins = NSDirectionalEdgeInsets(top: pad, leading: pad, bottom: pad, trailing: pad)
        theme.rounded(stopped.layer, color: p.surface, radius: Metrics.corner)
        // The room over it folds with it.
        let stoppedFold = Fold(clock: clock, content: stopped, above: Metrics.spaceL, open: false)
        column.addContent(stoppedFold)

        let now = Button(theme: theme, clock: clock, title: strings("sync_now")) { [weak self] in self?.sync.ask() }
        column.addAction(now, top: ActionColumn.firstActionSpace)
        let off = Button(theme: theme, clock: clock, kind: .secondary, title: strings("sync_turn_off")) { [weak self, weak column] in
            guard let self, let host = column?.superview ?? column else { return }
            ConfirmDialog(
                theme: self.theme(), clock: self.clock, strings: self.strings,
                title: self.strings("sync_turn_off_title"), text: self.strings("sync_turn_off_text"),
                confirm: self.strings("sync_turn_off_confirm"), kind: .primary
            ) { [weak self] in self?.turnOff() }.show(in: host)
        }
        column.addAction(off, top: Metrics.spaceM)
        self.state = state
        self.stopped = stoppedFold
        self.advice = advice
        self.detail = detail
        self.now = now
        allParts = column.parts()

        following = sync.news.follow { [weak self] in MainActor.assumeIsolated { self?.show() } }
        show()
        return column
    }

    override func parts() -> [UIView] { allParts }

    private func show() {
        let shown = sync.state
        let problem = shown.running ? nil : shown.advice
        // With a reason below, the line over it only says when sync last worked.
        state?.show(problem == nil ? SyncText.line(strings, shown) : SyncText.last(strings, shown))
        // What folds away keeps its words on the way.
        if let problem {
            advice?.show(strings(SyncText.advice(problem)))
            detail?.show(shown.detail.map { SyncText.detail(strings, $0) } ?? "")
        }
        stopped?.show(problem != nil)
        now?.isEnabled = shown.agreed && !shown.running
    }
}
