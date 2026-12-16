/// How many tests were taken at one passage level and how long they took in all.
public struct LevelTotal: Hashable, Sendable {
    public let tests: Int
    public let timeMs: Int64

    public init(_ tests: Int, _ timeMs: Int64) {
        self.tests = tests
        self.timeMs = timeMs
    }
}
