import Core
import XCTest

/// A screen in the navigator and stage tests: a name, and steps back inside it when given.
final class TestScreen: StackScreen, CustomStringConvertible {
    let description: String
    var steps: Int

    init(_ name: String = "plain", steps: Int = 0) {
        description = name
        self.steps = steps
    }

    var canStepBack: Bool { steps > 0 }

    func stepBack() { steps -= 1 }
}

// The navigator's preconditions stop the process in Swift, so where the Kotlin tests expect a
// throw, these ask the checks behind them: isStack, holds and canReplace.
final class NavigatorTest: XCTestCase {
    private final class Display: NavigatorDisplay {
        var shown: [TestScreen] = []
        var moves: [String] = []

        func show(_ screen: TestScreen, opens: Bool) {
            shown.append(screen)
            moves.append(opens ? "show" : "show again")
        }

        func push(_ screen: TestScreen) {
            shown.append(screen)
            moves.append("push")
        }

        func pop(to: TestScreen) {
            shown.append(to)
            moves.append("pop")
        }

        func drag(to: TestScreen, share: Float) {
            shown.append(to)
            moves.append("drag \(share)")
        }

        func cancelDrag() {
            moves.append("cancel")
        }
    }

    private let root = TestScreen("root")
    private let display = Display()
    private var canGoBackChanges: [Bool] = []
    private lazy var navigator: Navigator<Display> = {
        let navigator = Navigator(root: root, display: display)
        navigator.onCanGoBackChanged = { [unowned self] in canGoBackChanges.append($0) }
        return navigator
    }()

    private func assertShown(_ expected: [TestScreen], file: StaticString = #filePath, line: UInt = #line) {
        XCTAssertEqual(
            expected.map { ObjectIdentifier($0) }, display.shown.map { ObjectIdentifier($0) }, "\(display.shown)", file: file, line: line)
    }

    private func assertStack(_ expected: [TestScreen], _ navigator: Navigator<Display>, file: StaticString = #filePath, line: UInt = #line)
    {
        XCTAssertEqual(
            expected.map { ObjectIdentifier($0) }, navigator.screens.map { ObjectIdentifier($0) }, "\(navigator.screens)", file: file,
            line: line)
    }

    func testBackStepsInsideTheTopScreenBeforeLeavingIt() {
        let picker = TestScreen("picker", steps: 2)
        navigator.push(picker)
        XCTAssertTrue(navigator.back())
        XCTAssertTrue(navigator.back())
        XCTAssertEqual(0, picker.steps)
        XCTAssertTrue(picker === navigator.top)
        XCTAssertTrue(navigator.back())
        XCTAssertTrue(root === navigator.top)
    }

    func testTheBackGestureDragsNothingWhileTheTopScreenStepsBack() {
        navigator.push(TestScreen("picker", steps: 1))
        display.moves.removeAll()
        navigator.dragBack(0.5)
        XCTAssertEqual([], display.moves)
    }

    func testTheRootIsShownAtOnce() {
        _ = navigator
        assertShown([root])
        XCTAssertTrue(root === navigator.top)
        XCTAssertFalse(navigator.canGoBack)
    }

    func testBackAtTheRootChangesNothing() {
        XCTAssertFalse(navigator.back())
        assertShown([root])
        XCTAssertTrue(root === navigator.top)
        XCTAssertEqual([], canGoBackChanges)
    }

    func testPushShowsTheNewScreenOnTop() {
        let next = TestScreen("next")
        navigator.push(next)
        assertShown([root, next])
        XCTAssertTrue(next === navigator.top)
        XCTAssertTrue(navigator.canGoBack)
    }

    func testBackReturnsScreenByScreenToTheRoot() {
        let first = TestScreen("first")
        let second = TestScreen("second")
        navigator.push(first)
        navigator.push(second)
        XCTAssertTrue(navigator.back())
        XCTAssertTrue(first === navigator.top)
        XCTAssertTrue(navigator.back())
        XCTAssertTrue(root === navigator.top)
        XCTAssertFalse(navigator.back())
        assertShown([root, first, second, first, root])
        XCTAssertEqual(["show", "push", "push", "pop", "pop"], display.moves)
    }

    func testCanGoBackIsAnnouncedOnlyWhenItChanges() {
        navigator.push(TestScreen())
        navigator.push(TestScreen())
        navigator.back()
        navigator.back()
        navigator.back()
        XCTAssertEqual([true, false], canGoBackChanges)
    }

    func testTheBackGestureDragsTowardTheScreenBelowAndChangesTheStackOnlyOnBack() {
        let first = TestScreen("first")
        let second = TestScreen("second")
        navigator.push(first)
        navigator.push(second)
        navigator.dragBack(0.25)
        XCTAssertTrue(first === display.shown.last)
        XCTAssertTrue(second === navigator.top)
        navigator.cancelBack()
        XCTAssertTrue(second === navigator.top)
        navigator.dragBack(0.5)
        XCTAssertTrue(navigator.back())
        XCTAssertTrue(first === navigator.top)
        XCTAssertEqual(["show", "push", "push", "drag 0.25", "cancel", "drag 0.5", "pop"], display.moves)
    }

    func testTheBackGestureAtTheRootDragsNothing() {
        navigator.dragBack(0.5)
        XCTAssertEqual(["show"], display.moves)
    }

    func testAScreenAlreadyOnTheStackIsNotOneToPush() {
        let next = TestScreen("next")
        navigator.push(next)
        XCTAssertTrue(navigator.holds(next))
        XCTAssertTrue(navigator.holds(root))
        XCTAssertFalse(navigator.holds(TestScreen()))
    }

    func testARestoredStackShowsOnlyItsTopAndGoesBackThroughEveryScreen() {
        let first = TestScreen("first")
        let second = TestScreen("second")
        let restored = Navigator(screens: [root, first, second], display: display, opens: false)
        assertShown([second])
        XCTAssertTrue(second === restored.top)
        XCTAssertTrue(restored.canGoBack)
        assertStack([root, first, second], restored)
        XCTAssertTrue(restored.back())
        XCTAssertTrue(restored.back())
        XCTAssertTrue(root === restored.top)
        XCTAssertFalse(restored.back())
        XCTAssertEqual(["show again", "pop", "pop"], display.moves)
    }

    func testTheStackForSavingFollowsPushAndBack() {
        let next = TestScreen("next")
        navigator.push(next)
        assertStack([root, next], navigator)
        navigator.back()
        assertStack([root], navigator)
    }

    func testReplaceBringsTheNewTopInAndBackLeadsThroughTheNewStack() {
        let leaving = TestScreen("leaving")
        let below = TestScreen("below")
        let next = TestScreen("next")
        navigator.push(leaving)
        navigator.replace([root, below, next])
        XCTAssertTrue(next === navigator.top)
        assertStack([root, below, next], navigator)
        XCTAssertTrue(navigator.back())
        XCTAssertTrue(below === navigator.top)
        XCTAssertTrue(navigator.back())
        XCTAssertTrue(root === navigator.top)
        assertShown([root, leaving, next, below, root])
        XCTAssertEqual(["show", "push", "push", "pop", "pop"], display.moves)
    }

    func testReplaceAnnouncesCanGoBackOnlyWhenItChanges() {
        let home = TestScreen("home")
        navigator.replace([home])
        XCTAssertEqual([], canGoBackChanges)
        navigator.replace([home, TestScreen()])
        XCTAssertEqual([true], canGoBackChanges)
        navigator.replace([TestScreen()])
        XCTAssertEqual([true, false], canGoBackChanges)
        XCTAssertFalse(navigator.canGoBack)
    }

    func testReplaceNeedsANewTopAndEachScreenOnce() {
        let next = TestScreen("next")
        navigator.push(next)
        XCTAssertFalse(navigator.canReplace(with: []))
        XCTAssertFalse(navigator.canReplace(with: [root, next]))
        let twice = TestScreen("twice")
        XCTAssertFalse(navigator.canReplace(with: [twice, twice, TestScreen()]))
        XCTAssertTrue(navigator.canReplace(with: [root, TestScreen()]))
        assertStack([root, next], navigator)
    }

    func testAStackHasARootAndEachScreenOnce() {
        XCTAssertFalse(Navigator<Display>.isStack([]))
        let twice = TestScreen("twice")
        XCTAssertFalse(Navigator<Display>.isStack([root, twice, twice]))
        XCTAssertTrue(Navigator<Display>.isStack([root, twice]))
    }
}
