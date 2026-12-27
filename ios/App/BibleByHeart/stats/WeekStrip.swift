import Core
import UIKit

/// The seven days of the Monday-to-Sunday week that holds the day shown, each with its weekday's
/// narrow name above its number. A trained day is filled in the accent, the day shown is ringed
/// (the ring slides to another day of the week), and a tap on a trained day calls `onTap` with it. A day not trained does nothing on a tap, as a
/// swipe passes it by: there is nothing to show for it.
@MainActor
final class WeekStrip: UIStackView {
    private let theme: Theme
    private let strings: Strings
    private let clock: FrameClock
    private let onTap: (LocalDate) -> Void

    /// The Monday of the week laid out, and its trained days; nil before the first.
    private var week: (monday: LocalDate, trained: Set<LocalDate>)?

    /// Where the ring is, in days from Monday.
    private lazy var ringAt = AnimatedValue(clock: clock, initial: 0, threshold: 0.005) { [weak self] _ in self?.placeRing() }

    private let ringLayer = CAShapeLayer()

    init(theme: Theme, clock: FrameClock, strings: Strings, onTap: @escaping (LocalDate) -> Void) {
        self.theme = theme
        self.strings = strings
        self.clock = clock
        self.onTap = onTap
        super.init(frame: .zero)
        axis = .horizontal
        distribution = .fillEqually
        ringLayer.fillColor = UIColor.clear.cgColor
        ringLayer.strokeColor = theme.color(theme.palette.text).cgColor
        ringLayer.lineWidth = CGFloat(Self.ring)
        ringLayer.zPosition = 1
        layer.addSublayer(ringLayer)
    }

    required init(coder: NSCoder) { fatalError("built in code only") }

    /// Lays out the week holding `shown`, trained days in `trained`; in the week already there only the ring moves.
    func show(_ shown: LocalDate, trained: Set<LocalDate>) {
        let monday = WeekTotals.monday(shown)
        if week?.monday != monday || week?.trained != trained {
            if week?.monday != monday { ringAt.snapTo(Float(shown.dayOfWeek - 1)) }
            week = (monday, trained)
            lay(shown, trained)
        }
        ringTo(shown)
    }

    /// Slides the ring to `day` when it is in the week laid out.
    func ringTo(_ day: LocalDate) {
        guard let week, week.monday == WeekTotals.monday(day) else { return }
        let at = day.dayOfWeek - 1
        for (index, cell) in arrangedSubviews.enumerated() {
            if index == at { cell.accessibilityTraits.insert(.selected) } else { cell.accessibilityTraits.remove(.selected) }
        }
        if ringAt.target != Float(at) { ringAt.animateTo(Float(at), spring: Motion.move) }
        setNeedsLayout()
    }

    override func layoutSubviews() {
        super.layoutSubviews()
        placeRing()
    }

    private func placeRing() {
        guard let first = arrangedSubviews.first, first.bounds.height > 0 else { return }
        CATransaction.begin()
        CATransaction.setDisableActions(true)
        let side = CGFloat(Self.circle)
        let x = bounds.width / 7 * (CGFloat(ringAt.value) + 0.5)
        // The circles stand at the bottom of their cells.
        let circle = CGRect(x: x - side / 2, y: first.frame.maxY - side, width: side, height: side)
        ringLayer.path = UIBezierPath(ovalIn: circle.insetBy(dx: CGFloat(Self.ring) / 2, dy: CGFloat(Self.ring) / 2)).cgPath
        CATransaction.commit()
    }

    private func lay(_ shown: LocalDate, _ trained: Set<LocalDate>) {
        arrangedSubviews.forEach { $0.removeFromSuperview() }
        let format = DateFormatter()
        format.locale = strings.locale
        format.timeZone = .current
        let long = DateFormatter()
        long.locale = strings.locale
        long.timeZone = .current
        long.dateStyle = .long
        for day in Core.DayScreen.week(shown) {
            let date = Date(timeIntervalSince1970: TimeInterval(day.start(in: .current)) / 1000)
            // Sunday is the first of the formatter's names.
            let name = format.veryShortStandaloneWeekdaySymbols[day.dayOfWeek % 7]
            addArrangedSubview(
                cell(day, name: name, description: long.string(from: date), trained: trained.contains(day)))
        }
    }

    private func cell(_ day: LocalDate, name: String, description: String, trained: Bool) -> UIView {
        let p = theme.palette
        let number = Label(theme: theme, style: .bodyStrong, text: "\(day.day)", color: trained ? p.background : p.textSecond)
        number.textAlignment = .center
        let side = CGFloat(Self.circle)
        number.layer.cornerRadius = side / 2
        number.layer.backgroundColor = trained ? theme.color(p.accent).cgColor : UIColor.clear.cgColor
        let label = Label(theme: theme, style: .caption, text: name, color: p.textSecond)
        label.textAlignment = .center
        let column = PressControl(clock: clock, description: description) { [weak self] in if trained { self?.onTap(day) } }
        let stack = UIStackView(arrangedSubviews: [label, number])
        stack.axis = .vertical
        stack.alignment = .center
        stack.spacing = CGFloat(Metrics.spaceXS)
        stack.isUserInteractionEnabled = false
        stack.translatesAutoresizingMaskIntoConstraints = false
        column.addSubview(stack)
        NSLayoutConstraint.activate([
            number.widthAnchor.constraint(equalToConstant: side),
            number.heightAnchor.constraint(equalToConstant: side),
            stack.topAnchor.constraint(equalTo: column.topAnchor),
            stack.bottomAnchor.constraint(equalTo: column.bottomAnchor),
            stack.centerXAnchor.constraint(equalTo: column.centerXAnchor),
        ])
        column.isEnabled = trained
        return column
    }

    /// The diameter of a day's circle, in points.
    private static let circle: Float = 36

    /// The width of the ring around the day shown, in points.
    private static let ring: Float = 2
}
