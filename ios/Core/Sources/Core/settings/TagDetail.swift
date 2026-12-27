/// One tag's screen: its passages, the tagged ones first, each with whether it carries the tag,
/// and the train modes that include or leave out the tag, so the person sees where it is used.
public struct TagDetail: Hashable, Sendable {
    public let tag: Tag
    public let passages: [Line]
    public let modes: [ModeUse]

    public struct Line: Hashable, Sendable {
        public let id: String
        public let address: Address
        public let translationId: String?
        public let tagged: Bool
    }

    /// A train mode `id` named `name` that uses the tag: it `include`s the tag, or leaves it out.
    public struct ModeUse: Hashable, Sendable {
        public let id: String
        public let name: String
        public let include: Bool

        public init(id: String, name: String, include: Bool) {
            self.id = id
            self.name = name
            self.include = include
        }
    }

    /// The screen's content for `tag`; pure, so it is tested without a database.
    public static func of(_ tag: Tag, _ passages: [Passage], _ modes: [TrainMode]) -> TagDetail {
        let lines = passages.filter { !$0.deleted }
            .map { Line(id: $0.id, address: $0.address, translationId: $0.translationId, tagged: $0.tagIds.contains(tag.id)) }
        let sorted = PassageList.stable(lines) { a, b in
            if a.tagged != b.tagged { return a.tagged }
            let x = a.address
            let y = b.address
            return (x.book, x.startChapter, x.startVerse) < (y.book, y.startChapter, y.startVerse)
        }
        return TagDetail(
            tag: tag,
            passages: sorted,
            modes: modes.filter { !$0.deleted && ($0.includeTagIds.contains(tag.id) || $0.excludeTagIds.contains(tag.id)) }
                .map { ModeUse(id: $0.id, name: $0.name, include: $0.includeTagIds.contains(tag.id)) }
        )
    }

    /// Reads the screen for the tag `id`, the built-in one named `selectedName`; nil when there
    /// is no such tag. Disk work: run it through `Storage`.
    public static func load(_ parts: Storage.Parts, _ id: String, selectedName: String) throws -> TagDetail? {
        guard let tag = try parts.tags.get(id) else { return nil }
        return of(TagNames.shown(tag, selectedName: selectedName), try parts.passages.all(), try parts.trainModes.all())
    }

    /// Puts the tag `tagId` on the passage `passageId` when `on`, or takes it off; returns whether
    /// the passage was there. Disk work: run it through `Storage`.
    @discardableResult
    public static func setTagged(_ parts: Storage.Parts, _ tagId: String, _ passageId: String, on: Bool) throws -> Bool {
        try parts.inTransaction {
            guard var passage = try parts.passages.get(passageId) else { return false }
            let ids =
                on
                ? (passage.tagIds.contains(tagId) ? passage.tagIds : passage.tagIds + [tagId])
                : passage.tagIds.filter { $0 != tagId }
            if ids != passage.tagIds {
                passage.tagIds = ids
                _ = try parts.passages.save(passage)
            }
            return true
        }
    }
}
