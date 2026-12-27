import Core
import XCTest

final class VelocityEstimatorTest: XCTestCase {
    private let estimator = VelocityEstimator()
    private let milli: Int64 = 1_000_000

    /// Adds a sample every 8 ms for `count` samples from `startMs`, moving `perMs` per ms.
    private func steady(count: Int, perMs: Float, startMs: Int64 = 0, startPosition: Float = 0) {
        for i in 0..<count {
            let ms = startMs + Int64(i) * 8
            estimator.add(timeNanos: ms * milli, position: startPosition + Float(ms - startMs) * perMs)
        }
    }

    func testASteadyMoveGivesItsSpeedPerSecond() {
        steady(count: 10, perMs: 2)
        XCTAssertEqual(2000, estimator.velocity(nowNanos: 72 * milli), accuracy: 0.5)
    }

    func testMovingBackwardGivesANegativeSpeed() {
        steady(count: 10, perMs: -1.5)
        XCTAssertEqual(-1500, estimator.velocity(nowNanos: 72 * milli), accuracy: 0.5)
    }

    func testOnlyTheLastHundredMillisecondsCount() {
        steady(count: 13, perMs: 5)
        // A slow stretch longer than the window replaces the fast start.
        steady(count: 15, perMs: 1, startMs: 104, startPosition: 520)
        XCTAssertEqual(1000, estimator.velocity(nowNanos: 216 * milli), accuracy: 0.5)
    }

    func testJitterIsSmoothedOut() {
        for i in 0..<12 {
            let jitter: Float = i % 2 == 0 ? 3 : -3
            estimator.add(timeNanos: Int64(i) * 8 * milli, position: Float(i) * 8 + jitter)
        }
        XCTAssertEqual(1000, estimator.velocity(nowNanos: 88 * milli), accuracy: 120)
    }

    func testAFingerThatRestedBeforeLiftingHasNoSpeed() {
        steady(count: 10, perMs: 2)
        XCTAssertEqual(0, estimator.velocity(nowNanos: (72 + 41) * milli))
        XCTAssertEqual(2000, estimator.velocity(nowNanos: (72 + 39) * milli), accuracy: 0.5)
    }

    func testFewerThanTwoSamplesHaveNoSpeed() {
        XCTAssertEqual(0, estimator.velocity(nowNanos: 0))
        estimator.add(timeNanos: 0, position: 50)
        XCTAssertEqual(0, estimator.velocity(nowNanos: 0))
    }

    func testSamplesAtTheSameMomentHaveNoSpeed() {
        estimator.add(timeNanos: 10 * milli, position: 0)
        estimator.add(timeNanos: 10 * milli, position: 40)
        XCTAssertEqual(0, estimator.velocity(nowNanos: 10 * milli))
    }

    func testClearForgetsEarlierSamples() {
        steady(count: 10, perMs: 2)
        estimator.clear()
        estimator.add(timeNanos: 100 * milli, position: 0)
        XCTAssertEqual(0, estimator.velocity(nowNanos: 100 * milli))
    }

    func testMoreSamplesThanItKeepsStillGiveTheSpeed() {
        steady(count: 50, perMs: 0.5)
        XCTAssertEqual(500, estimator.velocity(nowNanos: 392 * milli), accuracy: 0.5)
    }
}
