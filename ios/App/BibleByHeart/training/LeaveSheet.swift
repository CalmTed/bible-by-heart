import Core
import UIKit

/// Asks before leaving a session: "Keep training" on top, the likely choice, only closes the
/// sheet; "Leave" under it closes it and runs `onLeave`.
@MainActor
final class LeaveSheet: Sheet {
    private let onLeave: () -> Void

    init(theme: Theme, clock: FrameClock, strings: Strings, onLeave: @escaping () -> Void) {
        self.onLeave = onLeave
        super.init(theme: theme, clock: clock)
        let heading = Label(theme: theme, style: .heading, text: strings("training_leave_question"))
        heading.accessibilityTraits = .header
        let keep = Button(theme: theme, clock: clock, title: strings("training_keep")) { [weak self] in self?.close() }
        let leave = Button(theme: theme, clock: clock, kind: .secondary, title: strings("training_leave")) { [weak self] in self?.leave() }
        card.addArrangedSubview(heading)
        card.setCustomSpacing(CGFloat(Metrics.spaceXL), after: heading)
        card.addArrangedSubview(keep)
        card.setCustomSpacing(CGFloat(Metrics.spaceS), after: keep)
        card.addArrangedSubview(leave)
    }

    required init?(coder: NSCoder) { nil }

    private func leave() {
        guard !isClosing else { return }
        close()
        onLeave()
    }
}
