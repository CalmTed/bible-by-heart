import Foundation

/// The tags the passage editor puts on its passage: the saved tags `chosenIds` and the tags
/// `newNames` typed in the editor, which become tags only once the passage is saved, so a passage
/// left unsaved leaves no tag behind. `archive` is the archive put on (true) or taken off (false)
/// by the person; nil leaves it as `chosenIds` hold it.
public struct TagChoice: Hashable, Sendable {
    /// The longest tag name, in UTF-16 units, as Android counts it.
    public static let maxName = 20

    public var chosenIds: [String]
    public var newNames: [String]
    public var archive: Bool?

    public init(chosenIds: [String] = [], newNames: [String] = [], archive: Bool? = nil) {
        self.chosenIds = chosenIds
        self.newNames = newNames
        self.archive = archive
    }

    /// One chip of the editor's tags: a saved tag by `id`, or a new one with none yet.
    public struct Offered: Hashable, Sendable {
        public let id: String?
        public let name: String
        public let chosen: Bool

        public init(id: String?, name: String, chosen: Bool) {
            self.id = id
            self.name = name
            self.chosen = chosen
        }
    }

    /// Whether the passage is archived as chosen: `archive`, else whether `chosenIds` hold an
    /// archive tag among `tags`.
    public func archived(_ tags: [Tag]) -> Bool {
        archive ?? chosenIds.contains { id in tags.contains { $0.id == id && $0.name == Tag.archivedName } }
    }

    /// The passage archived, or taken out of the archive when not `on`; no change at all when
    /// `chosenIds` already hold it so.
    public func archivedAs(_ on: Bool, _ tags: [Tag]) -> TagChoice {
        var cleared = self
        cleared.archive = nil
        if cleared.archived(tags) == on { return cleared }
        cleared.archive = on
        return cleared
    }

    /// The saved tag `id` put on the passage, or taken off when it was on.
    public func switched(_ id: String) -> TagChoice {
        var choice = self
        if let at = chosenIds.firstIndex(of: id) { choice.chosenIds.remove(at: at) } else { choice.chosenIds.append(id) }
        return choice
    }

    /// The new tag `name` taken off again; it was never saved, so it is gone.
    public func dropped(_ name: String) -> TagChoice {
        var choice = self
        if let at = newNames.firstIndex(of: name) { choice.newNames.remove(at: at) }
        return choice
    }

    /// The tag typed as `typed` put on the passage: trimmed and cut to `maxName`; a saved tag of
    /// that name, in any case, is chosen instead of making a second one. A blank name or the
    /// archive's changes nothing: archiving is not a tag the person picks.
    public func typed(_ typed: String, _ tags: [Tag]) -> TagChoice {
        guard let name = Self.cleanName(typed) else { return self }
        var choice = self
        if let saved = Self.offerable(tags).first(where: { Self.same($0.name, name) }) {
            if !chosenIds.contains(saved.id) { choice.chosenIds.append(saved.id) }
        } else if !newNames.contains(where: { Self.same($0, name) }) {
            choice.newNames.append(name)
        }
        return choice
    }

    /// The chips for `tags`: every saved tag in the order it was made, then the new ones, so a
    /// chip stays where it is when it is tapped. A chosen tag that is no longer saved is left out.
    public func offered(_ tags: [Tag]) -> [Offered] {
        Self.offerable(tags).map { Offered(id: $0.id, name: $0.name, chosen: chosenIds.contains($0.id)) }
            + newNames.map { Offered(id: nil, name: $0, chosen: true) }
    }

    /// The ids of the tags to put on the passage, the new ones saved now, as part of saving the
    /// passage. A tag of the same name made meanwhile is taken instead of a second one; the
    /// archive is put on or taken off as `archive` says. A name is matched as `TagNames` shows
    /// it, the built-in tag named `selectedName`. Disk work: run it through `Storage`, inside the
    /// passage's transaction.
    public func save(_ parts: Storage.Parts, selectedName: String, newId: () -> String = RecordId.random) throws -> [String] {
        let tags = TagNames.shown(try parts.tags.all(), selectedName: selectedName)
        let kept = chosenIds.filter { id in tags.contains { $0.id == id } }
        let made = try newNames.map { TagNames.typed($0, selectedName: selectedName) }.map { name in
            if let found = tags.first(where: { Self.same($0.name, name) && $0.name != Tag.archivedName }) { return found.id }
            return try parts.tags.save(Tag(id: newId(), updatedAt: 0, name: name)).id
        }
        let archived = try archive.map { try Self.archived(parts, kept, on: $0, newId: newId) } ?? kept
        var seen = Set<String>()
        return (archived + made).filter { seen.insert($0).inserted }
    }

    /// The name a typed tag gets: trimmed and cut to `maxName`; nil when that leaves nothing or
    /// the archive's name, as the archive is not a tag the person names.
    public static func cleanName(_ typed: String) -> String? {
        let units = Utf16.units(typed.trimmingCharacters(in: .whitespacesAndNewlines))
        // The cut never splits a character made of two UTF-16 units.
        let end = units.count > maxName && UTF16.isLeadSurrogate(units[maxName - 1]) ? maxName - 1 : maxName
        let name = Utf16.string(units.prefix(end)).trimmingCharacters(in: .whitespacesAndNewlines)
        return name.isEmpty || same(name, Tag.archivedName) ? nil : name
    }

    /// `tagIds` with the archive tag put on, made when there is none, or with every archive tag
    /// taken off when not `on`, as two phones may each have made one. Disk work: run it through
    /// `Storage`, inside the passage's transaction.
    public static func archived(
        _ parts: Storage.Parts, _ tagIds: [String], on: Bool, newId: () -> String = RecordId.random
    ) throws -> [String] {
        let archives = Set(try parts.tags.all().filter { $0.name == Tag.archivedName }.map(\.id))
        if !on { return tagIds.filter { !archives.contains($0) } }
        if tagIds.contains(where: archives.contains) { return tagIds }
        let archive =
            try parts.tags.all().first { $0.name == Tag.archivedName }?.id
            ?? parts.tags.save(Tag(id: newId(), updatedAt: 0, name: Tag.archivedName)).id
        return tagIds + [archive]
    }

    /// The tags a person picks from: every saved one but the archive.
    private static func offerable(_ tags: [Tag]) -> [Tag] { tags.filter { !$0.deleted && $0.name != Tag.archivedName } }

    /// Whether two tag names are the same in any case.
    private static func same(_ first: String, _ second: String) -> Bool { first.lowercased() == second.lowercased() }
}

extension TagChoice {
    private static let tagIdsKey = "tagIds"
    private static let newTagsKey = "newTags"
    private static let archiveKey = "archive"

    /// Writes the choice into a screen's saved `state`, as `read` reads it back.
    public func write(into state: inout JsonObject) {
        state[Self.tagIdsKey] = .array(chosenIds.map(JsonValue.string))
        state[Self.newTagsKey] = .array(newNames.map(JsonValue.string))
        state[Self.archiveKey] = archive.map(JsonValue.boolean)
    }

    /// The choice `write` wrote into `state`; nothing chosen where it wrote nothing.
    public static func read(_ state: JsonObject) -> TagChoice {
        var archive: Bool?
        if case .boolean(let on)? = state[archiveKey] { archive = on }
        return TagChoice(chosenIds: strings(state[tagIdsKey]), newNames: strings(state[newTagsKey]), archive: archive)
    }

    private static func strings(_ value: JsonValue?) -> [String] {
        guard case .array(let items)? = value else { return [] }
        return items.compactMap { item in
            if case .string(let text) = item { return text }
            return nil
        }
    }
}
