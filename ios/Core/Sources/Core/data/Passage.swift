/// A passage the person learns: an address in a translation, its text and its tags.
///
/// `updatedAt` moves on every change and decides which copy wins in a sync. A deleted passage
/// stays as a tombstone (`deleted`) so the deletion reaches the other devices; its history stays.
/// When the passage was last trained is not stored here: it is read from the history.
///
/// An ESV passage keeps no text of its own, so all ESV text on the device stays within the ESV
/// limit, and a sync carries only its address: its `text` is empty, and its text is the kept or
/// fetched one of its address. The one exception is an ESV verse the person typed by hand: it is
/// `ownText`, its `text` is its own, and it counts toward the same limit. The translation, the
/// text and that flag are set together, through the init, which checks them.
public struct Passage: Hashable, Sendable {
    public var id: String
    public var updatedAt: Int64
    public var deleted: Bool
    /// The record this one was joined into, when a sync found the two were one; its tests count there.
    public var joinedInto: String?
    public var createdAt: Int64
    /// The translation's id; nil for text the person typed in no listed translation.
    public let translationId: String?
    public var address: Address
    public let text: String
    public var tagIds: [String]
    /// The level the person trains at.
    public var level: PassageLevel
    /// The highest level the history has earned.
    public var maxLevel: PassageLevel
    /// A higher level is earned and not yet taken.
    public var levelUpAvailable: Bool
    /// When each level was first reached, in epoch milliseconds.
    public var levelReachedAt: [PassageLevel: Int64]
    /// The passage is due again this many days after its last training; nil for never.
    public var repeatEveryDays: Int?
    public var repeatReminderOn: Bool
    /// The passage list shows the passage's whole text; otherwise only its first line.
    public var collapsed: Bool
    /// The text is a verse the person typed by hand in ESV, kept as its own.
    public let ownText: Bool

    public init(
        id: String,
        updatedAt: Int64,
        deleted: Bool = false,
        joinedInto: String? = nil,
        createdAt: Int64,
        translationId: String?,
        address: Address,
        text: String,
        tagIds: [String] = [],
        level: PassageLevel = .one,
        maxLevel: PassageLevel = .one,
        levelUpAvailable: Bool = false,
        levelReachedAt: [PassageLevel: Int64] = [:],
        repeatEveryDays: Int? = nil,
        repeatReminderOn: Bool = false,
        collapsed: Bool = false,
        ownText: Bool = false
    ) throws(InvalidValue) {
        guard translationId != TranslationText.esv || text.isEmpty || ownText else {
            throw InvalidValue("ESV passage \(id) keeps no text of its own")
        }
        guard !ownText || translationId == TranslationText.esv else {
            throw InvalidValue("passage \(id) is own text in ESV only")
        }
        self.id = id
        self.updatedAt = updatedAt
        self.deleted = deleted
        self.joinedInto = joinedInto
        self.createdAt = createdAt
        self.translationId = translationId
        self.address = address
        self.text = text
        self.tagIds = tagIds
        self.level = level
        self.maxLevel = maxLevel
        self.levelUpAvailable = levelUpAvailable
        self.levelReachedAt = levelReachedAt
        self.repeatEveryDays = repeatEveryDays
        self.repeatReminderOn = repeatReminderOn
        self.collapsed = collapsed
        self.ownText = ownText
    }
}
