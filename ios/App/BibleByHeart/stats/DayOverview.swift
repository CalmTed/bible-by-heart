import Core
import UIKit

/// The one card at the top of a day: the day's score, time spent and verses in a row, then the
/// milestones reached on it and each passage that rose, with its new level.
@MainActor
enum DayOverview {
    /// The card of `summary`.
    static func card(theme: Theme, strings: Strings, summary: DaySummary) -> UIView {
        let p = theme.palette
        let pad = CGFloat(Metrics.spaceM)
        let card = UIStackView()
        card.axis = .vertical
        card.spacing = CGFloat(Metrics.spaceM)
        card.isLayoutMarginsRelativeArrangement = true
        card.directionalLayoutMargins = NSDirectionalEdgeInsets(top: pad, leading: pad, bottom: pad, trailing: pad)
        theme.rounded(card.layer, color: p.surface, radius: Metrics.corner)
        let numbers = UIStackView(
            arrangedSubviews: [
                (strings("stats_score"), "\(summary.score)"),
                (strings("stats_time_spent"), strings.duration(summary.timeMs)),
                (strings("stats_verses"), "\(summary.verses)"),
            ].map { number(theme, value: $0.1, caption: $0.0) })
        numbers.axis = .horizontal
        numbers.distribution = .fillEqually
        card.addArrangedSubview(numbers)
        for milestone in summary.milestones {
            card.addArrangedSubview(line(theme, MilestoneText.name(strings, milestone)))
        }
        for test in summary.risen {
            card.addArrangedSubview(line(theme, strings.format("calendar_new_level", test.newLevel ?? test.level, test.address)))
        }
        return card
    }

    /// A number large over its `caption`.
    private static func number(_ theme: Theme, value: String, caption: String) -> UIView {
        let number = Label(theme: theme, style: TextStyle(font: .sansBold, size: TextStyle.heading.size), text: value)
        number.textAlignment = .center
        number.numberOfLines = 1
        number.adjustsFontSizeToFitWidth = true
        let words = Label(theme: theme, style: .caption, text: caption, color: theme.palette.textSecond)
        words.textAlignment = .center
        let column = UIStackView(arrangedSubviews: [number, words])
        column.axis = .vertical
        column.isAccessibilityElement = true
        column.accessibilityLabel = "\(value), \(caption)"
        return column
    }

    private static func line(_ theme: Theme, _ text: String) -> UIView {
        let line = Label(theme: theme, style: .bodyStrong, text: text, color: theme.palette.accent)
        line.textAlignment = .center
        return line
    }
}
