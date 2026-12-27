/// Estimates how fast a finger moves along one axis from its recent positions: the slope of a
/// straight line fitted (least squares) through the samples of the last `windowNanos`. A line
/// over a short window smooths the jitter of single touch samples without lagging far behind
/// a change of speed.
///
/// A finger that rested longer than `stoppedNanos` before the moment asked about has no
/// speed: lifting it after a pause must not fling.
public final class VelocityEstimator {
    private var times = [Int64](repeating: 0, count: VelocityEstimator.capacity)
    private var positions = [Float](repeating: 0, count: VelocityEstimator.capacity)
    private var count = 0
    private var newest = -1

    public init() {}

    public func clear() {
        count = 0
        newest = -1
    }

    /// Records the finger at `position` at `timeNanos`; times never go backward.
    public func add(timeNanos: Int64, position: Float) {
        newest = (newest + 1) % VelocityEstimator.capacity
        times[newest] = timeNanos
        positions[newest] = position
        if count < VelocityEstimator.capacity { count += 1 }
    }

    /// Units per second at `nowNanos`, usually the time the finger lifted.
    public func velocity(nowNanos: Int64) -> Float {
        if count < 2 { return 0 }
        let newestTime = times[newest]
        if nowNanos - newestTime > VelocityEstimator.stoppedNanos { return 0 }
        var n = 0
        var sumT = 0.0
        var sumP = 0.0
        var sumTT = 0.0
        var sumTP = 0.0
        for i in 0..<count {
            let index = (newest - i + VelocityEstimator.capacity) % VelocityEstimator.capacity
            let age = newestTime - times[index]
            if age > VelocityEstimator.windowNanos { break }
            let t = -Double(age) / VelocityEstimator.nanosPerSecond
            let p = Double(positions[index])
            n += 1
            sumT += t
            sumP += p
            sumTT += t * t
            sumTP += t * p
        }
        let denominator = Double(n) * sumTT - sumT * sumT
        if n < 2 || denominator <= 0 { return 0 }
        return Float((Double(n) * sumTP - sumT * sumP) / denominator)
    }

    private static let capacity = 20
    private static let windowNanos: Int64 = 100_000_000
    private static let stoppedNanos: Int64 = 40_000_000
    private static let nanosPerSecond = 1_000_000_000.0
}
