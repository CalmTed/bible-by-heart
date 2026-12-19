import Core
import XCTest

final class StageTest: XCTestCase {
    private struct Placed {
        let over: TestScreen
        let under: TestScreen?
        let progress: Float
    }

    private final class Host: StageHost {
        /// The screens on the display, bottom to top.
        var attached: [TestScreen] = []
        var focused: [TestScreen] = []
        var opened: [String] = []
        var placed: Placed?

        func attach(_ screen: TestScreen, below: Bool) {
            XCTAssertFalse(attached.contains { $0 === screen }, "\(screen) attached twice")
            if below { attached.insert(screen, at: 0) } else { attached.append(screen) }
        }

        func opened(_ screen: TestScreen) {
            XCTAssertTrue(attached.contains { $0 === screen }, "\(screen) opened but not attached")
            opened.append(screen.description)
        }

        func detach(_ screen: TestScreen) {
            let before = attached.count
            attached.removeAll { $0 === screen }
            XCTAssertEqual(before - 1, attached.count, "\(screen) detached but not attached")
        }

        func place(over: TestScreen, under: TestScreen?, progress: Float) {
            placed = Placed(over: over, under: under, progress: progress)
        }

        func focus(_ screen: TestScreen) {
            focused.append(screen)
        }
    }

    private let frames = TestFrames()
    private let host = Host()
    private lazy var stage = Stage(clock: frames.clock, host: host)

    private let a = TestScreen("a")
    private let b = TestScreen("b")
    private let c = TestScreen("c")

    private func progress() -> Float { host.placed?.progress ?? .nan }

    private func assertAttached(_ expected: [TestScreen], file: StaticString = #filePath, line: UInt = #line) {
        XCTAssertEqual(
            expected.map { ObjectIdentifier($0) }, host.attached.map { ObjectIdentifier($0) }, "\(host.attached)", file: file, line: line)
    }

    private func assertAtRest(_ screen: TestScreen, file: StaticString = #filePath, line: UInt = #line) {
        assertAttached([screen], file: file, line: line)
        XCTAssertTrue(screen === stage.top, file: file, line: line)
        guard let last = host.placed else { return XCTFail("nothing placed", file: file, line: line) }
        XCTAssertTrue(screen === last.over, file: file, line: line)
        XCTAssertNil(last.under, file: file, line: line)
        XCTAssertEqual(1, last.progress, file: file, line: line)
    }

    func testShowPutsOneScreenInPlaceAtOnce() {
        stage.show(a)
        assertAtRest(a)
        XCTAssertEqual(1, host.focused.count)
        XCTAssertTrue(a === host.focused.last)
        XCTAssertEqual(0, frames.runToRest())
    }

    func testPushSlidesTheNewScreenInOverTheOldOneThenRemovesTheOld() {
        stage.show(a)
        stage.push(b)
        assertAttached([a, b])
        XCTAssertTrue(b === stage.top)
        XCTAssertTrue(b === host.focused.last)
        XCTAssertEqual(0, progress())
        XCTAssertTrue(a === host.placed?.under)
        frames.frames(3)
        XCTAssertTrue(progress() > 0 && progress() < 1)
        let count = frames.runToRest()
        XCTAssertTrue((10...60).contains(count), "took \(count) frames")
        assertAtRest(b)
    }

    func testPopSlidesTheTopScreenOutAndUncoversTheOneBelow() {
        stage.show(a)
        stage.push(b)
        frames.runToRest()
        stage.pop(to: a)
        assertAttached([a, b])
        XCTAssertTrue(a === stage.top)
        XCTAssertTrue(a === host.focused.last)
        XCTAssertTrue(b === host.placed?.over)
        XCTAssertTrue(a === host.placed?.under)
        XCTAssertEqual(1, progress())
        frames.frames(3)
        XCTAssertLessThan(progress(), 1)
        frames.runToRest()
        assertAtRest(a)
    }

    func testGoingBackWhileAScreenComesInTurnsItAroundWithoutAJump() {
        stage.show(a)
        stage.push(b)
        frames.frames(4)
        let before = progress()
        stage.pop(to: a)
        XCTAssertTrue(a === stage.top)
        XCTAssertTrue(a === host.focused.last)
        frames.frame()
        // The screen carries its speed on for a moment, then bends back.
        XCTAssertTrue(progress() > before && progress() - before < 0.1)
        frames.runToRest()
        assertAtRest(a)
    }

    func testBringingALeavingScreenBackTurnsThePopAround() {
        stage.show(a)
        stage.push(b)
        frames.runToRest()
        stage.pop(to: a)
        frames.frames(4)
        let before = progress()
        stage.push(b)
        XCTAssertTrue(b === stage.top)
        XCTAssertTrue(b === host.focused.last)
        frames.frame()
        XCTAssertTrue(progress() < before && before - progress() < 0.1)
        frames.runToRest()
        assertAtRest(b)
    }

    func testAPushDuringAPushSettlesTheFirstAtOnce() {
        stage.show(a)
        stage.push(b)
        frames.frames(4)
        stage.push(c)
        assertAttached([b, c])
        XCTAssertTrue(b === host.placed?.under)
        XCTAssertEqual(0, progress())
        frames.runToRest()
        assertAtRest(c)
    }

    func testAPopDuringAPopSettlesTheFirstAtOnce() {
        stage.show(a)
        stage.push(b)
        frames.runToRest()
        stage.push(c)
        frames.runToRest()
        stage.pop(to: b)
        frames.frames(4)
        stage.pop(to: a)
        assertAttached([a, b])
        XCTAssertTrue(b === host.placed?.over)
        XCTAssertTrue(a === host.placed?.under)
        frames.runToRest()
        assertAtRest(a)
    }

    func testAPushDuringAPopFinishesThePopFirst() {
        stage.show(a)
        stage.push(b)
        frames.runToRest()
        stage.pop(to: a)
        frames.frames(4)
        stage.push(c)
        assertAttached([a, c])
        frames.runToRest()
        assertAtRest(c)
    }

    func testShowDuringATransitionLeavesOnlyThatScreen() {
        stage.show(a)
        stage.push(b)
        frames.frames(4)
        stage.show(c)
        assertAtRest(c)
        frames.runToRest()
        assertAtRest(c)
    }

    func testAScreenOpensEachTimeItComesOnTheDisplay() {
        stage.show(a)
        stage.push(b)
        frames.runToRest()
        stage.pop(to: a)
        frames.runToRest()
        stage.push(b)
        frames.runToRest()
        XCTAssertEqual(["a", "b", "a", "b"], host.opened)
    }

    func testAScreenBuiltAgainWhereItStoodDoesNotOpenButTheOneBelowItDoes() {
        stage.show(b, opens: false)
        XCTAssertEqual([], host.opened)
        stage.pop(to: a)
        XCTAssertEqual(["a"], host.opened)
    }

    func testAScreenStillOnTheDisplayDoesNotOpenAgain() {
        stage.show(a)
        stage.push(b)
        frames.frames(4)
        // Turned around both ways, neither screen ever left.
        stage.pop(to: a)
        frames.frames(2)
        stage.push(b)
        frames.runToRest()
        XCTAssertEqual(["a", "b"], host.opened)
    }

    func testTheBackGestureOpensTheScreenItUncoversAndNotTheOneItBringsBack() {
        restingOn(a, b)
        host.opened.removeAll()
        dragTo(a, 0.2)
        dragTo(a, 0.3)
        XCTAssertEqual(["a"], host.opened)
        stage.cancelDrag()
        frames.runToRest()
        XCTAssertEqual(["a"], host.opened)
    }

    /// The back gesture's finger moves on, one frame later.
    private func dragTo(_ to: TestScreen, _ share: Float) {
        frames.now += TestFrames.frameNanos
        stage.drag(to: to, share: share)
    }

    private func restingOn(_ screens: TestScreen...) {
        stage.show(screens[0])
        for screen in screens.dropFirst() {
            stage.push(screen)
            frames.runToRest()
        }
    }

    /// How far the progress falls in the first frame after the gesture lets go at `shares`.
    private func firstFrameDropAfterDragging(_ shares: Float...) -> Float {
        restingOn(a, b)
        for share in shares { dragTo(a, share) }
        let before = progress()
        stage.pop(to: a)
        frames.frame()
        return before - progress()
    }

    func testTheBackGestureMovesTheTopScreenWithTheFingerAndUncoversTheOneBelow() {
        restingOn(a, b)
        dragTo(a, 0.1)
        assertAttached([a, b])
        XCTAssertTrue(b === host.placed?.over)
        XCTAssertTrue(a === host.placed?.under)
        XCTAssertEqual(0.9, progress(), accuracy: 1e-6)
        dragTo(a, 0.35)
        XCTAssertEqual(0.65, progress(), accuracy: 1e-6)
        XCTAssertTrue(b === stage.top)
        XCTAssertEqual(0, frames.runToRest())
    }

    func testAScreenPulledAllTheWayOutStaysTheTopUntilTheGestureLetsGo() {
        restingOn(a, b)
        dragTo(a, 1.4)
        XCTAssertEqual(0, progress())
        XCTAssertTrue(b === stage.top)
        stage.cancelDrag()
        XCTAssertTrue(b === stage.top)
        frames.runToRest()
        assertAtRest(b)
    }

    func testGoingBackAfterTheGestureSlidesTheScreenOut() {
        restingOn(a, b)
        dragTo(a, 0.2)
        stage.pop(to: a)
        XCTAssertTrue(a === stage.top)
        XCTAssertTrue(a === host.focused.last)
        frames.runToRest()
        assertAtRest(a)
    }

    func testACancelledGestureBringsTheScreenBackWithoutLeavingIt() {
        restingOn(a, b)
        dragTo(a, 0.3)
        let focusBefore = host.focused.count
        stage.cancelDrag()
        XCTAssertTrue(b === stage.top)
        frames.frame()
        XCTAssertGreaterThan(progress(), 0.7)
        frames.runToRest()
        assertAtRest(b)
        XCTAssertEqual(focusBefore, host.focused.count)
    }

    func testTheScreenLeavesAtTheFingersSpeed() {
        let fast = firstFrameDropAfterDragging(0.1, 0.2, 0.3)
        let held = firstFrameDropAfterDragging(0.3, 0.3, 0.3, 0.3, 0.3, 0.3, 0.3)
        XCTAssertTrue(fast > 0.05 && fast > 3 * held, "fast \(fast), held \(held)")
    }

    func testACancelledGestureCarriesTheOutwardSpeedForAMoment() {
        restingOn(a, b)
        dragTo(a, 0.1)
        dragTo(a, 0.2)
        dragTo(a, 0.3)
        stage.cancelDrag()
        frames.frame()
        // The finger was pulling the screen out; that speed carries on for a moment.
        XCTAssertLessThan(progress(), 0.7)
        frames.runToRest()
        assertAtRest(b)
    }

    func testTheGestureCatchesAScreenComingInWhereItIs() {
        stage.show(a)
        stage.push(b)
        frames.frames(4)
        let caught = progress()
        dragTo(a, 0)
        XCTAssertEqual(caught, progress())
        dragTo(a, 0.1)
        XCTAssertEqual(caught - 0.1, progress(), accuracy: 1e-6)
        assertAttached([a, b])
        stage.cancelDrag()
        frames.runToRest()
        assertAtRest(b)
    }

    func testTheGestureDuringAPopFinishesThatPopFirst() {
        restingOn(a, b, c)
        stage.pop(to: b)
        frames.frames(2)
        dragTo(a, 0.1)
        assertAttached([a, b])
        XCTAssertTrue(b === host.placed?.over)
        XCTAssertEqual(0.9, progress(), accuracy: 1e-6)
        stage.pop(to: a)
        frames.runToRest()
        assertAtRest(a)
    }
}
