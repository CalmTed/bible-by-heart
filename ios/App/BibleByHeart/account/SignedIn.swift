import Core
import UIKit

/// Says on screen that the person is signed in, over `view`'s window, then calls `done`.
@MainActor
func signedIn(_ view: UIView?, theme: Theme, clock: FrameClock, strings: Strings, done: () -> Void) {
    // The note goes on the window, which stays when the sign-in screens leave it.
    if let window = view?.window { Toast.show(strings("sign_in_done"), in: window, theme: theme, clock: clock) }
    done()
}
