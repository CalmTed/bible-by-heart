import Core
import UIKit

/// The days of one month, seven to a row from Monday (`Core.MonthDays`), each a pill with its
/// number. A trained day is filled with the accent gradient, as strong as its
/// `TrainedTime.shade`, its number in the text color; a day not trained stays empty, its number
/// quiet. A tap on a trained day runs `open`.
@MainActor
final class MonthDays: UIView {
    private let theme: Theme
    private let strings: Strings
    private let open: (LocalDate) -> Void
    private var month: YearMonth?
    private var time: TrainedTime?
    private let numberFont: UIFont
    private var height: NSLayoutConstraint?

    init(theme: Theme, strings: Strings, open: @escaping (LocalDate) -> Void) {
        self.theme = theme
        self.strings = strings
        self.open = open
        numberFont = theme.font(.body)
        super.init(frame: .zero)
        isOpaque = false
        backgroundColor = .clear
        contentMode = .redraw
        isAccessibilityElement = true
        let height = heightAnchor.constraint(equalToConstant: Self.height(rows: Core.MonthDays.mostRows))
        height.isActive = true
        self.height = height
        addGestureRecognizer(UITapGestureRecognizer(target: self, action: #selector(tapped(_:))))
    }

    required init?(coder: NSCoder) { nil }

    /// Shows the days of `month`, named `name` for VoiceOver, shaded by `time`.
    func show(_ month: YearMonth, name: String, time: TrainedTime) {
        self.month = month
        self.time = time
        let trained = Core.MonthDays.trainedDays(month, time)
        accessibilityLabel =
            trained.isEmpty
            ? strings.format("calendar_nothing_trained", name)
            : strings.format("calendar_trained_on", name, trained.map { "\($0.day)" }.joined(separator: ", "))
        height?.constant = Self.height(rows: Core.MonthDays.rows(month))
        setNeedsDisplay()
    }

    private static func height(rows: Int) -> CGFloat {
        CGFloat(rows) * CGFloat(Core.MonthDays.dayHeight) + CGFloat(rows - 1) * CGFloat(Metrics.spaceXS)
    }

    /// The box of `month`'s day `number`.
    private func box(_ month: YearMonth, _ number: Int) -> CGRect {
        let column = bounds.width / CGFloat(Core.MonthDays.week)
        let gap = CGFloat(Metrics.spaceXS)
        let dayHeight = CGFloat(Core.MonthDays.dayHeight)
        let cell = Core.MonthDays.cell(month, number)
        return CGRect(
            x: column * CGFloat(cell.column) + gap / 2, y: CGFloat(cell.row) * (dayHeight + gap), width: column - gap, height: dayHeight
        )
    }

    @objc private func tapped(_ gesture: UITapGestureRecognizer) {
        guard let month, let time else { return }
        let point = gesture.location(in: self)
        guard let day = month.days.first(where: { box(month, $0.day).contains(point) }), time.trained(day) else { return }
        open(day)
    }

    override func draw(_ rect: CGRect) {
        guard let month, let time, let context = UIGraphicsGetCurrentContext() else { return }
        let p = theme.palette
        let colors = [theme.color(p.gradientTop).cgColor, theme.color(p.gradientBottom).cgColor] as CFArray
        let gradient = CGGradient(colorsSpace: CGColorSpaceCreateDeviceRGB(), colors: colors, locations: [0, 1])
        for day in month.days {
            let box = box(month, day.day)
            let trained = time.trained(day)
            if trained, let gradient {
                context.saveGState()
                context.setAlpha(CGFloat(time.shade(day)))
                context.addPath(UIBezierPath(roundedRect: box, cornerRadius: CGFloat(Metrics.cornerPill)).cgPath)
                context.clip()
                context.drawLinearGradient(
                    gradient, start: CGPoint(x: box.midX, y: box.minY), end: CGPoint(x: box.midX, y: box.maxY), options: [])
                context.restoreGState()
            }
            let number = "\(day.day)" as NSString
            let attributes: [NSAttributedString.Key: Any] = [
                .font: numberFont, .foregroundColor: theme.color(trained ? p.onAccent(time.shade(day)) : p.textSecond),
            ]
            let size = number.size(withAttributes: attributes)
            number.draw(at: CGPoint(x: box.midX - size.width / 2, y: box.midY - size.height / 2), withAttributes: attributes)
        }
    }
}
