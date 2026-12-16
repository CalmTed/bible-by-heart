/// The one rule for which tags the app shows: a tag lives while a live passage carries it. The
/// swipe tag is the only other one, as it has to be there, even empty, for a swipe to put passages
/// on it. Every place that lists or offers tags (the passage editor, the swipe tag choice, the
/// tags page, the train mode editor) starts from these, so a tag no passage uses any longer is
/// gone from all of them at once. Such a tag stays stored, unseen, and is never deleted here: a
/// later sync must not lose a tag a passage on another phone still carries. Typing its name again
/// puts it back. The archive tag is among these when a passage carries it; each place leaves it
/// out itself.
public enum LiveTags {
    /// The live tags among `tags`, in their stored order.
    public static func of(_ tags: [Tag], passages: [Passage], swipeTagId: String?) -> [Tag] {
        var carried = Set<String>()
        for passage in passages where !passage.deleted { carried.formUnion(passage.tagIds) }
        return tags.filter { !$0.deleted && (carried.contains($0.id) || $0.id == swipeTagId) }
    }
}

extension LiveTags {
    /// `of` for what `parts` hold, named as `TagNames` shows them with the built-in tag's
    /// `selectedName`. Disk work: run it through `Storage`.
    public static func of(_ parts: Storage.Parts, selectedName: String) throws -> [Tag] {
        TagNames.shown(
            of(try parts.tags.all(), passages: try parts.passages.all(), swipeTagId: try parts.settings.read().swipeTagId),
            selectedName: selectedName
        )
    }
}
