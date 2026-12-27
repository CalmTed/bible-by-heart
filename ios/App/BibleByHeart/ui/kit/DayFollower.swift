import Core
import UIKit

/// Put in a screen that shows today: runs `onNewDay` when the day is another than the one the
/// screen came into sight on. It looks when the app comes back into view, at midnight while the
/// screen is in sight, and when the phone's clock or time zone is changed. It draws nothing and
/// takes no room.
@MainActor
final class DayFollower: UIView {
    private let onNewDay: () -> Void
    private var shown: ShownDay?

    init(onNewDay: @escaping () -> Void) {
        self.onNewDay = onNewDay
        super.init(frame: .zero)
        isHidden = true
        for name in [UIApplication.willEnterForegroundNotification, UIApplication.significantTimeChangeNotification] {
            NotificationCenter.default.addObserver(self, selector: #selector(look), name: name, object: nil)
        }
    }

    @available(*, unavailable)
    required init?(coder: NSCoder) { nil }

    override func didMoveToWindow() {
        super.didMoveToWindow()
        look()
    }

    /// Tells a day other than the one shown, and looks again when this one ends.
    @objc private func look() {
        NSObject.cancelPreviousPerformRequests(withTarget: self, selector: #selector(look), object: nil)
        guard window != nil else { return }
        let now = Storage.systemClock()
        let today = ShownDay(at: now, in: .current)
        let before = shown
        shown = today
        perform(#selector(look), with: nil, afterDelay: Double(today.endsIn(now)) / 1000)
        if let before, before != today { onNewDay() }
    }
}
