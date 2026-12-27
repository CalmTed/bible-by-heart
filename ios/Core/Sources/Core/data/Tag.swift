/// A tag the person puts on passages. Passages refer to it by `id`, so renaming it changes no
/// passage. A deleted tag stays as a tombstone so the deletion reaches the other devices.
public struct Tag: Hashable, Sendable {
    /// The name of the built-in archive tag: a passage carrying it is archived.
    public static let archivedName = "Archived"

    public var id: String
    public var updatedAt: Int64
    public var deleted: Bool
    /// The record this one was joined into, when a sync found the two were one; its tests count there.
    public var joinedInto: String?
    public var name: String

    public init(id: String, updatedAt: Int64, deleted: Bool = false, joinedInto: String? = nil, name: String) {
        self.id = id
        self.updatedAt = updatedAt
        self.deleted = deleted
        self.joinedInto = joinedInto
        self.name = name
    }
}
