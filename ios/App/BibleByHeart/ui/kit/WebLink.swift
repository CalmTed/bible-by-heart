import UIKit

/// Opens `url` in the phone's browser; an address that does not parse opens nothing.
@MainActor
func openWebLink(_ url: String) {
    guard let link = URL(string: url) else { return }
    UIApplication.shared.open(link)
}

/// The pages of the app's privacy policy and terms of use, as the store and the settings link them.
@MainActor
enum LegalLinks {
    /// The privacy policy's page in the interface language.
    static func privacy(_ strings: Strings) -> String { strings("settings_privacy_url") }

    static let terms = "https://biblebyheart.app/static/bible-by-heart-terms-of-service.html"
}
