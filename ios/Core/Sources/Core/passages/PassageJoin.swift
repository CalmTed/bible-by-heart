import Foundation

/// The one rule for joining two passages into one longer passage: it spans the verses of both,
/// with both texts in Bible order, the tags of both and the lower of their levels. The two go to
/// the archive and keep their own text and history, so nothing is lost: taking them out of the
/// archive undoes the join. Only passages of one translation whose verses follow one another can
/// be joined.
public enum PassageJoin {
    /// The passages the one with the id `first` can be joined with among `passages`: those that
    /// fit it, in the order `passages` has. An archived passage is out of the way: it is not
    /// offered, and nothing is offered to it.
    public static func choices(_ first: String, _ passages: [ListedPassage]) -> [ListedPassage] {
        guard let passage = passages.first(where: { $0.id == first && !$0.archived }) else { return [] }
        return passages.filter {
            !$0.archived && fit(passage.address, passage.translationId, $0.address, $0.translationId)
                && hasText(passage.translationId, passage.text) && hasText($0.translationId, $0.text)
        }
    }

    /// Whether two passages can be joined: the same translation, and one starts on the verse
    /// right after the other ends.
    private static func fit(_ address: Address, _ translationId: String?, _ otherAddress: Address, _ otherTranslationId: String?) -> Bool {
        translationId == otherTranslationId && address.isNext(to: otherAddress, Numbering.of(translationId))
    }

    /// Whether a passage has the text a join needs: the ESV's is fetched for the new address instead.
    private static func hasText(_ translationId: String?, _ text: String) -> Bool {
        translationId == TranslationText.esv || !text.allSatisfy(\.isWhitespace)
    }

    /// The passage `first` and `other` make, with the id `id`, made at `now`; its tags leave out
    /// `archiveTagIds`.
    public static func joined(_ first: Passage, _ other: Passage, archiveTagIds: Set<String>, id: String, now: Int64) throws(InvalidValue)
        -> Passage
    {
        let (before, after) = first.address <= other.address ? (first, other) : (other, first)
        let level = min(first.level, other.level)
        let maxLevel = min(first.maxLevel, other.maxLevel)
        var reached: [PassageLevel: Int64] = [:]
        for level in PassageLevel.allCases where level <= maxLevel {
            if let time = [first.levelReachedAt[level], other.levelReachedAt[level]].compactMap({ $0 }).max() { reached[level] = time }
        }
        var seen = Set<String>()
        let tagIds = (first.tagIds + other.tagIds).filter { seen.insert($0).inserted && !archiveTagIds.contains($0) }
        let repeats = [first.repeatEveryDays, other.repeatEveryDays].compactMap { $0 }
        return try Passage(
            id: id,
            updatedAt: 0,
            createdAt: now,
            translationId: first.translationId,
            address: first.address.span(with: other.address),
            // An ESV passage keeps no text of its own: the new address's is fetched.
            text: first.translationId == TranslationText.esv ? "" : "\(trimmed(before.text)) \(trimmed(after.text))",
            tagIds: tagIds,
            level: level,
            maxLevel: maxLevel,
            // A level earned and waiting still waits; one the person stepped below by hand does not.
            levelUpAvailable: level < maxLevel && [first, other].filter { $0.level == level }.allSatisfy(\.levelUpAvailable),
            levelReachedAt: reached,
            repeatEveryDays: repeats.min(),
            repeatReminderOn: first.repeatReminderOn || other.repeatReminderOn,
            collapsed: first.collapsed
        )
    }

    /// The ids of the tags `tags` holds that put a passage in the archive.
    public static func archiveTagIds(_ tags: [Tag]) -> Set<String> { Set(tags.filter { $0.name == Tag.archivedName }.map(\.id)) }

    /// Joins the passages `firstId` and `otherId` as `joined` says at `now` and archives both as
    /// `TagChoice.archived` does, whole or not at all; returns the new passage as stored, or nil
    /// when either is gone or archived, or they do not fit. Disk work: run it through `Storage`.
    @discardableResult
    public static func join(
        _ parts: Storage.Parts, _ firstId: String, _ otherId: String, now: Int64, newId: () -> String = RecordId.random
    ) throws -> Passage? {
        try parts.inTransaction {
            guard let first = try parts.passages.get(firstId), let other = try parts.passages.get(otherId) else { return nil }
            let archives = archiveTagIds(try parts.tags.all())
            let both = [first, other]
            if both.contains(where: { passage in
                passage.tagIds.contains(where: archives.contains) || !hasText(passage.translationId, passage.text)
            }) {
                return nil
            }
            guard fit(first.address, first.translationId, other.address, other.translationId) else { return nil }
            let made = try parts.passages.save(try joined(first, other, archiveTagIds: archives, id: newId(), now: now))
            for passage in both {
                var archived = passage
                archived.tagIds = try TagChoice.archived(parts, passage.tagIds, on: true)
                try parts.passages.save(archived)
            }
            return made
        }
    }

    /// The longest start of a passage's text a join row shows.
    static let previewLength = 60

    /// The start of `text` a join row shows: its words on one line, whole words up to
    /// `previewLength` characters, then "…".
    public static func preview(_ text: String) -> String {
        let line = trimmed(text).split(whereSeparator: { $0.isWhitespace }).joined(separator: " ")
        let characters = Array(line)
        if characters.count <= previewLength { return line }
        let cut = characters[...previewLength].lastIndex(of: " ").flatMap { $0 > 0 ? $0 : nil } ?? previewLength
        var start = characters[..<cut]
        while let last = start.last, ",;:. ".contains(last) { start = start.dropLast() }
        return String(start) + "…"
    }

    /// `text` without the spaces at its ends, as Kotlin's `trim`.
    private static func trimmed(_ text: String) -> String { text.trimmingCharacters(in: .whitespacesAndNewlines) }
}
