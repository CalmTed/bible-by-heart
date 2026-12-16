/// A tag typed in settings to be the swipe tag: the tag of its name, made unless one is saved already.
public enum SwipeTagAdd {
    /// The id the swipe tag becomes, and the tag to save first; `tag` is nil when a saved tag of that name is used.
    public struct Made: Hashable, Sendable {
        public let id: String
        public let tag: Tag?

        public init(id: String, tag: Tag?) {
            self.id = id
            self.tag = tag
        }
    }

    /// The swipe tag `typed` makes; nil when the name is blank or the archive's. A saved tag of the
    /// same name, in any case, is used instead of a second one; names are matched as `TagNames`
    /// shows them, the built-in tag named `selectedName`.
    public static func made(_ tags: [Tag], _ typed: String, selectedName: String, newId: () -> String = RecordId.random) -> Made? {
        guard let clean = TagChoice.cleanName(typed) else { return nil }
        let name = TagNames.typed(clean, selectedName: selectedName)
        let saved = TagNames.shown(tags, selectedName: selectedName).first {
            !$0.deleted && $0.name != Tag.archivedName && $0.name.lowercased() == name.lowercased()
        }
        if let saved { return Made(id: saved.id, tag: nil) }
        let tag = Tag(id: newId(), updatedAt: 0, name: name)
        return Made(id: tag.id, tag: tag)
    }

    /// Saves the tag `typed` makes, if any, and sets it as the swipe tag, in one transaction;
    /// returns whether it was set. Disk work: run it through `Storage`.
    @discardableResult
    public static func add(_ parts: Storage.Parts, _ typed: String, selectedName: String, newId: () -> String = RecordId.random) throws
        -> Bool
    {
        try parts.inTransaction {
            guard let made = made(try parts.tags.all(), typed, selectedName: selectedName, newId: newId) else { return false }
            if let tag = made.tag { try parts.tags.save(tag) }
            try SettingsPage.change(parts) { settings in
                var next = settings
                next.swipeTagId = made.id
                return next
            }
            return true
        }
    }
}
