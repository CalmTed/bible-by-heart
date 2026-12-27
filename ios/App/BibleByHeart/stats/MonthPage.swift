import Core
import UIKit

/// One month of the calendar: its days, then a card of what was trained in it (time spent, verses,
/// sessions, days trained), left out for a month with no day trained. A tap on a trained day runs
/// `open`. The page moves as one under a turn.
@MainActor
final class MonthPage: UIStackView {
    let days: MonthDays
    private let theme: Theme
    private let strings: Strings
    private let card = UIStackView()
    private var shown: (month: YearMonth, calendar: CalendarDays)?

    init(theme: Theme, strings: Strings, open: @escaping (LocalDate) -> Void) {
        self.theme = theme
        self.strings = strings
        days = MonthDays(theme: theme, strings: strings, open: open)
        super.init(frame: .zero)
        axis = .vertical
        card.axis = .vertical
        theme.rounded(card.layer, color: theme.palette.surface, radius: Metrics.corner)
        let pad = CGFloat(Metrics.spaceS)
        card.isLayoutMarginsRelativeArrangement = true
        card.directionalLayoutMargins = NSDirectionalEdgeInsets(top: pad, leading: pad, bottom: pad, trailing: pad)
        card.isHidden = true
        addArrangedSubview(days)
        setCustomSpacing(CGFloat(Metrics.spaceL), after: days)
        addArrangedSubview(card)
    }

    required init(coder: NSCoder) { fatalError("built in code only") }

    /// Shows `month`, named `name` for VoiceOver, from `calendar`.
    func show(_ month: YearMonth, name: String, calendar: CalendarDays) {
        days.show(month, name: name, time: calendar.time)
        if let shown, shown.month == month, shown.calendar === calendar { return }
        shown = (month, calendar)
        card.arrangedSubviews.forEach { $0.removeFromSuperview() }
        // The card stays away when the month's totals cannot be read; the days still show.
        guard let totals = try? calendar.totals(month), totals.daysTrained > 0 else {
            card.isHidden = true
            return
        }
        card.isHidden = false
        StatTiles.lay(into: card, theme: theme, tiles: tiles(totals))
    }

    private func tiles(_ totals: MonthTotals) -> [StatTiles.Tile] {
        [
            StatTiles.Tile(value: strings.duration(totals.timeMs), caption: strings("stats_time_spent")),
            totals.verses.map { StatTiles.Tile(value: "\($0)", caption: strings("stats_verses")) },
            StatTiles.Tile(value: "\(totals.sessions)", caption: strings("stats_sessions")),
            StatTiles.Tile(value: "\(totals.daysTrained)", caption: strings("calendar_days_trained")),
        ].compactMap { $0 }
    }
}
