import Core
import XCTest

// Spring's preconditions stop the process in Swift, so the Kotlin cases that expect a throw for
// a stiffness or damping ratio of zero have no twin here.
final class SpringTest: XCTestCase {
    private let ratios: [Float] = [0.3, 0.7, 1, 1.5, 3]

    /// Integrates the spring's equation in tiny steps, independently of the exact solution.
    private func integrate(_ spring: Spring, value: Float, velocity: Float, target: Float, seconds: Double) -> Spring.State {
        let steps = 200_000
        let dt = seconds / Double(steps)
        let k = Double(spring.stiffness)
        let c = 2.0 * Double(spring.dampingRatio) * k.squareRoot()
        var x = Double(value - target)
        var v = Double(velocity)
        for _ in 0..<steps {
            // Semi-implicit Euler: stable and accurate enough at this step size.
            v += (-k * x - c * v) * dt
            x += v * dt
        }
        return Spring.State(value: Float(Double(target) + x), velocity: Float(v))
    }

    func testExactSolutionMatchesNumericIntegrationForEveryDampingKind() {
        // Ratios just around 1 check the formulas next to the switch to the critical one.
        for ratio in ratios + [0.999, 1.001] {
            let spring = Spring(stiffness: 400, dampingRatio: ratio)
            for seconds in [0.016, 0.1, 0.35] {
                let exact = spring.step(value: 0, velocity: 900, target: 100, seconds: seconds)
                let numeric = integrate(spring, value: 0, velocity: 900, target: 100, seconds: seconds)
                XCTAssertEqual(numeric.value, exact.value, accuracy: 0.05, "value, ratio \(ratio) at \(seconds) s")
                XCTAssertEqual(numeric.velocity, exact.velocity, accuracy: 0.5, "velocity, ratio \(ratio) at \(seconds) s")
            }
        }
    }

    func testManyShortStepsLandWhereOneLongStepDoes() {
        for ratio in ratios {
            let spring = Spring(stiffness: 300, dampingRatio: ratio)
            let long = spring.step(value: 20, velocity: -500, target: -40, seconds: 0.3)
            var short = Spring.State(value: 20, velocity: -500)
            for _ in 0..<18 {
                short = spring.step(value: short.value, velocity: short.velocity, target: -40, seconds: 0.3 / 18)
            }
            XCTAssertEqual(long.value, short.value, accuracy: 0.01, "value, ratio \(ratio)")
            XCTAssertEqual(long.velocity, short.velocity, accuracy: 0.1, "velocity, ratio \(ratio)")
        }
    }

    func testZeroTimeChangesNothing() {
        for ratio in ratios {
            let state = Spring(stiffness: 500, dampingRatio: ratio).step(value: 3, velocity: 70, target: 50, seconds: 0)
            XCTAssertEqual(3, state.value, accuracy: 1e-4)
            XCTAssertEqual(70, state.velocity, accuracy: 1e-3)
        }
    }

    func testUnderdampedSpringOvershootsTheTarget() {
        let spring = Spring(stiffness: 400, dampingRatio: 0.3)
        let highest = (1...100).map { spring.step(value: 0, velocity: 0, target: 100, seconds: Double($0) * 0.01).value }.max() ?? 0
        XCTAssertGreaterThan(highest, 100.5)
    }

    func testCriticalAndOverdampedSpringsApproachWithoutOvershoot() {
        for ratio: Float in [1, 1.00005, 1.5, 3] {
            let spring = Spring(stiffness: 400, dampingRatio: ratio)
            let highest = (1...300).map { spring.step(value: 0, velocity: 0, target: 100, seconds: Double($0) * 0.01).value }.max() ?? 0
            XCTAssertLessThanOrEqual(highest, 100, "ratio \(ratio)")
            XCTAssertEqual(
                100, spring.step(value: 0, velocity: 0, target: 100, seconds: 10).value, accuracy: 0.01, "ratio \(ratio) settles")
        }
    }
}
