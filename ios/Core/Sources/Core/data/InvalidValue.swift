/// A value a record refuses to hold, such as a range that runs backwards. The app never makes
/// one; reading stored data turns it into a `StoredDataError`.
public struct InvalidValue: Error, Equatable, CustomStringConvertible {
    public let description: String

    public init(_ description: String) { self.description = description }
}
