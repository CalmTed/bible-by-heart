/// Why a phone may have no synced copy of a record the account has.
public enum SyncStart: String, CaseIterable, Sendable {
    /// The phone syncs with this account for the first time.
    case firstSync = "FIRST_SYNC"
    /// A backup was restored on the phone: what it holds wins.
    case restoredBackup = "RESTORED_BACKUP"
    /// Anything else: the phone started over, or the record is new on both.
    case again = "AGAIN"

    /// How it is stored.
    public var code: String {
        switch self {
        case .firstSync: "first-sync"
        case .restoredBackup: "restored-backup"
        case .again: "again"
        }
    }
}

/// The one rule that joins a record changed on the phone with the account's: what only one side
/// changed since the synced copy stays, and where both changed one member, the later change wins,
/// member by member, never the whole record. A passage's tags are a set: a tag either side put on
/// or took off stays so. Deleted on both sides, the deletion that says where the record went stays.
/// With no synced copy: the account's settings at the first sync, the phone's own after a restored
/// backup, else the later record. "Later" is by the phones' own clocks; on the same time the
/// account's wins.
public enum SyncJoin {
    public static func join(base: SyncRecord?, mine: SyncRecord, theirs: SyncRecord, start: SyncStart) -> SyncRecord {
        let later = mine.updatedAt > theirs.updatedAt ? mine : theirs
        let joined: SyncRecord
        if let base {
            joined = byMember(base, mine, theirs, later)
        } else if start == .restoredBackup {
            joined = mine
        } else if start == .firstSync && mine.part == .settings {
            joined = theirs
        } else {
            joined = later
        }
        let tidy = SyncForm.tidy(joined)
        if tidy.sameContent(theirs) { return theirs }
        return tidy.withUpdatedAt(max(mine.updatedAt, theirs.updatedAt))
    }

    private static func byMember(_ base: SyncRecord, _ mine: SyncRecord, _ theirs: SyncRecord, _ later: SyncRecord) -> SyncRecord {
        var names: [String] = []
        for name in mine.json.keys + theirs.json.keys + base.json.keys where !names.contains(name) && name != SyncRecord.updatedAtMember {
            names.append(name)
        }
        return names.reduce(mine) { joined, name in
            joined.with(name, member(name, base, mine, theirs, later))
        }
    }

    private static func member(_ name: String, _ base: SyncRecord, _ mine: SyncRecord, _ theirs: SyncRecord, _ later: SyncRecord)
        -> JsonValue?
    {
        let m = mine.json[name]
        let t = theirs.json[name]
        let b = base.json[name]
        if mine.part == .passages && name == tagIdsMember, let ids = idSet(base.ids(name), mine.ids(name), theirs.ids(name)) {
            return ids
        }
        if name == SyncRecord.goneMember, case .object? = m, case .object? = t, !SyncRecord.same(m, t),
            (mine.into != nil) != (theirs.into != nil)
        {
            return mine.into != nil ? m : t
        }
        if SyncRecord.same(m, t) { return m }
        if SyncRecord.same(m, b) { return t }
        if SyncRecord.same(t, b) { return m }
        return later.json[name]
    }

    /// Mine without what the account took off, then what it put on.
    private static func idSet(_ base: [String]?, _ mine: [String]?, _ theirs: [String]?) -> JsonValue? {
        guard let base, let mine, let theirs else { return nil }
        let kept = mine.filter { theirs.contains($0) || !base.contains($0) }
        let added = theirs.filter { !mine.contains($0) && !base.contains($0) }
        var joined: [String] = []
        for id in kept + added where !joined.contains(id) { joined.append(id) }
        let ordered: [String]
        if Set(joined) == Set(theirs) {
            ordered = theirs
        } else if Set(joined) == Set(mine) {
            ordered = mine
        } else {
            ordered = joined
        }
        return .array(ordered.map(JsonValue.string))
    }

    private static let tagIdsMember = "tagIds"
}
