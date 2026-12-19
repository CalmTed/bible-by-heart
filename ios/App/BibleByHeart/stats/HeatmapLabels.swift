import Core
import UIKit

/// The words around a heatmap with a column a week: the short names of Monday, Wednesday and
/// Friday at its left, a month's short name above the first week that starts in it.
@MainActor
struct HeatmapLabels {
    private let font: UIFont
    private let color: UIColor
    private let weekdays: [String]
    private let months: [String]

    init(theme: Theme, strings: Strings) {
        font = theme.font(TextStyle(font: .sans, size: Self.size))
        color = theme.color(theme.palette.textSecond)
        let format = DateFormatter()
        format.locale = strings.locale
        weekdays = [0, 2, 4].map { format.shortStandaloneWeekdaySymbols[($0 + 1) % 7].capitalized(with: strings.locale) }
        months = format.shortStandaloneMonthSymbols
    }

    /// Draws them around the `weeks` up to the week of `today`, whose first day stands at `left`
    /// and `top` with `step` from one to the next; no word passes `right`.
    func draw(today: LocalDate, weeks: Int, left: CGFloat, top: CGFloat, step: CGFloat, right: CGFloat, alpha: CGFloat = 1) {
        let attributes: [NSAttributedString.Key: Any] = [.font: font, .foregroundColor: color.withAlphaComponent(alpha)]
        let gap = step * CGFloat(1 - Core.Heatmap.cellShare) / 2
        for (i, name) in weekdays.enumerated() {
            let width = (name as NSString).size(withAttributes: attributes).width
            let y = top + CGFloat(i * 2) * step + (step - font.lineHeight) / 2
            (name as NSString).draw(at: CGPoint(x: left + gap - CGFloat(Self.gap) - width, y: y), withAttributes: attributes)
        }
        for (week, monday) in Core.Heatmap.mondays(today, weeks: weeks).enumerated() {
            guard Core.Heatmap.startsMonth(monday), months.indices.contains(monday.month - 1) else { continue }
            let name = months[monday.month - 1] as NSString
            // The last week's month name ends at the edge rather than past it.
            let x = min(left + CGFloat(week) * step + gap, right - name.size(withAttributes: attributes).width)
            name.draw(at: CGPoint(x: x, y: top + gap - CGFloat(Self.monthGap) - font.lineHeight), withAttributes: attributes)
        }
    }

    private static let size: Float = 10
    private static let gap: Float = 6
    private static let monthGap: Float = 5
}
