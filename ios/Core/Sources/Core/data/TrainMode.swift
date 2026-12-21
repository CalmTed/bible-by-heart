/// A saved way to train: which passages a session takes, how many, in what order and at what
/// level. A deleted mode stays as a tombstone so the deletion reaches the other devices.
public struct TrainMode: Hashable, Sendable {
    public static let defaultSessionLength = 10

    public var id: String
    public var updatedAt: Int64
    public var deleted: Bool
    /// The record this one was joined into, when a sync found the two were one; its tests count there.
    public var joinedInto: String?
    public var name: String
    /// The mode the app ships with, which can be changed but not deleted.
    public var builtIn: Bool
    public var enabled: Bool
    /// Tests in a session; nil for every passage the mode takes.
    public var sessionLength: Int?
    /// Only passages in this translation; nil for any translation.
    public var translationId: String?
    /// A passage is taken only with every one of these tags.
    public var includeTagIds: [String]
    /// A passage with any of these tags is left out.
    public var excludeTagIds: [String]
    /// Every passage is tested at this level; nil for each passage's own level.
    public var testAsLevel: PassageLevel?
    public var order: PassageOrder

    public init(
        id: String,
        updatedAt: Int64,
        deleted: Bool = false,
        joinedInto: String? = nil,
        name: String,
        builtIn: Bool = false,
        enabled: Bool = true,
        sessionLength: Int? = TrainMode.defaultSessionLength,
        translationId: String? = nil,
        includeTagIds: [String] = [],
        excludeTagIds: [String] = [],
        testAsLevel: PassageLevel? = nil,
        order: PassageOrder = .oldestTrained
    ) {
        self.id = id
        self.updatedAt = updatedAt
        self.deleted = deleted
        self.joinedInto = joinedInto
        self.name = name
        self.builtIn = builtIn
        self.enabled = enabled
        self.sessionLength = sessionLength
        self.translationId = translationId
        self.includeTagIds = includeTagIds
        self.excludeTagIds = excludeTagIds
        self.testAsLevel = testAsLevel
        self.order = order
    }
}

/// How passages are ordered in the list and in a session. `rawValue` is what is stored.
public enum PassageOrder: String, CaseIterable, Sendable {
    case address = "address"
    case recentlyCreated = "recently-created"
    case oldestTrained = "oldest-trained"
    case level = "level"
    case maxLevel = "max-level"

    public var code: String { rawValue }

    public static func of(_ code: String) -> PassageOrder? { PassageOrder(rawValue: code) }
}
