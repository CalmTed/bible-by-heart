/// What the passage list hides: a passage is hidden when any one of these matches it. Archived
/// passages are hidden until the person shows them.
public struct PassageFilter: Hashable, Sendable {
    /// Passages whose level is outside it are hidden.
    public var levels: LevelRange
    /// Passages carrying any of these tags are hidden. The archive tag is `hideArchived` instead,
    /// whatever its id.
    public var hiddenTagIds: Set<String>
    public var hideArchived: Bool
    /// Passages carrying no tag at all are hidden.
    public var hideUntagged: Bool
    public var hiddenTranslationIds: Set<String>

    public init(
        levels: LevelRange = LevelRange(),
        hiddenTagIds: Set<String> = [],
        hideArchived: Bool = true,
        hideUntagged: Bool = false,
        hiddenTranslationIds: Set<String> = []
    ) {
        self.levels = levels
        self.hiddenTagIds = hiddenTagIds
        self.hideArchived = hideArchived
        self.hideUntagged = hideUntagged
        self.hiddenTranslationIds = hiddenTranslationIds
    }
}
