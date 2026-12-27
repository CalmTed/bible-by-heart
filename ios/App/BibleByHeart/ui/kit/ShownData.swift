import Core
import UIKit

/// The one way a screen's view reads its stored data again: each time it comes on the display, and
/// while it is there, each time `DataNews` tells that the data changed from outside the screen, as
/// when a sync wrote what another phone changed. The view calls `moved` from `didMoveToWindow`.
@MainActor
final class ShownData {
    private var following: News.Following?

    func moved(_ view: UIView, read: @escaping @MainActor @Sendable () -> Void) {
        guard view.window != nil else {
            following = nil
            return
        }
        following = DataNews.shared.follow { MainActor.assumeIsolated { read() } }
        read()
    }
}
