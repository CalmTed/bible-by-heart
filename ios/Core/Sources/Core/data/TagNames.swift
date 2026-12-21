/// The one rule for the name a tag shows: its stored name, except the built-in «Selected» tag,
/// which shows in the interface's language (`selectedName`) until it is renamed. It is known by
/// the name it was made with, in either interface language. Every place that reads tags for a
/// screen, or matches a typed name to a tag, goes through here.
public enum TagNames {
    /// The names the built-in tag is made with, in every interface language; never changed,
    /// stored tags carry them.
    private static let madeNames: Set<String> = ["Selected", "Обрані"]

    /// `tag` as screens show it.
    public static func shown(_ tag: Tag, selectedName: String) -> Tag {
        guard madeNames.contains(tag.name), tag.name != selectedName else { return tag }
        var renamed = tag
        renamed.name = selectedName
        return renamed
    }

    /// `tags` as screens show them.
    public static func shown(_ tags: [Tag], selectedName: String) -> [Tag] {
        tags.map { shown($0, selectedName: selectedName) }
    }

    /// A typed tag `name` as it is matched and saved: the built-in tag's name in any language is
    /// its name now.
    public static func typed(_ name: String, selectedName: String) -> String {
        madeNames.contains { $0.lowercased() == name.lowercased() } ? selectedName : name
    }

    /// What two tags of one shown name share, as a typed name is matched: case aside, the built-in
    /// tag one name in any language.
    public static func matchKey(_ name: String) -> String {
        typed(name, selectedName: "Selected").lowercased()
    }
}
