import Core
import XCTest

/// A frame clock driven by a test: frames run only when the test asks, 60 to a second.
final class TestFrames {
    static let frameNanos: Int64 = 16_666_667

    var now: Int64 = 0
    private var frameRequested = false
    private(set) lazy var clock = FrameClock(
        requestFrame: { [unowned self] in frameRequested = true },
        nowNanos: { [unowned self] in now }
    )

    /// Runs one frame if the clock asked for one; returns whether it did.
    @discardableResult
    func frame() -> Bool {
        if !frameRequested { return false }
        frameRequested = false
        now += Self.frameNanos
        clock.doFrame(now)
        return true
    }

    func frames(_ count: Int) {
        for _ in 0..<count { frame() }
    }

    /// Runs frames until the clock stops asking; returns how many ran.
    @discardableResult
    func runToRest(file: StaticString = #filePath, line: UInt = #line) -> Int {
        var frames = 0
        while frame() {
            frames += 1
            if frames >= 1000 {
                XCTFail("never settled", file: file, line: line)
                break
            }
        }
        return frames
    }
}

final class AnimatedValueTest: XCTestCase {
    private let frames = TestFrames()
    private var changes: [Float] = []
    private lazy var animated = AnimatedValue(clock: frames.clock, initial: 0, threshold: 0.5) { [unowned self] in
        changes.append($0)
    }
    private let spring = Spring(stiffness: 400, dampingRatio: 1)

    func testSettlesExactlyOnTheTargetAndStopsAskingForFrames() {
        animated.animateTo(100, spring: spring)
        let count = frames.runToRest()
        XCTAssertEqual(100, animated.value)
        XCTAssertEqual(0, animated.velocity)
        XCTAssertFalse(animated.isAnimating)
        XCTAssertEqual(100, changes.last)
        XCTAssertTrue((10...60).contains(count), "took \(count) frames")
    }

    func testReportsEveryFrameAndMovesTowardTheTarget() {
        animated.animateTo(100, spring: spring)
        frames.frame()
        frames.frame()
        XCTAssertEqual(2, changes.count)
        XCTAssertTrue(changes[0] > 0 && changes[1] > changes[0])
        XCTAssertTrue(animated.isAnimating)
    }

    func testOnEndRunsOnceWhenSettled() {
        var ends = 0
        animated.animateTo(100, spring: spring) { ends += 1 }
        frames.runToRest()
        XCTAssertEqual(1, ends)
    }

    func testAnAnimationStartedFromTheLastChangeInterruptsTheSettledOne() {
        var firstEnds = 0
        var bouncing: AnimatedValue?
        bouncing = AnimatedValue(clock: frames.clock, initial: 0, threshold: 0.5) { [unowned self] in
            if $0 == 100 { bouncing?.animateTo(0, spring: spring) }
        }
        bouncing?.animateTo(100, spring: spring) { firstEnds += 1 }
        frames.runToRest()
        XCTAssertEqual(0, firstEnds)
        XCTAssertEqual(0, bouncing?.value)
        bouncing = nil
    }

    func testRetargetingKeepsValueAndVelocityContinuous() {
        animated.animateTo(100, spring: spring)
        frames.frames(5)
        let valueBefore = animated.value
        let velocityBefore = animated.velocity
        XCTAssertGreaterThan(velocityBefore, 0)
        animated.animateTo(-50, spring: spring)
        XCTAssertEqual(valueBefore, animated.value)
        XCTAssertEqual(velocityBefore, animated.velocity)
        frames.frame()
        // Still carried forward by its speed on the first frame, then bending back.
        XCTAssertGreaterThan(animated.value, valueBefore)
        frames.runToRest()
        XCTAssertEqual(-50, animated.value)
    }

    func testAnInterruptedAnimationNeverCallsItsOnEnd() {
        var firstEnds = 0
        var secondEnds = 0
        animated.animateTo(100, spring: spring) { firstEnds += 1 }
        frames.frames(3)
        animated.animateTo(30, spring: spring) { secondEnds += 1 }
        frames.runToRest()
        XCTAssertEqual(0, firstEnds)
        XCTAssertEqual(1, secondEnds)
    }

    func testStartVelocityHandsOffAFlingsSpeed() {
        animated.animateTo(0, spring: spring, startVelocity: 2000)
        frames.frame()
        XCTAssertGreaterThan(animated.value, 0, "a fling at rest on its target still moves")
        frames.runToRest()
        XCTAssertEqual(0, animated.value)
    }

    func testSnapToJumpsAndEndsTheAnimation() {
        var ends = 0
        animated.animateTo(100, spring: spring) { ends += 1 }
        frames.frame()
        animated.snapTo(40)
        XCTAssertEqual(40, animated.value)
        XCTAssertEqual(40, changes.last)
        XCTAssertFalse(animated.isAnimating)
        frames.runToRest()
        XCTAssertEqual(40, animated.value)
        XCTAssertEqual(0, ends)
    }

    func testStopFreezesTheValueWhereItIs() {
        animated.animateTo(100, spring: spring)
        frames.frames(3)
        let frozen = animated.value
        animated.stop()
        frames.runToRest()
        XCTAssertEqual(frozen, animated.value)
        XCTAssertEqual(0, animated.velocity)
        XCTAssertEqual(frozen, animated.target)
    }

    func testAFrameTimeBeforeTheStartDoesNotMoveBackward() {
        frames.now = 10 * TestFrames.frameNanos
        animated.animateTo(100, spring: spring)
        frames.clock.doFrame(9 * TestFrames.frameNanos)
        XCTAssertEqual(0, animated.value)
        frames.now = 11 * TestFrames.frameNanos
        frames.clock.doFrame(frames.now)
        XCTAssertGreaterThan(animated.value, 0)
    }

    func testADroppedFrameLandsWhereTwoFramesWould() {
        animated.animateTo(100, spring: spring)
        frames.clock.doFrame(2 * TestFrames.frameNanos)
        let seconds = Double(TestFrames.frameNanos) / 1e9
        let one = spring.step(value: 0, velocity: 0, target: 100, seconds: seconds)
        let two = spring.step(value: one.value, velocity: one.velocity, target: 100, seconds: seconds)
        XCTAssertEqual(two.value, animated.value, accuracy: 0.001)
        XCTAssertEqual(two.velocity, animated.velocity, accuracy: 0.01)
    }

    func testAnimatingToWhereItRestsEndsAtOnce() {
        var ends = 0
        animated.animateTo(0, spring: spring) { ends += 1 }
        XCTAssertEqual(1, frames.runToRest())
        XCTAssertEqual(1, ends)
        XCTAssertTrue(changes.isEmpty)
    }
}
