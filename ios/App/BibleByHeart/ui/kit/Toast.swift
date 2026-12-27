import Core
import UIKit

/// A short note that something did not work, as Android's toast: a rounded plate at the bottom
/// of `view`, above the home indicator and anything there, that fades in, stays for
/// `Toast.longMs` and fades away on its own. It takes no touches; VoiceOver reads it out.
@MainActor
enum Toast {
    /// How long a note stays, as Android's long toast.
    static let longMs: Int64 = 3_500

    static func show(_ text: String, in view: UIView, theme: Theme, clock: FrameClock) {
        let plate = UIView()
        plate.isUserInteractionEnabled = false
        theme.rounded(plate.layer, color: theme.palette.surface, radius: Metrics.corner)
        let label = Label(theme: theme, style: .body, text: text)
        label.textAlignment = .center
        label.translatesAutoresizingMaskIntoConstraints = false
        plate.addSubview(label)
        plate.translatesAutoresizingMaskIntoConstraints = false
        view.addSubview(plate)
        let space = CGFloat(Metrics.spaceL)
        let edge = CGFloat(Metrics.screenEdge)
        NSLayoutConstraint.activate([
            label.topAnchor.constraint(equalTo: plate.topAnchor, constant: CGFloat(Metrics.spaceM)),
            label.bottomAnchor.constraint(equalTo: plate.bottomAnchor, constant: -CGFloat(Metrics.spaceM)),
            label.leadingAnchor.constraint(equalTo: plate.leadingAnchor, constant: space),
            label.trailingAnchor.constraint(equalTo: plate.trailingAnchor, constant: -space),
            plate.centerXAnchor.constraint(equalTo: view.centerXAnchor),
            plate.leadingAnchor.constraint(greaterThanOrEqualTo: view.leadingAnchor, constant: edge),
            plate.bottomAnchor.constraint(
                equalTo: view.safeAreaLayoutGuide.bottomAnchor,
                constant: -(CGFloat(BottomInset.gap) + CGFloat(Metrics.buttonHeight) + space)
            ),
        ])
        plate.alpha = 0
        // The clock holds a moving value only weakly: the wait and then the fading away hold it,
        // the end of the fade lets it go.
        let shown = AnimatedValue(clock: clock, initial: 0, threshold: 0.001) { [weak plate] at in
            plate?.alpha = CGFloat(min(max(at, 0), 1))
        }
        shown.animateTo(1, spring: Motion.quick)
        UIAccessibility.post(notification: .announcement, argument: text)
        Later.run(afterMs: longMs) {
            shown.animateTo(0, spring: Motion.quick) {
                plate.removeFromSuperview()
                _ = shown
            }
        }
    }
}
