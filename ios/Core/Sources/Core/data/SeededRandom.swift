/// The random both apps draw from: Kotlin's `Random(seed)` (Marsaglia's xorwow), number for
/// number, so one seed gives the same tests, orders and picks on Android and on the iPhone.
/// Swift's own generators and `shuffled()` draw differently; the rules use these methods instead.
///
/// A class, as on Android, so every part of a session draws from one sequence.
public final class SeededRandom {
    private var x: Int32
    private var y: Int32
    private var z: Int32
    private var w: Int32
    private var v: Int32
    private var addend: Int32

    /// As Kotlin's `Random(seed: Int)`.
    public convenience init(seed: Int32) {
        self.init(seed1: seed, seed2: seed >> 31)
    }

    /// As Kotlin's `Random(seed: Long)`.
    public convenience init(seed: Int64) {
        self.init(seed1: Int32(truncatingIfNeeded: seed), seed2: Int32(truncatingIfNeeded: seed >> 32))
    }

    /// Seeded from the system's generator, for draws no test repeats.
    public convenience init() {
        self.init(seed: Int64.random(in: Int64.min...Int64.max))
    }

    private init(seed1: Int32, seed2: Int32) {
        x = seed1
        y = seed2
        z = 0
        w = 0
        v = ~seed1
        addend = (seed1 &<< 10) ^ ushr(seed2, 4)
        // Some plain seeds start with zeroes in the upper bits; the first 64 numbers are dropped.
        for _ in 0..<64 { _ = nextInt() }
    }

    /// Any `Int32`.
    public func nextInt() -> Int32 {
        var t = x
        t = t ^ ushr(t, 2)
        x = y
        y = z
        z = w
        let v0 = v
        w = v0
        t = (t ^ (t &<< 1)) ^ v0 ^ (v0 &<< 4)
        v = t
        addend = addend &+ 362_437
        return t &+ addend
    }

    /// A number in `0..<until`; `until` is positive and fits in an `Int32`.
    public func nextInt(until: Int) -> Int {
        nextInt(from: 0, until: until)
    }

    /// A number in `from..<until`; both fit in an `Int32` and `until` is above `from`.
    public func nextInt(from: Int, until: Int) -> Int {
        precondition(from < until, "an empty range: \(from)..<\(until)")
        let low = Int32(from)
        let high = Int32(until)
        let n = high &- low
        if n > 0 || n == Int32.min {
            let drawn: Int32
            if n & (0 &- n) == n {
                drawn = nextBits(31 - n.leadingZeroBitCount)
            } else {
                var bits: Int32
                var value: Int32
                repeat {
                    bits = ushr(nextInt(), 1)
                    value = bits % n
                } while bits &- value &+ (n &- 1) < 0
                drawn = value
            }
            return Int(low &+ drawn)
        }
        while true {
            let drawn = nextInt()
            if low <= drawn && drawn < high { return Int(drawn) }
        }
    }

    /// A number in `0..<1` with 53 random bits.
    public func nextDouble() -> Double {
        let high = Int64(nextBits(26))
        let low = Int64(nextBits(27))
        return Double((high << 27) + low) / Double(Int64(1) << 53)
    }

    /// A number in `0..<1` with 24 random bits.
    public func nextFloat() -> Float {
        Float(nextBits(24)) / Float(1 << 24)
    }

    public func nextBoolean() -> Bool {
        nextBits(1) != 0
    }

    /// The upper `count` bits of the next number, 0 to 32 of them; a number is drawn even for 0.
    private func nextBits(_ count: Int) -> Int32 {
        ushr(nextInt(), 32 - count) & ((0 &- Int32(count)) >> 31)
    }
}

extension Array {
    /// The elements in an order drawn as Kotlin's `shuffled(random)` draws it.
    public func shuffled(by random: SeededRandom) -> [Element] {
        var result = self
        var index = result.count - 1
        while index >= 1 {
            result.swapAt(index, random.nextInt(until: index + 1))
            index -= 1
        }
        return result
    }

    /// One element drawn as Kotlin's `random(random)` draws it; the array is not empty.
    public func randomElement(by random: SeededRandom) -> Element {
        self[random.nextInt(until: count)]
    }
}

/// Kotlin's `ushr`: shifts right filling with zeroes, the shift taken modulo 32.
private func ushr(_ value: Int32, _ shift: Int) -> Int32 {
    Int32(bitPattern: UInt32(bitPattern: value) &>> UInt32(shift))
}
