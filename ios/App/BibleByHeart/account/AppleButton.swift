import AuthenticationServices
import Core
import UIKit

/// The sign-in form's "Sign in with Apple": Apple's own button, as Apple asks, black on the light
/// theme and white on the dark one, with the app's corners and height. Apple writes its words in
/// the phone's language.
@MainActor
func appleButton(theme: Theme, onTap: @escaping () -> Void) -> UIControl {
    let button = ASAuthorizationAppleIDButton(type: .signIn, style: theme.isDark ? .white : .black)
    button.cornerRadius = CGFloat(Metrics.corner)
    button.heightAnchor.constraint(equalToConstant: CGFloat(Metrics.buttonHeight)).isActive = true
    button.accessibilityIdentifier = "apple_sign_in"
    button.addAction(UIAction { _ in onTap() }, for: .touchUpInside)
    return button
}
