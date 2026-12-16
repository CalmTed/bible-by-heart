import UIKit

/// Follows the keyboard over `view`: `onChange` gets how far the open keyboard reaches up into
/// the view, in points, each time it opens, moves or closes; 0 while it is closed. A screen ends
/// its content above it, and a bottom button not for the typing hides while it is open (see
/// `BottomInset`).
@MainActor
final class KeyboardRoom: NSObject {
    private weak var view: UIView?
    private let onChange: (CGFloat) -> Void

    init(_ view: UIView, onChange: @escaping (CGFloat) -> Void) {
        self.view = view
        self.onChange = onChange
        super.init()
        let center = NotificationCenter.default
        center.addObserver(self, selector: #selector(changed(_:)), name: UIResponder.keyboardWillChangeFrameNotification, object: nil)
        center.addObserver(self, selector: #selector(hidden), name: UIResponder.keyboardWillHideNotification, object: nil)
    }

    @objc private func changed(_ note: Notification) {
        // A view out of the window, under another screen, has no keyboard over it.
        guard let view, view.window != nil, let frame = (note.userInfo?[UIResponder.keyboardFrameEndUserInfoKey] as? NSValue)?.cgRectValue
        else { return }
        // The keyboard's frame is in the screen's space, which is the window's on a phone.
        let keyboard = view.convert(frame, from: nil)
        onChange(max(view.bounds.maxY - keyboard.minY, 0))
    }

    @objc private func hidden() {
        onChange(0)
    }
}
