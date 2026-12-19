import Core
import UIKit

/// This week's bars, Monday to Sunday: each day a rounded bar as tall as its share of the week's
/// biggest day, its number at the top inside it and the day's short name under it, today's in
/// bold. A day with nothing is a low empty bar. The bars stand on the bottom of the view and grow
/// at most `barMax` points high, so on a tall screen the room left is above them.
///
/// A long press on a trained day's column runs `openDay` with that day, with a tick when haptics
/// are on (see `show`); a day with nothing trained does not answer.
///
/// Each time home opens the bars grow in: they rise from an empty day's height one after another
/// (see `growIn`).
@MainActor
final class WeekBars: UIView {
    private let theme: Theme
    private let strings: Strings
    private let openDay: (DayTotal) -> Void
    private var week: HomeWeek?
    private var haptics = true

    /// Each day's short name in capitals, as its bar shows it.
    private var names: [String] = []

    /// How far the bars have grown in, from an empty day's height (0) to their own (1).
    private var growth: AnimatedValue?
    private var grownIn: Float = 1
    private let clock: FrameClock

    private let numberFont: UIFont
    private let todayNumberFont: UIFont
    private let nameFont: UIFont
    private let todayNameFont: UIFont

    init(theme: Theme, clock: FrameClock, strings: Strings, openDay: @escaping (DayTotal) -> Void) {
        self.theme = theme
        self.clock = clock
        self.strings = strings
        self.openDay = openDay
        numberFont = theme.font(.caption)
        todayNumberFont = theme.font(TextStyle(font: .sansBold, size: TextStyle.caption.size))
        nameFont = numberFont
        todayNameFont = todayNumberFont
        super.init(frame: .zero)
        isOpaque = false
        backgroundColor = .clear
        contentMode = .redraw
        isAccessibilityElement = true
        addGestureRecognizer(UILongPressGestureRecognizer(target: self, action: #selector(pressed(_:))))
    }

    required init?(coder: NSCoder) { nil }

    /// Shows `week`; a long press ticks only when `haptics`.
    func show(_ week: HomeWeek, haptics: Bool) {
        self.haptics = haptics
        if week == self.week { return }
        let first = self.week == nil
        self.week = week
        if first && grownIn < 1 { grow() }
        // Made once per week shown, not per frame drawn: a formatter is slow to make.
        let formatter = DateFormatter()
        formatter.locale = strings.locale
        formatter.timeZone = .current
        formatter.dateFormat = "ccc"
        names = week.days.map { Self.dayName($0.date, formatter).uppercased(with: strings.locale) }
        formatter.dateFormat = "cccc"
        accessibilityLabel = week.days.map { day in
            strings.format("home_week_day", Self.dayName(day.date, formatter), day.total)
        }.joined(separator: ", ")
        setNeedsDisplay()
    }

    /// Lets the bars grow from an empty day's height one after another (see `Entrance.grown`),
    /// once there is a week to show.
    func growIn() {
        growth = nil
        grownIn = 0
        setNeedsDisplay()
        if week != nil { grow() }
    }

    private func grow() {
        let growth = AnimatedValue(clock: clock, initial: 0, threshold: 0.001) { [weak self] grown in
            self?.grownIn = grown
            self?.setNeedsDisplay()
        }
        self.growth = growth
        growth.animateTo(1, spring: Motion.gentle) { [weak self] in self?.growth = nil }
    }

    @objc private func pressed(_ gesture: UILongPressGestureRecognizer) {
        guard gesture.state == .began, let days = week?.days else { return }
        let x = Float(gesture.location(in: self).x)
        guard let i = Core.WeekBars.column(x, left: 0, width: Float(bounds.width), count: days.count), days[i].trained else { return }
        if haptics { UIImpactFeedbackGenerator(style: .medium).impactOccurred() }
        openDay(days[i])
    }

    override func draw(_ rect: CGRect) {
        guard let week, let context = UIGraphicsGetCurrentContext(), !week.days.isEmpty else { return }
        let p = theme.palette
        let count = CGFloat(week.days.count)
        let column = bounds.width / count
        let barWidth = min(column - CGFloat(Metrics.spaceS), CGFloat(Self.barWidth))
        let bottom = bounds.height - nameRoom
        let tallest = min(bottom, CGFloat(Self.barMax))
        if tallest <= 0 { return }
        let lowest = min(tallest, lowestBar)
        let most = week.days.map(\.total).max() ?? 0
        let radius = min(barWidth / 2, CGFloat(Self.barCorner))
        let pad = CGFloat(Self.numberPad)
        let nameTop = bounds.height - nameFont.lineHeight
        for (i, day) in week.days.enumerated() {
            let share = most > 0 ? CGFloat(day.total) / CGFloat(most) : 0
            let full = lowest + (tallest - lowest) * share
            let shown = lowest + (full - lowest) * CGFloat(Core.Entrance.grown(grownIn, index: i, count: week.days.count))
            let left = column * CGFloat(i) + (column - barWidth) / 2
            let box = CGRect(x: left, y: bottom - shown, width: barWidth, height: shown)
            let empty = day.total == 0
            let path = UIBezierPath(roundedRect: box, cornerRadius: radius)
            if empty {
                context.setFillColor(theme.color(p.emptyMark).cgColor)
                context.addPath(path.cgPath)
                context.fillPath()
            } else {
                fillGradient(box, path, in: context)
            }
            let today = day.date == week.today
            draw(
                Core.WeekBars.number(day.total), centeredAt: box.midX, top: box.minY + pad,
                font: today ? todayNumberFont : numberFont, color: empty ? p.textSecond : p.text
            )
            draw(
                names.indices.contains(i) ? names[i] : "", centeredAt: box.midX, top: nameTop,
                font: today ? todayNameFont : nameFont, color: today ? p.text : p.textSecond
            )
        }
    }

    private func fillGradient(_ box: CGRect, _ path: UIBezierPath, in context: CGContext) {
        let p = theme.palette
        let colors = [theme.color(p.gradientTop).cgColor, theme.color(p.gradientBottom).cgColor] as CFArray
        guard let gradient = CGGradient(colorsSpace: CGColorSpaceCreateDeviceRGB(), colors: colors, locations: [0, 1]) else { return }
        context.saveGState()
        context.addPath(path.cgPath)
        context.clip()
        context.drawLinearGradient(gradient, start: CGPoint(x: box.midX, y: box.minY), end: CGPoint(x: box.midX, y: box.maxY), options: [])
        context.restoreGState()
    }

    private func draw(_ text: String, centeredAt x: CGFloat, top: CGFloat, font: UIFont, color: UInt32) {
        let attributes: [NSAttributedString.Key: Any] = [.font: font, .foregroundColor: theme.color(color)]
        let size = (text as NSString).size(withAttributes: attributes)
        (text as NSString).draw(at: CGPoint(x: x - size.width / 2, y: top), withAttributes: attributes)
    }

    /// Under the bars: a day's name and the room above it.
    private var nameRoom: CGFloat { nameFont.lineHeight + CGFloat(Metrics.spaceXS) }

    /// An empty day's bar: its number and the room around it.
    private var lowestBar: CGFloat { numberFont.lineHeight + 2 * CGFloat(Self.numberPad) }

    /// The least height, in points, that shows every name and number with bars that still differ by `barSpread`.
    var leastHeight: CGFloat { nameRoom + lowestBar + CGFloat(Self.barSpread) }

    /// The day of `date` as `formatter` names it.
    private static func dayName(_ date: LocalDate, _ formatter: DateFormatter) -> String {
        formatter.string(from: Date(timeIntervalSince1970: TimeInterval(date.start(in: .current)) / 1000))
    }

    /// The tallest a bar gets, in points.
    private static let barMax: Float = 136

    /// The widest a bar gets, in points; on a narrow screen it is narrower.
    private static let barWidth: Float = 32

    private static let barCorner: Float = 10

    /// The least a full bar stands above an empty one, in points, so a small screen still shows which days were bigger.
    private static let barSpread: Float = 40

    /// Room around the number inside its bar, in points.
    private static let numberPad: Float = 4
}
