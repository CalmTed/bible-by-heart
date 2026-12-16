import Core
import UIKit

/// The seven days of the Monday-to-Sunday week that holds the day shown, each with its weekday's
/// narrow name above its number. A trained day is filled in the accent, the day shown is ringed,
/// and a tap on a trained day calls `onTap` with it. A day not trained does nothing on a tap, as a
/// swipe passes it by: there is nothing to show for it.
@MainActor
final class WeekStrip: UIStackView {
    private let theme: Theme
    private let strings: Strings
    private let clock: FrameClock
    private let onTap: (LocalDate) -> Void

    init(theme: Theme, clock: FrameClock, strings: Strings, onTap: @escaping (LocalDate) -> Void) {
        self.theme = theme
        self.strings = strings
        self.clock = clock
        self.onTap = onTap
        super.init(frame: .zero)
        axis = .horizontal
        distribution = .fillEqually
    }

    required init(coder: NSCoder) { fatalError("built in code only") }

    /// Lays out the week holding `shown`, trained days in `trained`.
    func show(_ shown: LocalDate, trained: Set<LocalDate>) {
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
                cell(day, name: name, description: long.string(from: date), trained: trained.contains(day), shown: day == shown))
        }
    }

    private func cell(_ day: LocalDate, name: String, description: String, trained: Bool, shown: Bool) -> UIView {
        let p = theme.palette
        let number = Label(theme: theme, style: .bodyStrong, text: "\(day.day)", color: trained ? p.background : p.textSecond)
        number.textAlignment = .center
        let side = CGFloat(Self.circle)
        number.layer.cornerRadius = side / 2
        number.layer.backgroundColor = trained ? theme.color(p.accent).cgColor : UIColor.clear.cgColor
        number.layer.borderWidth = shown ? CGFloat(Self.ring) : 0
        number.layer.borderColor = theme.color(p.text).cgColor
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
