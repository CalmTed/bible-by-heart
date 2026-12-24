import Core
import UIKit

/// The quiet line that names the ESV's owner wherever `EsvCredit.due` says so; a tap opens its site.
@MainActor
func esvCreditLink(theme: Theme, clock: FrameClock, strings: Strings) -> TextLink {
    TextLink(theme: theme, clock: clock, title: strings("esv_credit"), quiet: true) { openWebLink(EsvCredit.url) }
}
