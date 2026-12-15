/// A finished test read for scheduling: when it was made and whether it had any error.
public struct TestOutcome: Hashable, Sendable {
    public let at: Int64
    public let slipped: Bool

    public init(at: Int64, slipped: Bool) {
        self.at = at
        self.slipped = slipped
    }
}
