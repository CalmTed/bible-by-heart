/// A screen as the navigator sees it: known by its identity, and able to take steps back inside
/// itself, such as a picker going from its verses back to its chapters.
public protocol StackScreen: AnyObject {
    /// Whether back takes a step inside the screen rather than leaving it. While it does, the
    /// back gesture leaves the screen where it is and back calls `stepBack`.
    var canStepBack: Bool { get }

    /// Takes one step back inside the screen; called only while `canStepBack`.
    func stepBack()
}

/// What draws the navigator's stack; it only follows, the stack itself lives in the `Navigator`.
public protocol NavigatorDisplay: AnyObject {
    associatedtype Screen: StackScreen

    /// Shows `screen` at once, with nothing else on the display; it is opened when `opens`.
    func show(_ screen: Screen, opens: Bool)

    /// Brings `screen` in over the screen on top.
    func push(_ screen: Screen)

    /// Takes the top screen away, back to `to`, the screen that was below it.
    func pop(to: Screen)

    /// The back gesture holds the top screen `share` of the display's width away from its
    /// place, uncovering `to`, the screen below it. A `pop` to `to` or `cancelDrag` lets go.
    func drag(to: Screen, share: Float)

    /// The back gesture lets go without going back.
    func cancelDrag()
}

/// The stack of screens, from the root at the bottom to the screen the user sees on top. The
/// root screen is never popped: going back from it does nothing, as the system leaves no app
/// behind on the iPhone. A new navigator starts with `screens`: the root alone, or a whole
/// stack restored.
///
/// `display` puts the screens on the display: it shows the top one at once, then hears every
/// `push` and every successful `back`. `onCanGoBackChanged` hears when `canGoBack` changes, so
/// the back gesture can be switched off and on.
///
/// Used on the main thread only.
public final class Navigator<Display: NavigatorDisplay> {
    public typealias Screen = Display.Screen

    private let display: Display
    private var stack: [Screen]

    public var onCanGoBackChanged: ((Bool) -> Void)?

    /// `screens` hold a root and each screen once (`isStack`). The top of a stack built again
    /// where it stood does not open anew: `opens` is false for it.
    public init(screens: [Screen], display: Display, opens: Bool = true) {
        precondition(Self.isStack(screens), "a stack has its root and each screen once")
        stack = screens
        self.display = display
        display.show(top, opens: opens)
    }

    public convenience init(root: Screen, display: Display) {
        self.init(screens: [root], display: display)
    }

    /// Whether `screens` can be a stack: a root, and each screen once.
    public static func isStack(_ screens: [Screen]) -> Bool {
        !screens.isEmpty
            && screens.indices.allSatisfy { i in
                !screens[..<i].contains { $0 === screens[i] }
            }
    }

    /// The whole stack, bottom first, as it is saved.
    public var screens: [Screen] { stack }

    public var top: Screen { stack[stack.count - 1] }

    /// Whether `back` has a screen to go back to.
    public var canGoBack: Bool { stack.count > 1 }

    /// Whether `screen` is on the stack; a screen is pushed only when it is not.
    public func holds(_ screen: Screen) -> Bool {
        stack.contains { $0 === screen }
    }

    public func push(_ screen: Screen) {
        precondition(!holds(screen), "a screen is on the stack once")
        stack.append(screen)
        display.push(screen)
        if stack.count == 2 { onCanGoBackChanged?(true) }
    }

    /// Whether `screens` can `replace` the stack: a stack whose top is not on it yet.
    public func canReplace(with screens: [Screen]) -> Bool {
        guard Self.isStack(screens), let newTop = screens.last else { return false }
        return !holds(newTop)
    }

    /// Makes `screens` the whole stack, bottom first: its top comes in over the screen on top
    /// the way a pushed screen does, and back then leads through the rest of `screens`. For a
    /// step that is not meant to be undone, such as a finished session handing over to its
    /// summary. Only with `canReplace`.
    public func replace(_ screens: [Screen]) {
        precondition(canReplace(with: screens), "a stack whose new top is not on the stack yet")
        let could = canGoBack
        stack = screens
        display.push(top)
        if canGoBack != could { onCanGoBackChanged?(canGoBack) }
    }

    /// The back gesture is under way, the finger `share` of the display's width from where it
    /// started: the top screen follows it. The gesture ends in `back` or `cancelBack`.
    public func dragBack(_ share: Float) {
        if canGoBack && !top.canStepBack { display.drag(to: stack[stack.count - 2], share: share) }
    }

    /// The back gesture ends without going back.
    public func cancelBack() {
        display.cancelDrag()
    }

    /// Takes the top screen one step back when it `canStepBack`, else pops it and shows the
    /// one below; false at the root, where nothing changes.
    @discardableResult
    public func back() -> Bool {
        if !canGoBack { return false }
        if top.canStepBack {
            top.stepBack()
            return true
        }
        return pop()
    }

    /// Pops the top screen, whatever steps it could still take back, and shows the one below,
    /// such as a picker closing once its choice is made; false at the root, where nothing changes.
    @discardableResult
    public func pop() -> Bool {
        if !canGoBack { return false }
        stack.removeLast()
        display.pop(to: top)
        if stack.count == 1 { onCanGoBackChanged?(false) }
        return true
    }
}
