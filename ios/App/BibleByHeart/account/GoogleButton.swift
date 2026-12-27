import Core
import UIKit

/// The sign-in form's "Sign in with Google": the outlined button with Google's mark at its start.
@MainActor
func googleButton(theme: Theme, clock: FrameClock, strings: Strings, onTap: @escaping () -> Void) -> Button {
    let button = Button(theme: theme, clock: clock, kind: .secondary, title: strings("google_sign_in"), onPress: onTap)
    button.accessibilityIdentifier = "google_sign_in"
    button.setMark(ArtworkView(GoogleMark.artwork, theme: theme, height: googleMarkSide), side: googleMarkSide)
    return button
}

/// The side of Google's mark, in points.
private let googleMarkSide: Float = 20
