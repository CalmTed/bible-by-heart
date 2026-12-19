import Core
import UIKit

/// The recent days trained as a grid: a column per week, today's week at the right edge, Monday on
/// top; a day trained in amber, deeper for more verses, a day not trained in the empty-mark gray.
/// As many weeks as fit the width are shown (`Core.Heatmap`). The short names of Monday,
/// Wednesday and Friday stand at the left, a month's short name above the first week that starts
/// in it.
///
/// `clear` leaves it empty until `play` or `settle`.
@MainActor
final class Heatmap: UIView {
    private let theme: Theme
    private let strings: Strings
    private let clock: FrameClock
    private let labelFont: UIFont
    private var days: [DayTotal] = []
    private var byDate: [LocalDate: Int] = [:]
    private var today: LocalDate?

    /// The weekday names at the left, Monday's, Wednesday's and Friday's, and each month's short name.
    private var weekdayNames: [String] = []
    private var monthNames: [String] = []

    /// Time since `play` began, as a share of `Motion.popInMs`; every cell is shown in full at 1.
    private var played: Float = 1
    private var playing: FrameClock.Listener?

    init(theme: Theme, clock: FrameClock, strings: Strings) {
        self.theme = theme
        self.clock = clock
        self.strings = strings
        labelFont = theme.font(TextStyle(font: .sans, size: Self.labelSize))
        super.init(frame: .zero)
        isOpaque = false
        backgroundColor = .clear
        contentMode = .redraw
        isAccessibilityElement = true
        accessibilityLabel = strings("stats_heatmap")
        let format = DateFormatter()
        format.locale = strings.locale
        weekdayNames = [0, 2, 4].map { format.shortStandaloneWeekdaySymbols[($0 + 1) % 7].capitalized(with: strings.locale) }
        monthNames = format.shortStandaloneMonthSymbols
    }

    required init?(coder: NSCoder) { nil }

    /// Shows `days`, the oldest first and today last.
    func show(_ days: [DayTotal]) {
        self.days = days
        byDate = Dictionary(days.map { ($0.date, $0.total) }, uniquingKeysWith: { _, last in last })
        today = days.last?.date
        setNeedsDisplay()
    }

    /// Lets the cells pop in, each growing from small a little past its size and settling, in a
    /// sweep from the oldest week to today. `onEnd` runs when the last cell has settled.
    func play(_ onEnd: @escaping () -> Void) {
        clear()
        let start = clock.nowNanos()
        let listener = FrameClock.Listener { [weak self] frame in
            guard let self else { return }
            self.played = min(max(Float(frame - start) / 1_000_000 / Motion.popInMs, 0), 1)
            self.setNeedsDisplay()
            if self.played >= 1 {
                self.stop()
                onEnd()
            }
        }
        playing = listener
        clock.add(listener)
    }

    /// Shows no cell until `play` or `settle`.
    func clear() {
        stop()
        played = 0
        setNeedsDisplay()
    }

    /// Shows every cell at once, stopping a `play` under way.
    func settle() {
        stop()
        played = 1
        setNeedsDisplay()
    }

    private func stop() {
        if let playing { clock.remove(playing) }
        playing = nil
    }

    override func didMoveToWindow() {
        super.didMoveToWindow()
        if window == nil && playing != nil { settle() }
    }

    override func draw(_ rect: CGRect) {
        guard played > 0, let today, let context = UIGraphicsGetCurrentContext() else { return }
        let monthsHeight = CGFloat(Core.Heatmap.monthsHeight)
        let weeks = Core.Heatmap.weeksShown(width: Float(bounds.width), height: Float(bounds.height))
        if weeks <= 0 { return }
        let step = (bounds.height - monthsHeight) / CGFloat(Core.Heatmap.days)
        let cell = step * CGFloat(Core.Heatmap.cellShare)
        let left = bounds.width - CGFloat(weeks) * step + (step - cell)
        let most = Core.Heatmap.most(days, today: today, weeks: weeks)
        let attributes: [NSAttributedString.Key: Any] = [.font: labelFont, .foregroundColor: theme.color(theme.palette.textSecond)]
        let rowTop = { (row: Int) in monthsHeight + CGFloat(row) * step + (cell - self.labelFont.lineHeight) / 2 }
        for (i, name) in weekdayNames.enumerated() {
            let width = (name as NSString).size(withAttributes: attributes).width
            (name as NSString).draw(at: CGPoint(x: left - CGFloat(Self.labelGap) - width, y: rowTop(i * 2)), withAttributes: attributes)
        }
        for (week, monday) in Core.Heatmap.mondays(today, weeks: weeks).enumerated() {
            let x = left + CGFloat(week) * step
            if Core.Heatmap.startsMonth(monday), monthNames.indices.contains(monday.month - 1) {
                let name = monthNames[monday.month - 1] as NSString
                // The last week's month name ends at the edge rather than past it.
                let width = name.size(withAttributes: attributes).width
                name.draw(
                    at: CGPoint(x: min(x, bounds.width - width), y: monthsHeight - CGFloat(Self.monthGap) - labelFont.lineHeight),
                    withAttributes: attributes)
            }
            for row in 0..<Int(Core.Heatmap.days) {
                let date = monday.plusDays(Int64(row))
                if date > today { break }
                let pop = Core.Heatmap.pop(played, week: week, row: row, weeks: weeks)
                if pop <= 0 { continue }
                let half = cell * CGFloat(Core.Heatmap.popScale(pop)) / 2
                let center = CGPoint(x: x + cell / 2, y: monthsHeight + CGFloat(row) * step + cell / 2)
                let box = CGRect(x: center.x - half, y: center.y - half, width: half * 2, height: half * 2)
                let color = theme.color(colorOf(Core.Heatmap.tone(byDate[date] ?? 0, most: most)))
                context.setFillColor(color.withAlphaComponent(CGFloat(Core.Heatmap.popAlpha(pop))).cgColor)
                context.addPath(UIBezierPath(roundedRect: box, cornerRadius: half * CGFloat(Self.cellRound)).cgPath)
                context.fillPath()
            }
        }
    }

    private func colorOf(_ tone: Int) -> UInt32 {
        let p = theme.palette
        switch tone {
        case 0: return p.emptyMark
        case 1: return blend(p.emptyMark, p.gradientTop, Self.pale)
        case 2: return p.gradientTop
        case 3: return p.gradientBottom
        default: return blend(p.gradientBottom, p.accent, Self.deep)
        }
    }

    /// The heatmap's height, in points: seven rows of days under the months' names.
    static let height: Float = 150

    private static let cellRound: Float = 0.5
    private static let labelSize: Float = 10
    private static let labelGap: Float = 6
    private static let monthGap: Float = 5
    private static let pale: Float = 0.55
    private static let deep: Float = 0.45
}
