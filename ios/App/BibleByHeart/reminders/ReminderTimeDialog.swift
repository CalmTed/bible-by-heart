import Core
import UIKit

/// The time a reminder comes at, set by hand: the hour in 24-hour time, 00 to 23, and the minute
/// in steps of five, each one a tap on a chip. Done runs `onChoose` with the time and closes the dialog.
@MainActor
final class ReminderTimeDialog: Dialog {
    private let onChoose: (LocalTime) -> Void
    private var hour: Int
    private var minute: Int
    private var hourChips: [Chip] = []
    private var minuteChips: [Chip] = []

    init(theme: Theme, clock: FrameClock, strings: Strings, at: LocalTime, onChoose: @escaping (LocalTime) -> Void) {
        self.onChoose = onChoose
        hour = at.hour
        minute = at.minute
        super.init(theme: theme, clock: clock, title: strings("settings_reminder_time"))
        hourChips = (0..<24).map { h in
            chip(theme, clock, h) { [weak self] in
                self?.hour = h
                self?.paint()
            }
        }
        minuteChips = stride(from: 0, to: 60, by: Self.minuteStep).map { m in
            chip(theme, clock, m) { [weak self] in
                self?.minute = m
                self?.paint()
            }
        }
        paint()
        card.addArrangedSubview(Self.edged(section(theme, strings("settings_time_hour"))))
        card.addArrangedSubview(Self.edged(flow(hourChips), top: Metrics.spaceS))
        card.addArrangedSubview(Self.edged(section(theme, strings("settings_time_minute")), top: Metrics.spaceM))
        card.addArrangedSubview(Self.edged(flow(minuteChips), top: Metrics.spaceS))
        let done = Button(theme: theme, clock: clock, kind: .primary, title: strings("settings_time_done")) { [weak self] in self?.done() }
        card.addArrangedSubview(Self.edged(done, top: Metrics.spaceL, bottom: Metrics.spaceM))
    }

    required init?(coder: NSCoder) { nil }

    private func done() {
        guard !isClosing else { return }
        close()
        onChoose((try? LocalTime(hour: hour, minute: minute)) ?? ReminderTimes.fallback)
    }

    /// Shows the chosen hour and minute as the selected chips.
    private func paint() {
        for (h, chip) in hourChips.enumerated() { chip.isSelected = h == hour }
        for (i, chip) in minuteChips.enumerated() { chip.isSelected = i * Self.minuteStep == minute }
    }

    private func chip(_ theme: Theme, _ clock: FrameClock, _ number: Int, onPick: @escaping () -> Void) -> Chip {
        let text = number < 10 ? "0\(number)" : "\(number)"
        return Chip(theme: theme, clock: clock, title: text, restColor: theme.palette.background) { [weak self] in
            guard self?.isClosing == false else { return }
            onPick()
        }
    }

    private func section(_ theme: Theme, _ title: String) -> UIView {
        let label = Label(theme: theme, style: .overline, text: title, color: theme.palette.textSecond)
        label.accessibilityTraits = .header
        return label
    }

    private func flow(_ chips: [Chip]) -> ChipFlow {
        let flow = ChipFlow(gap: Metrics.spaceS)
        for chip in chips { flow.addSubview(chip) }
        return flow
    }

    /// The minutes offered; the reminder's own slot size.
    private static let minuteStep = 5
}
