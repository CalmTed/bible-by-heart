/// What an editor changed, put on a record as it is stored now. A field the editor left as it opened
/// it keeps the stored value, which a sync may have brought meanwhile, so an editor opened before a
/// sync never undoes what the sync brought.
public enum Edited {
    /// The `edited` value when the editor changed it from `opened`, else the `stored` one.
    public static func value<V: Equatable>(_ opened: V, _ edited: V, _ stored: V) -> V { edited != opened ? edited : stored }

    /// The `stored` ids, without those the editor took off since `opened`, with those it put on.
    public static func ids(_ opened: [String], _ edited: [String], _ stored: [String]) -> [String] {
        let off = Set(opened).subtracting(edited)
        let on = edited.filter { !opened.contains($0) }
        var seen = Set<String>()
        return (stored.filter { !off.contains($0) } + on).filter { seen.insert($0).inserted }
    }
}
