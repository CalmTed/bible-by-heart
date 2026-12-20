import Core
import UIKit

/// The days trained on home, in the form that fits how much the person trains (see `DaysForm` and
/// `DaysLayout`). A week's bar has its number at the top inside it and the day's short name under
/// it, today's in bold; a heatmap's day has the shade it has on the stats screen.
///
/// A tap or a long press on a trained day runs `openDay` with that day, the long one with a tick
/// when haptics are on (see `show`); a day with nothing trained does not answer.
///
/// Each time home opens the days grow in, one after another (see `growIn`). When the form changes,
/// every day moves from its old place and shape into its new one on the move spring, once, after
/// the days have grown in.
@MainActor
final class DaysChart: UIView {
    private let theme: Theme
    private let clock: FrameClock
    private let strings: Strings
    private let openDay: (DayTotal) -> Void
    private let labels: HeatmapLabels
    private let wordFont: UIFont
    private let todayWordFont: UIFont
    private var haptics = true
    private var shown: HomeDays?

    /// The days in another form that show once the present ones have grown in.
    private var waiting: HomeDays?

    /// The days in the form before this one, while the form changes.
    private var before: HomeDays?

    /// The weekdays' short names in capitals, Monday first.
    private let names: [String]

    /// How far the days have grown in, from nothing or an empty day's height (0) to their own (1).
    private var growth: AnimatedValue?
    private var grownIn: Float = 1

    /// How far the days are from the form before (0) to this one (1).
    private var change: AnimatedValue?
    private var changed: Float = 1

    /// Runs when the form shown changes, and with it `leastHeight`.
    var onFormChanged: () -> Void = {}

    init(theme: Theme, clock: FrameClock, strings: Strings, openDay: @escaping (DayTotal) -> Void) {
        self.theme = theme
        self.clock = clock
        self.strings = strings
        self.openDay = openDay
        labels = HeatmapLabels(theme: theme, strings: strings)
        wordFont = theme.font(.caption)
        todayWordFont = theme.font(TextStyle(font: .sansBold, size: TextStyle.caption.size))
        let format = DateFormatter()
        format.locale = strings.locale
        let symbols: [String] = format.shortStandaloneWeekdaySymbols
        names = (0..<7).map { symbols[($0 + 1) % 7].uppercased(with: strings.locale) }
        super.init(frame: .zero)
        isOpaque = false
        backgroundColor = .clear
        contentMode = .redraw
        isAccessibilityElement = true
        addGestureRecognizer(UITapGestureRecognizer(target: self, action: #selector(tapped(_:))))
        addGestureRecognizer(UILongPressGestureRecognizer(target: self, action: #selector(pressed(_:))))
    }

    required init?(coder: NSCoder) { nil }

    /// Shows `days`; a long press ticks only when `haptics`.
    func show(_ days: HomeDays, haptics: Bool) {
        self.haptics = haptics
        waiting = nil
        guard days != shown else { return }
        guard let old = shown else {
            put(days)
            if grownIn < 1 { grow() }
            return
        }
        if old.form == days.form || !Entrance.moves {
            put(days)
        } else if growth != nil {
            waiting = days
        } else {
            changeTo(days)
        }
    }

    /// Lets the days grow in one after another (see `DaysLayout.grown`), once there are any to show.
    func growIn() {
        if change != nil { return }
        growth = nil
        grownIn = 0
        setNeedsDisplay()
        if shown != nil { grow() }
    }

    private func grow() {
        let growth = AnimatedValue(clock: clock, initial: 0, threshold: 0.001) { [weak self] grown in
            self?.grownIn = grown
            self?.setNeedsDisplay()
        }
        self.growth = growth
        growth.animateTo(1, spring: Motion.gentle) { [weak self] in
            guard let self else { return }
            self.growth = nil
            if let waiting = self.waiting { self.changeTo(waiting) }
        }
    }

    /// Shows `days`, whose form is another one, with every day moving to its new place.
    private func changeTo(_ days: HomeDays) {
        waiting = nil
        before = shown
        changed = 0
        put(days)
        let change = AnimatedValue(clock: clock, initial: 0, threshold: 0.001) { [weak self] changed in
            self?.changed = changed
            self?.setNeedsDisplay()
        }
        self.change = change
        change.animateTo(1, spring: Motion.move) { [weak self] in
            self?.change = nil
            self?.before = nil
            self?.setNeedsDisplay()
        }
    }

    private func put(_ days: HomeDays) {
        let anotherForm = days.form != shown?.form
        shown = days
        accessibilityLabel = describe(days)
        // The room a form needs decides how big home's picture is.
        if anotherForm { onFormChanged() }
        setNeedsDisplay()
    }

    /// The week's trained days with what was trained; a heatmap, whose days are many, is only named.
    private func describe(_ days: HomeDays) -> String {
        let trained = days.form == .week ? days.days.filter(\.trained) : []
        if trained.isEmpty { return strings("home_days") }
        let format = DateFormatter()
        format.locale = strings.locale
        let symbols: [String] = format.standaloneWeekdaySymbols
        return trained.map { strings.format("home_week_day", symbols[$0.date.dayOfWeek % 7], $0.total) }.joined(separator: ", ")
    }

    private func layout(_ days: HomeDays) -> DaysLayout {
        DaysLayout(
            days, width: Float(bounds.width), height: Float(bounds.height),
            nameHeight: Float(wordFont.lineHeight), numberHeight: Float(wordFont.lineHeight))
    }

    /// The least height, in points, that shows the present form well.
    var leastHeight: CGFloat { shown.map { CGFloat(layout($0).leastHeight) } ?? 0 }

    @objc private func tapped(_ gesture: UITapGestureRecognizer) {
        if let day = day(under: gesture) { openDay(day) }
    }

    @objc private func pressed(_ gesture: UILongPressGestureRecognizer) {
        guard gesture.state == .began, let day = day(under: gesture) else { return }
        if haptics { UIImpactFeedbackGenerator(style: .medium).impactOccurred() }
        openDay(day)
    }

    /// VoiceOver's press has no place of its own, so it means no day.
    override func accessibilityActivate() -> Bool { true }

    /// The trained day under `gesture`; nil when there is none.
    private func day(under gesture: UIGestureRecognizer) -> DayTotal? {
        let at = gesture.location(in: self)
        return shown.flatMap { layout($0).dayAt(Float(at.x), Float(at.y)) }
    }

    /// A day as it is drawn: its place, corners, colors, and how much of it is seen.
    private struct Mark {
        var box: DayBox
        var radius: Float
        var top: UInt32
        var bottom: UInt32
        var alpha: Float = 1
    }

    override func draw(_ rect: CGRect) {
        guard let shown, let context = UIGraphicsGetCurrentContext() else { return }
        let layout = layout(shown)
        guard let before else {
            let marks = marks(shown, layout, grown: grownIn)
            for mark in marks { draw(mark, in: context) }
            drawWords(shown, layout, marks, seen: 1)
            return
        }
        let t = changed
        let seen = min(max(t, 0), 1)
        let oldLayout = self.layout(before)
        let from = marks(before, oldLayout, grown: 1)
        let to = marks(shown, layout, grown: 1)
        let fromByDate = Dictionary(from.map { ($0.box.day.date, $0) }, uniquingKeysWith: { first, _ in first })
        let toDates = Set(to.map(\.box.day.date))
        for mark in from where !toDates.contains(mark.box.day.date) { draw(sized(mark, 1 - t, alpha: 1 - seen), in: context) }
        for mark in to {
            let start = fromByDate[mark.box.day.date]
            draw(start.map { between($0, mark, t, seen) } ?? sized(mark, t, alpha: seen), in: context)
        }
        drawWords(before, oldLayout, from, seen: 1 - seen)
        drawWords(shown, layout, to, seen: seen)
    }

    private func marks(_ days: HomeDays, _ layout: DaysLayout, grown: Float) -> [Mark] {
        let p = theme.palette
        let most = days.days.map(\.total).max() ?? 0
        return layout.boxes.indices.map { i in
            let box = layout.grown(i, grown)
            if days.form == .week {
                let empty = box.day.total == 0
                return Mark(
                    box: box, radius: min(box.width / 2, Self.barCorner),
                    top: empty ? p.emptyMark : p.gradientTop, bottom: empty ? p.emptyMark : p.gradientBottom)
            }
            let color = Core.Heatmap.color(p, Core.Heatmap.tone(box.day.total, most: most))
            return Mark(box: box, radius: min(box.width, box.height) / 2 * Core.Heatmap.cellRound, top: color, bottom: color)
        }
    }

    private func sized(_ mark: Mark, _ scale: Float, alpha: Float) -> Mark {
        let size = max(scale, 0)
        return Mark(
            box: DaysLayout.scaled(mark.box, size), radius: mark.radius * size, top: mark.top, bottom: mark.bottom, alpha: alpha)
    }

    private func between(_ from: Mark, _ to: Mark, _ t: Float, _ seen: Float) -> Mark {
        Mark(
            box: DaysLayout.between(from.box, to.box, t), radius: from.radius + (to.radius - from.radius) * seen,
            top: blend(from.top, to.top, seen), bottom: blend(from.bottom, to.bottom, seen))
    }

    private func draw(_ mark: Mark, in context: CGContext) {
        if mark.box.width <= 0 || mark.box.height <= 0 { return }
        let box = CGRect(
            x: CGFloat(mark.box.left), y: CGFloat(mark.box.top), width: CGFloat(mark.box.width), height: CGFloat(mark.box.height))
        let radius = min(CGFloat(mark.radius), box.width / 2, box.height / 2)
        let path = UIBezierPath(roundedRect: box, cornerRadius: radius).cgPath
        let top = theme.color(mark.top).withAlphaComponent(CGFloat(mark.alpha)).cgColor
        if mark.top == mark.bottom {
            context.setFillColor(top)
            context.addPath(path)
            context.fillPath()
            return
        }
        let colors = [top, theme.color(mark.bottom).withAlphaComponent(CGFloat(mark.alpha)).cgColor] as CFArray
        guard let gradient = CGGradient(colorsSpace: CGColorSpaceCreateDeviceRGB(), colors: colors, locations: [0, 1]) else { return }
        context.saveGState()
        context.addPath(path)
        context.clip()
        context.drawLinearGradient(gradient, start: CGPoint(x: box.midX, y: box.minY), end: CGPoint(x: box.midX, y: box.maxY), options: [])
        context.restoreGState()
    }

    /// The numbers in the bars and the names of the days or the months, `seen` of the way visible.
    private func drawWords(_ days: HomeDays, _ layout: DaysLayout, _ marks: [Mark], seen: Float) {
        if seen <= 0 || marks.isEmpty { return }
        let p = theme.palette
        if days.form == .months {
            labels.draw(
                today: days.today, weeks: days.form.weeks, left: CGFloat(layout.left), top: CGFloat(layout.top),
                step: CGFloat(layout.step), right: bounds.width, alpha: CGFloat(seen))
            return
        }
        if days.form == .week {
            for box in marks.map(\.box) {
                draw(
                    DaysLayout.number(box.day.total), centeredAt: CGFloat(box.midX), top: CGFloat(box.top + DaysLayout.numberPad),
                    bold: box.day.date == days.today, color: box.day.total == 0 ? p.textSecond : p.onAccent, alpha: seen)
            }
        }
        for (i, day) in days.days.suffix(names.count).enumerated() {
            let today = day.date == days.today
            draw(
                names[i], centeredAt: CGFloat(layout.left + (Float(i) + 0.5) * layout.step), top: bounds.height - wordFont.lineHeight,
                bold: today, color: today ? p.text : p.textSecond, alpha: seen)
        }
    }

    private func draw(_ text: String, centeredAt x: CGFloat, top: CGFloat, bold: Bool, color: UInt32, alpha: Float) {
        let attributes: [NSAttributedString.Key: Any] = [
            .font: bold ? todayWordFont : wordFont, .foregroundColor: theme.color(color).withAlphaComponent(CGFloat(alpha)),
        ]
        let size = (text as NSString).size(withAttributes: attributes)
        (text as NSString).draw(at: CGPoint(x: x - size.width / 2, y: top), withAttributes: attributes)
    }

    private static let barCorner: Float = 10
}
