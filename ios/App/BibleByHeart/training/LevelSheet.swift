import Core
import UIKit

/// The levels of the passage `test` asks, as five round steps: the test's own level filled, the
/// one ready to take ringed, the levels past `pickable` faded. Under them one plain sentence on
/// what opens the next level, and a note that another level changes the test. A pick closes the
/// sheet and runs `onPick` with the level, when it is not the test's own.
@MainActor
final class LevelSheet: Sheet {
    init(
        theme: Theme, clock: FrameClock, strings: Strings, test: AskedTest, pickable: PassageLevel,
        onPick: @escaping (PassageLevel) -> Void
    ) {
        super.init(theme: theme, clock: clock)
        let heading = Label(theme: theme, style: .overline, text: strings("training_level_heading"), color: theme.palette.accent)
        heading.accessibilityTraits = .header
        let steps = LevelSteps(theme: theme, clock: clock, strings: strings, plate: theme.palette.background) { [weak self] level in
            self?.close()
            if level != test.level { onPick(level) }
        }
        steps.show(chosen: test.level, reached: pickable, ready: Core.LevelSheet.ready(test))
        // The steps keep their own width, from the card's start.
        let stepsRow = UIStackView(arrangedSubviews: [steps])
        stepsRow.axis = .vertical
        stepsRow.alignment = .leading
        add(heading, gap: 0)
        add(stepsRow, gap: Metrics.spaceM)
        if let sentence = Self.sentence(strings, test) {
            add(Label(theme: theme, style: .body, text: sentence, color: theme.palette.textSecond), gap: Metrics.spaceL)
        }
        add(
            Label(theme: theme, style: .caption, text: strings("training_level_note"), color: theme.palette.textSecond), gap: Metrics.spaceS
        )
    }

    required init?(coder: NSCoder) { nil }

    /// Adds `view` to the card, `gap` points below the view before it.
    private func add(_ view: UIView, gap: Float) {
        if let last = card.arrangedSubviews.last { card.setCustomSpacing(CGFloat(gap), after: last) }
        card.addArrangedSubview(view)
    }

    /// What opens the next level for `test`, in plain words; nil at the last level.
    private static func sentence(_ strings: Strings, _ test: AskedTest) -> String? {
        if let ready = Core.LevelSheet.ready(test) { return strings.format("training_level_open", ready.number) }
        guard let left = test.standing.runsLeft(test.level) else { return nil }
        return strings.plural("training_level_runs_left", left, test.level.number + 1)
    }
}
