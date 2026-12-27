/// Two records that are one thing become one: tags of one shown name, the built-in train modes,
/// and passages of one translation, address and text, unless archived. The one the account had
/// first stays (of two it had, the smaller id), so every phone keeps the same one; the other is
/// deleted with a note of where it went, so its tests count there (`home`). A passage that stays
/// takes the tags of both, the higher level and the earlier dates. Every reference then points where
/// its record went: a passage's tags, a mode's tags, the swipe tag and the chosen mode.
public enum SyncTwins {
    /// `records` with their twins joined; `synced`: the records the account has. Returns those that changed.
    public static func join(_ records: [SyncRecord], synced: Set<SyncKey>, now: Int64) -> [SyncRecord] {
        var order: [SyncKey] = []
        var all: [SyncKey: SyncRecord] = [:]
        for record in records {
            if all[record.key] == nil { order.append(record.key) }
            all[record.key] = record
        }
        unlooped(&all, order)
        for group in twins(order.compactMap { all[$0] }) {
            guard let keeper = group.min(by: { keeps($0, over: $1, synced) }) else { continue }
            let others = group.filter { $0.key != keeper.key }
            all[keeper.key] = keeper.part == .passages ? passageOfBoth(keeper, others) : keeper
            for other in others { all[other.key] = other.with(SyncRecord.goneMember, goneInto(keeper.id, now)) }
        }
        for key in order {
            if let record = all[key] { all[key] = pointed(record, all) }
        }
        var before: [SyncKey: SyncRecord] = [:]
        for record in records { before[record.key] = record }
        return order.compactMap { key in
            guard let record = all[key], let old = before[key], !old.sameContent(record) else { return nil }
            return record.withUpdatedAt(max(now, old.updatedAt + 1))
        }
    }

    /// The id of the record that `key`'s became, following each join; its own id when it stayed.
    public static func home(_ key: SyncKey, _ records: [SyncKey: SyncRecord]) -> String {
        home(key.id) { records[SyncKey(part: key.part, id: $0)]?.into }
    }

    /// The id of the record that `id`'s became, following each join `into` names; its own id when it
    /// stayed. A loop of joins ends where it would come back.
    public static func home(_ id: String, into: (String) -> String?) -> String {
        var at = id
        var seen: Set<String> = [at]
        while let next = into(at) {
            if !seen.insert(next).inserted { return at }
            at = next
        }
        return at
    }

    /// The account's first, then the smaller id.
    private static func keeps(_ a: SyncRecord, over b: SyncRecord, _ synced: Set<SyncKey>) -> Bool {
        let aSynced = synced.contains(a.key)
        if aSynced != synced.contains(b.key) { return aSynced }
        return Array(a.id.utf16).lexicographicallyPrecedes(Array(b.id.utf16))
    }

    /// Records joined into each other in a loop, as when phones apart joined them both ways: the one
    /// of the smallest id comes back, so the others' tests count somewhere and the twins are joined anew.
    private static func unlooped(_ all: inout [SyncKey: SyncRecord], _ order: [SyncKey]) {
        for key in order {
            guard let record = all[key] else { continue }
            var chain = [record.id]
            var into = record.into
            while let next = into, !chain.contains(next) {
                chain.append(next)
                into = all[SyncKey(part: record.part, id: next)]?.into
            }
            guard let looped = into, let start = chain.firstIndex(of: looped) else { continue }
            let first = chain[start...].min { Array($0.utf16).lexicographicallyPrecedes(Array($1.utf16)) } ?? looped
            let back = SyncKey(part: record.part, id: first)
            if let gone = all[back] { all[back] = gone.with(SyncRecord.goneMember, .null) }
        }
    }

    /// Live records of one kind and name; an archived passage is the person's past, never a twin.
    private static func twins(_ records: [SyncRecord]) -> [[SyncRecord]] {
        let archive = Set(
            records.filter { $0.part == .tags && $0.json["name"] == .string(Tag.archivedName) }.map(\.id))
        var keys: [String] = []
        var groups: [String: [SyncRecord]] = [:]
        for record in records where !record.gone && !(record.ids("tagIds") ?? []).contains(where: archive.contains) {
            guard let key = twinKey(record) else { continue }
            let grouped = "\(record.part.rawValue)\n\(key)"
            if groups[grouped] == nil { keys.append(grouped) }
            groups[grouped, default: []].append(record)
        }
        return keys.compactMap { groups[$0] }.filter { $0.count > 1 }
    }

    private static func twinKey(_ record: SyncRecord) -> String? {
        switch record.part {
        case .tags:
            guard case .string(let name) = record.json["name"] else { return nil }
            return TagNames.matchKey(name)
        case .passages:
            guard case .object(let words) = record.json["words"] else { return nil }
            return ["translationId", "address", "text"].map { canonical(words[$0] ?? .null) }.joined(separator: "\n")
        case .trainModes:
            return record.json["builtIn"] == .boolean(true) ? "built-in" : nil
        case .settings, .history:
            return nil
        }
    }

    private static func passageOfBoth(_ keeper: SyncRecord, _ others: [SyncRecord]) -> SyncRecord {
        let both = [keeper] + others
        var tagIds: [String] = []
        for id in both.flatMap({ $0.ids("tagIds") ?? [] }) where !tagIds.contains(id) { tagIds.append(id) }
        let createdAt = both.compactMap { record -> Int64? in
            if case .integer(let time) = record.json["createdAt"] { return time }
            return nil
        }.min()
        let levels = both.compactMap { record -> JsonObject? in
            if case .object(let levels) = record.json["levels"] { return levels }
            return nil
        }
        var joined = keeper.with("tagIds", .array(tagIds.map(JsonValue.string)))
        if let createdAt { joined = joined.with("createdAt", .integer(createdAt)) }
        if levels.count == both.count { joined = joined.with("levels", .object(higherLevels(levels))) }
        return joined
    }

    private static func higherLevels(_ levels: [JsonObject]) -> JsonObject {
        func number(_ levels: JsonObject, _ name: String) -> Int64 {
            if case .integer(let value) = levels[name] { return value }
            return 0
        }
        let level = levels.map { number($0, "level") }.max() ?? 0
        let maxLevel = levels.map { number($0, "maxLevel") }.max() ?? 0
        let upAvailable = level < maxLevel && levels.contains { $0["levelUpAvailable"] == .boolean(true) }
        var reachedAt: [String: Int64] = [:]
        for one in levels {
            guard case .object(let reached) = one["reachedAt"] else { continue }
            for (number, at) in reached.members {
                guard case .integer(let time) = at else { continue }
                reachedAt[number] = min(time, reachedAt[number] ?? time)
            }
        }
        var joined = levels.first ?? JsonObject()
        joined["level"] = .integer(level)
        joined["maxLevel"] = .integer(maxLevel)
        joined["levelUpAvailable"] = .boolean(upAvailable)
        let sortedReached = reachedAt.keys.sorted { Array($0.utf16).lexicographicallyPrecedes(Array($1.utf16)) }
        joined["reachedAt"] = .object(JsonObject(sortedReached.map { ($0, JsonValue.integer(reachedAt[$0] ?? 0)) }))
        return joined
    }

    /// `record` with every id it holds pointing where that record went.
    private static func pointed(_ record: SyncRecord, _ all: [SyncKey: SyncRecord]) -> SyncRecord {
        func ids(_ member: String, _ part: SyncPart, _ record: SyncRecord) -> SyncRecord {
            guard let ids = record.ids(member) else { return record }
            var homes: [String] = []
            for id in ids {
                let home = home(SyncKey(part: part, id: id), all)
                if !homes.contains(home) { homes.append(home) }
            }
            return homes == ids ? record : record.with(member, .array(homes.map(JsonValue.string)))
        }
        func one(_ part: SyncPart, _ record: SyncRecord) -> SyncRecord {
            guard case .string(let id) = record.json["value"] else { return record }
            let home = home(SyncKey(part: part, id: id), all)
            return home == id ? record : record.with("value", .string(home))
        }
        switch record.part {
        case .passages:
            return ids("tagIds", .tags, record)
        case .trainModes:
            return ids("excludeTagIds", .tags, ids("includeTagIds", .tags, record))
        case .settings:
            switch record.id {
            case Settings.Key.swipeTagId.rawValue: return one(.tags, record)
            case Settings.Key.activeTrainModeId.rawValue: return one(.trainModes, record)
            default: return record
            }
        case .tags, .history:
            return record
        }
    }

    private static func goneInto(_ id: String, _ now: Int64) -> JsonValue {
        .object(JsonObject([("at", .integer(now)), ("into", .string(id))]))
    }

    /// A value as text with its objects' members in name order, so two equal values read alike.
    private static func canonical(_ value: JsonValue) -> String {
        switch value {
        case .null: return "null"
        case .boolean(let value): return value ? "true" : "false"
        case .integer(let value): return "\(value)"
        case .decimal(let value): return "\(value)"
        case .string(let value):
            return "\"" + value.replacingOccurrences(of: "\\", with: "\\\\").replacingOccurrences(of: "\"", with: "\\\"") + "\""
        case .array(let items): return "[" + items.map(canonical).joined(separator: ",") + "]"
        case .object(let object):
            let names = object.keys.sorted { Array($0.utf16).lexicographicallyPrecedes(Array($1.utf16)) }
            return "{" + names.map { canonical(.string($0)) + ":" + canonical(object[$0] ?? .null) }.joined(separator: ",") + "}"
        }
    }
}
