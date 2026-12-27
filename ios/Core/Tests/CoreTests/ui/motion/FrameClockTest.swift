import Core
import XCTest

final class FrameClockTest: XCTestCase {
    private var requests = 0
    private lazy var clock = FrameClock(requestFrame: { [unowned self] in requests += 1 }, nowNanos: { 0 })

    func testAnIdleClockAsksForNoFrames() {
        clock.doFrame(16)
        XCTAssertEqual(0, requests)
    }

    func testAddingListenersAsksForOneFrame() {
        clock.add(FrameClock.Listener { _ in })
        clock.add(FrameClock.Listener { _ in })
        XCTAssertEqual(1, requests)
    }

    func testEveryListenerGetsTheFrameTime() {
        var seen: [Int64] = []
        clock.add(FrameClock.Listener { seen.append($0) })
        clock.add(FrameClock.Listener { seen.append($0 + 1) })
        clock.doFrame(1000)
        XCTAssertEqual([1000, 1001], seen)
    }

    func testFramesKeepComingWhileListenersRemain() {
        clock.add(FrameClock.Listener { _ in })
        clock.doFrame(16)
        clock.doFrame(32)
        XCTAssertEqual(3, requests)
    }

    func testFramesStopOnceTheLastListenerLeaves() {
        var listener: FrameClock.Listener?
        listener = FrameClock.Listener { [unowned self] _ in
            if let listener { clock.remove(listener) }
        }
        if let listener { clock.add(listener) }
        clock.doFrame(16)
        clock.doFrame(32)
        XCTAssertEqual(1, requests)
        listener = nil
    }

    func testAListenerRemovedEarlierInTheFrameIsSkipped() {
        var calls: [String] = []
        let second = FrameClock.Listener { _ in calls.append("second") }
        clock.add(
            FrameClock.Listener { [unowned self] _ in
                calls.append("first")
                clock.remove(second)
            })
        clock.add(second)
        clock.doFrame(16)
        XCTAssertEqual(["first"], calls)
    }

    func testAListenerAddedDuringAFrameStartsOnTheNext() {
        var calls: [Int64] = []
        let late = FrameClock.Listener { calls.append($0) }
        var first: FrameClock.Listener?
        first = FrameClock.Listener { [unowned self] _ in
            if let first { clock.remove(first) }
            clock.add(late)
        }
        if let first { clock.add(first) }
        clock.doFrame(16)
        XCTAssertEqual([], calls)
        XCTAssertEqual(2, requests)
        clock.doFrame(32)
        XCTAssertEqual([32], calls)
        first = nil
    }

    func testAListenerAddedTwiceIsCalledOnce() {
        var calls = 0
        let listener = FrameClock.Listener { _ in calls += 1 }
        clock.add(listener)
        clock.add(listener)
        clock.doFrame(16)
        XCTAssertEqual(1, calls)
    }
}
