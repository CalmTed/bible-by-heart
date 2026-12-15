import Foundation

/// A damped spring with a mass of one, pulling a value toward its target.
///
/// `stiffness` sets how fast it moves (the undamped angular frequency is its square root, in
/// radians per second). `dampingRatio` sets how it arrives: below 1 it overshoots and bounces,
/// 1 arrives as fast as possible without overshooting, above 1 creeps in more slowly.
///
/// `step` solves the spring's equation exactly instead of integrating it, so the result does
/// not depend on the frame rate: one long step and many short ones land in the same place, and
/// a dropped frame never makes the motion unstable.
public struct Spring: Equatable, Sendable {
    public let stiffness: Float
    public let dampingRatio: Float

    /// Both positive.
    public init(stiffness: Float, dampingRatio: Float) {
        precondition(stiffness > 0, "stiffness must be positive")
        precondition(dampingRatio > 0, "dampingRatio must be positive")
        self.stiffness = stiffness
        self.dampingRatio = dampingRatio
    }

    /// Where a value is and how fast it moves, in units and units per second.
    public struct State: Equatable, Sendable {
        public let value: Float
        public let velocity: Float

        public init(value: Float, velocity: Float) {
            self.value = value
            self.velocity = velocity
        }
    }

    /// The state `seconds` after starting at `value` with `velocity`, pulled toward `target`.
    public func step(value: Float, velocity: Float, target: Float, seconds: Double) -> State {
        let x0 = Double(value - target)
        let v0 = Double(velocity)
        let t = seconds
        let w0 = Double(stiffness).squareRoot()
        let zeta = Double(dampingRatio)
        let x: Double
        let v: Double
        if abs(zeta - 1) < Spring.criticalTolerance {
            let b = v0 + w0 * x0
            let decay = exp(-w0 * t)
            x = (x0 + b * t) * decay
            v = b * decay - w0 * x
        } else if zeta < 1 {
            let a = zeta * w0
            let wd = w0 * (1 - zeta * zeta).squareRoot()
            let b = (v0 + a * x0) / wd
            let decay = exp(-a * t)
            let c = cos(wd * t)
            let s = sin(wd * t)
            x = decay * (x0 * c + b * s)
            v = -a * x + decay * wd * (b * c - x0 * s)
        } else {
            let root = (zeta * zeta - 1).squareRoot()
            let r1 = -w0 * (zeta - root)
            let r2 = -w0 * (zeta + root)
            let c2 = (v0 - r1 * x0) / (r2 - r1)
            let c1 = x0 - c2
            let e1 = exp(r1 * t)
            let e2 = exp(r2 * t)
            x = c1 * e1 + c2 * e2
            v = c1 * r1 * e1 + c2 * r2 * e2
        }
        return State(value: Float(Double(target) + x), velocity: Float(v))
    }

    /// Ratios this close to 1 use the critical solution; the others divide by almost zero.
    private static let criticalTolerance = 1e-4
}
