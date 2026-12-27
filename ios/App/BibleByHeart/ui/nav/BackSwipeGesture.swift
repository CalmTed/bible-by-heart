import Core
import UIKit

/// The back swipe from the display's left edge: the top screen follows the finger and letting
/// go goes back or brings it back (`BackSwipe`). It is on only while the navigator can go back.
@MainActor
final class BackSwipeGesture: NSObject {
    private let navigator: Navigator<NavigatorView>
    private let recognizer = UIScreenEdgePanGestureRecognizer()
    private unowned let view: UIView

    init(navigator: Navigator<NavigatorView>, view: UIView) {
        self.navigator = navigator
        self.view = view
        super.init()
        recognizer.edges = .left
        recognizer.addTarget(self, action: #selector(swipe(_:)))
        recognizer.isEnabled = navigator.canGoBack
        view.addGestureRecognizer(recognizer)
        navigator.onCanGoBackChanged = { [weak self] can in self?.recognizer.isEnabled = can }
    }

    @objc private func swipe(_ recognizer: UIScreenEdgePanGestureRecognizer) {
        let width = Float(view.bounds.width)
        let share = BackSwipe.share(translation: Float(recognizer.translation(in: view).x), width: width)
        switch recognizer.state {
        case .changed:
            navigator.dragBack(share)
        case .ended:
            let velocity = width > 0 ? Float(recognizer.velocity(in: view).x) / width : 0
            if BackSwipe.goesBack(share: share, velocity: velocity) {
                navigator.back()
            } else {
                navigator.cancelBack()
            }
        case .cancelled, .failed:
            navigator.cancelBack()
        default:
            break
        }
    }
}
