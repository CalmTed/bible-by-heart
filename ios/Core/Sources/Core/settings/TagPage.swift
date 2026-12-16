/// The tags settings lists: each live tag (`LiveTags`), by name, with how many passages carry it.
/// The archive is not listed.
public struct TagsPage: Hashable, Sendable {
    public let tags: [Line]

    public struct Line: Hashable, Sendable {
        public let id: String
        public let name: String
        public let passages: Int

        public init(id: String, name: String, passages: Int) {
            self.id = id
            self.name = name
            self.passages = passages
        }
    }

    /// The page for `tags` and `passages`; pure, so it is tested without a database.
    public static func of(_ tags: [Tag], _ passages: [Passage]) -> TagsPage {
        let listed = tags.filter { !$0.deleted && $0.name.lowercased() != Tag.archivedName.lowercased() }
        let sorted = PassageList.stable(listed) { $0.name.lowercased() < $1.name.lowercased() }
        return TagsPage(
            tags: sorted.map { tag in
                Line(id: tag.id, name: tag.name, passages: passages.filter { !$0.deleted && $0.tagIds.contains(tag.id) }.count)
            })
    }

    /// Reads the page. Disk work: run it through `Storage`.
    public static func load(_ parts: Storage.Parts, selectedName: String) throws -> TagsPage {
        of(try LiveTags.of(parts, selectedName: selectedName), try parts.passages.all())
    }
}
