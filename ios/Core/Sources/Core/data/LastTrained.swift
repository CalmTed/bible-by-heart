/// When a passage was last trained: the moment `at` of its newest test and the `day` that test counts for.
public struct LastTrained: Hashable, Sendable {
    public let at: Int64
    public let day: LocalDate

    public init(at: Int64, day: LocalDate) {
        self.at = at
        self.day = day
    }
}
