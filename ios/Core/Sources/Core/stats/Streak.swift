/// `days` trained in a row up to today or yesterday; `today` when today is one of them.
public struct Streak: Hashable, Sendable {
    public let days: Int
    public let today: Bool

    public init(_ days: Int, today: Bool) {
        self.days = days
        self.today = today
    }
}
