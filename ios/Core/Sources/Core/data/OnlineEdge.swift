/// Tells when the phone comes online: the first time a network is reachable, also when the app
/// starts online, and each time it is reachable again after it was lost. A change between two
/// reachable networks is not a coming online.
public struct OnlineEdge: Sendable {
    private var online = false

    public init() {}

    /// Takes whether a network is reachable now; true when the phone just came online.
    public mutating func update(reachable: Bool) -> Bool {
        defer { online = reachable }
        return reachable && !online
    }
}
