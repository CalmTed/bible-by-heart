import Core
import UIKit

/// One screen on the navigator's stack. Its view is built the first time it is shown and kept
/// while the screen stays on the stack, so scroll positions and typed text are still there when
/// the person comes back to it.
///
/// The view paints its own opaque background: during a transition it slides over the screen
/// below, which must not show through.
///
/// A screen can always be built again from its `kind` and what `save` wrote, because the system
/// may end the app while it is away. The state of its views travels with it: every scroll view,
/// text field and text view that has a `restorationIdentifier` keeps its position or text
/// (`ViewState`). Ids need to be unique within one screen only.
@MainActor
class Screen: StackScreen {
    private var built: UIView?
    private var savedViews: JsonObject?
    private var goBack: (() -> Void)?
    private let backButtons = NSHashTable<BackButton>.weakObjects()

    /// Names what this screen is, for the factory that builds it again.
    let kind: String

    init(kind: String) {
        self.kind = kind
    }

    func view() -> UIView {
        if let built { return built }
        let view = createView()
        built = view
        return view
    }

    /// Gives the view the state it was restored with, once the view has its size and its
    /// content is laid out, so a scroll position finds its place; then nothing more.
    func restorePendingViews() {
        guard let built, let savedViews else { return }
        self.savedViews = nil
        ViewState.restore(savedViews, in: built)
    }

    func createView() -> UIView { fatalError("a screen builds its view") }

    /// Writes what the screen needs, besides its `kind`, to be built again as the person left
    /// it. Nothing, the default, for a screen that is the same every time it is built.
    func save(into state: inout JsonObject) {}

    /// The screen as it is saved: its kind, what `save` wrote and its views' state, taken from
    /// the view when it is built, else still the state it was restored with.
    func saved() -> SavedScreen {
        var state = JsonObject()
        save(into: &state)
        let views = savedViews ?? built.map(ViewState.save) ?? JsonObject()
        return SavedScreen(kind: kind, state: state, views: views)
    }

    /// Keeps the view state that `saved` wrote for `restorePendingViews`.
    func restoreViews(_ views: JsonObject) {
        savedViews = views
    }

    /// An arrow back for the screen's title row: it shows while the screen has one below it.
    func makeBackButton(theme: Theme, clock: FrameClock, strings: Strings) -> BackButton {
        let button = BackButton(theme: theme, clock: clock, strings: strings) { [weak self] in self?.goBack?() }
        button.isHidden = goBack == nil
        backButtons.add(button)
        return button
    }

    /// Gives the screen the way back to the screen below it, or nil while it is the root.
    func setBack(_ back: (() -> Void)?) {
        goBack = back
        for button in backButtons.allObjects { button.isHidden = back == nil }
    }

    /// Whether back takes a step inside the screen rather than leaving it, such as a picker going
    /// from its verses back to its chapters. While it does, the back swipe leaves the screen
    /// where it is and back calls `stepBackInside`.
    var stepsBackInside: Bool { false }

    /// Takes one step back inside the screen; called only while `stepsBackInside`.
    func stepBackInside() {}

    // The navigator is not bound to the main actor, though it runs only there.
    nonisolated var canStepBack: Bool { MainActor.assumeIsolated { stepsBackInside } }

    nonisolated func stepBack() { MainActor.assumeIsolated { stepBackInside() } }

    /// The screen comes on the display: pushed, uncovered by going back, or the first one as the
    /// app starts. Its view is on the display already. It plays its opening motion here, with what
    /// it shows or once that is loaded. Not called for a screen built again where it stood, nor when
    /// the app itself comes back into view, so without it the view stands as it is at rest.
    func opened() {}

    /// The parts of the view that arrive one after another when the screen comes in, in the
    /// order they arrive: descendants of the view, such as the cards of a column. They trail
    /// behind the screen's edge and catch up as it settles, and leave in the reverse order.
    /// Empty, the default, moves the view as one piece. Asked on every frame of a transition,
    /// so it returns a list it already holds.
    func parts() -> [UIView] { [] }
}
