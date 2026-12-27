/// A finished test read for scheduling: when it was made, the `day` it counts for and whether it had any error.
public struct TestOutcome: Hashable, Sendable {
    public let at: Int64
    public let day: LocalDate
    public let slipped: Bool

    public init(at: Int64, day: LocalDate, slipped: Bool) {
        self.at = at
        self.day = day
        self.slipped = slipped
    }
}
