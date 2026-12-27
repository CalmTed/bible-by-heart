/// The form a record is sent in, and back. What stays on the phone is left out: whether a passage's
/// card is open, every ESV text (typed by hand too), and the settings in `phoneSettings`. A deleted
/// passage keeps its address and loses its text. A member this app does not know, which a newer app
/// added, is taken over from the synced copy, so it is passed on.
public enum SyncForm {
    /// Settings that belong to one phone and are never sent.
    public static let phoneSettings: Set<Settings.Key> = [.reminders, .haptics, .passageListOrder, .passageListFilter, .developerMode]

    public static func tag(_ tag: Tag, copy: SyncRecord?) -> SyncRecord {
        record(
            .tags, tag.id, tag.updatedAt, gone(tag.deleted, tag.joinedInto, tag.updatedAt, copy), copy,
            [("name", .string(tag.name))]
        )
    }

    public static func tag(_ record: SyncRecord) throws(StoredDataError) -> Tag {
        Tag(
            id: record.id, updatedAt: record.updatedAt, deleted: record.gone, joinedInto: record.into,
            name: try record.json.required("name").asString())
    }

    public static func passage(_ passage: Passage, copy: SyncRecord?) -> SyncRecord {
        var words = JsonObject([("translationId", JsonValue.of(passage.translationId)), ("address", address(passage.address))])
        let kept = !passage.deleted || passage.joinedInto != nil
        if kept && passage.translationId != TranslationText.esv { words["text"] = .string(passage.text) }
        let reachedAt = passage.levelReachedAt.sorted { $0.key.rawValue < $1.key.rawValue }.map {
            ("\($0.key.rawValue)", JsonValue.integer($0.value))
        }
        let levels = JsonObject([
            ("level", .integer(Int64(passage.level.rawValue))),
            ("maxLevel", .integer(Int64(passage.maxLevel.rawValue))),
            ("levelUpAvailable", .boolean(passage.levelUpAvailable)),
            ("reachedAt", .object(JsonObject(reachedAt))),
        ])
        let repeatEvery: JsonValue = passage.repeatEveryDays.map { .integer(Int64($0)) } ?? .null
        let repeating = JsonObject([("everyDays", repeatEvery), ("reminderOn", .boolean(passage.repeatReminderOn))])
        return record(
            .passages, passage.id, passage.updatedAt, gone(passage.deleted, passage.joinedInto, passage.updatedAt, copy), copy,
            [
                ("createdAt", .integer(passage.createdAt)),
                ("words", .object(words)),
                ("tagIds", .array(passage.tagIds.map(JsonValue.string))),
                ("levels", .object(levels)),
                ("repeat", .object(repeating)),
            ]
        )
    }

    /// `record` as the phone keeps it; `mine` is the phone's own copy of it, whose open card and
    /// ESV text typed by hand stay while its address stays.
    public static func passage(_ record: SyncRecord, mine: Passage?) throws(StoredDataError) -> Passage {
        let json = record.json
        let words = try json.required("words").asObject()
        let translationId = try words.required("translationId").asStringOrNil()
        let address = try Self.address(try words.required("address"))
        let levels = try json.required("levels").asObject()
        let repeating = try json.required("repeat").asObject()
        let ownText = mine.map { $0.ownText && translationId == TranslationText.esv && $0.address == address } ?? false
        let text: String
        if ownText, let mine {
            text = mine.text
        } else if translationId == TranslationText.esv {
            text = ""
        } else {
            text = try words["text"]?.asString() ?? ""
        }
        var reachedAt: [PassageLevel: Int64] = [:]
        for (number, at) in try levels.required("reachedAt").asObject().members {
            if let level = PassageLevel.of(Int(number) ?? 0) { reachedAt[level] = try at.asInt64() }
        }
        let everyDays = try repeating.required("everyDays")
        do {
            return try Passage(
                id: record.id,
                updatedAt: record.updatedAt,
                deleted: record.gone,
                joinedInto: record.into,
                createdAt: try json.required("createdAt").asInt64(),
                translationId: translationId,
                address: address,
                text: text,
                tagIds: try json.required("tagIds").asArray().map { (id) throws(StoredDataError) in try id.asString() },
                level: try level(try levels.required("level")),
                maxLevel: try level(try levels.required("maxLevel")),
                levelUpAvailable: try levels.required("levelUpAvailable").asBoolean(),
                levelReachedAt: reachedAt,
                repeatEveryDays: everyDays == .null ? nil : try everyDays.asInt(),
                repeatReminderOn: try repeating.required("reminderOn").asBoolean(),
                collapsed: mine?.collapsed ?? false,
                ownText: ownText
            )
        } catch let error as InvalidValue {
            throw StoredDataError("passages \(record.id): \(error)")
        } catch let error as StoredDataError {
            throw error
        } catch {
            throw StoredDataError("passages \(record.id): \(error)")
        }
    }

    public static func trainMode(_ mode: TrainMode, copy: SyncRecord?) -> SyncRecord {
        record(
            .trainModes, mode.id, mode.updatedAt, gone(mode.deleted, mode.joinedInto, mode.updatedAt, copy), copy,
            [
                ("name", .string(mode.name)),
                ("builtIn", .boolean(mode.builtIn)),
                ("enabled", .boolean(mode.enabled)),
                ("sessionLength", mode.sessionLength.map { .integer(Int64($0)) } ?? .null),
                ("translationId", JsonValue.of(mode.translationId)),
                ("includeTagIds", .array(mode.includeTagIds.map(JsonValue.string))),
                ("excludeTagIds", .array(mode.excludeTagIds.map(JsonValue.string))),
                ("testAsLevel", mode.testAsLevel.map { .integer(Int64($0.rawValue)) } ?? .null),
                ("order", .string(mode.order.code)),
            ]
        )
    }

    public static func trainMode(_ record: SyncRecord) throws(StoredDataError) -> TrainMode {
        let json = record.json
        let sessionLength = try json.required("sessionLength")
        let testAsLevel = try json.required("testAsLevel")
        let order = try json.required("order").asString()
        return TrainMode(
            id: record.id,
            updatedAt: record.updatedAt,
            deleted: record.gone,
            joinedInto: record.into,
            name: try json.required("name").asString(),
            builtIn: try json.required("builtIn").asBoolean(),
            enabled: try json.required("enabled").asBoolean(),
            sessionLength: sessionLength == .null ? nil : try sessionLength.asInt(),
            translationId: try json.required("translationId").asStringOrNil(),
            includeTagIds: try json.required("includeTagIds").asArray().map { (id) throws(StoredDataError) in try id.asString() },
            excludeTagIds: try json.required("excludeTagIds").asArray().map { (id) throws(StoredDataError) in try id.asString() },
            testAsLevel: testAsLevel == .null ? nil : try level(testAsLevel),
            order: try stored(PassageOrder.of(order), "order \(order)")
        )
    }

    /// One setting as it is stored, its `value` the stored JSON; nil for one that stays on the phone.
    public static func setting(_ code: String, value: JsonValue, updatedAt: Int64, copy: SyncRecord?) -> SyncRecord? {
        if let key = Settings.Key.of(code), phoneSettings.contains(key) { return nil }
        return record(.settings, code, updatedAt, .null, copy, [("value", value)])
    }

    /// A setting's value as it is stored; nil for one that stays on the phone or was deleted.
    public static func settingValue(_ record: SyncRecord) -> JsonValue? {
        if record.gone { return nil }
        if let key = Settings.Key.of(record.id), phoneSettings.contains(key) { return nil }
        return record.json["value"]
    }

    public static func test(_ entry: HistoryEntry) -> SyncRecord {
        let members = JsonObject([
            ("id", .string(entry.id)),
            ("createdAt", .integer(entry.createdAt)),
            ("passageId", .string(entry.passageId)),
            ("sessionId", .string(entry.sessionId)),
            ("level", .integer(Int64(entry.level.rawValue))),
            ("tries", decoded(HistoryJson.tries(entry.tries))),
            ("question", decoded(HistoryJson.question(entry.question))),
            ("errorCount", .integer(Int64(entry.errorCount))),
            ("errorKinds", decoded(HistoryJson.errorKinds(entry.errorKinds))),
            ("wrongAddresses", decoded(HistoryJson.addresses(entry.wrongAddresses))),
            ("wrongPassageIds", decoded(HistoryJson.ids(entry.wrongPassageIds))),
            ("wrongWords", decoded(HistoryJson.wrongWords(entry.wrongWords))),
        ])
        return SyncRecord(part: .history, json: members, id: entry.id)
    }

    public static func test(_ record: SyncRecord) throws(StoredDataError) -> HistoryEntry {
        let json = record.json
        func text(_ member: String) throws(StoredDataError) -> String {
            do {
                return try Json.encode(try json.required(member))
            } catch let error as StoredDataError {
                throw error
            } catch {
                throw StoredDataError("\(member) of test \(record.id): \(error)")
            }
        }
        let level = try json.required("level").asInt()
        return HistoryEntry(
            id: record.id,
            createdAt: try json.required("createdAt").asInt64(),
            sessionId: try json.required("sessionId").asString(),
            passageId: try json.required("passageId").asString(),
            level: try stored(TestLevel.of(level), "test level \(level)"),
            tries: try HistoryJson.tries(try text("tries")),
            question: try HistoryJson.question(try text("question")),
            errorCount: try json.required("errorCount").asInt(),
            errorKinds: try HistoryJson.errorKinds(try text("errorKinds")),
            wrongAddresses: try HistoryJson.addresses(try text("wrongAddresses")),
            wrongPassageIds: try HistoryJson.ids(try text("wrongPassageIds")),
            wrongWords: try HistoryJson.wrongWords(try text("wrongWords"))
        )
    }

    /// `record` as it may be sent: a deleted passage without its text. One joined into its twin keeps
    /// it, as the twin holds the same text, so it can come back whole when a loop of joins is undone.
    /// Whether this app can keep `record` as it is. A value only a newer app knows (an appearance, an
    /// order, a level) it cannot: such a record waits as its synced copy, neither written on the phone
    /// nor sent over by the phone's older one, until an update of the app reads it.
    public static func readable(_ record: SyncRecord) -> Bool {
        switch record.part {
        case .tags: return (try? tag(record)) != nil
        case .passages: return (try? passage(record, mine: nil)) != nil
        case .trainModes: return (try? trainMode(record)) != nil
        case .settings: return settingValue(record).map { SettingsStore.readable(record.id, $0) } ?? true
        case .history: return (try? test(record)) != nil
        }
    }

    public static func tidy(_ record: SyncRecord) -> SyncRecord {
        guard record.part == .passages, record.gone, record.into == nil,
            case .object(var words) = record.json["words"], words["text"] != nil
        else { return record }
        words["text"] = nil
        return record.with("words", .object(words))
    }

    /// The members of a record in their order, after the members a newer app added to its copy.
    private static func record(
        _ part: SyncPart,
        _ id: String,
        _ updatedAt: Int64,
        _ gone: JsonValue,
        _ copy: SyncRecord?,
        _ fields: [(String, JsonValue)]
    ) -> SyncRecord {
        var members = JsonObject([("id", .string(id)), (SyncRecord.updatedAtMember, .integer(updatedAt)), (SyncRecord.goneMember, gone)])
        for (name, value) in fields { members[name] = value }
        for (name, value) in copy?.json.members ?? [] where members[name] == nil { members[name] = value }
        return SyncRecord(part: part, json: members, id: id)
    }

    /// A deletion, with the record it was joined into; the copy's when it says the same.
    private static func gone(_ deleted: Bool, _ into: String?, _ updatedAt: Int64, _ copy: SyncRecord?) -> JsonValue {
        guard deleted else { return .null }
        if let copy, copy.gone, copy.into == into { return copy.json[SyncRecord.goneMember] ?? .null }
        var gone = JsonObject([("at", .integer(updatedAt))])
        if let into { gone["into"] = .string(into) }
        return .object(gone)
    }

    /// A passage's address as the contract writes it, the old app's names, with both ends null for
    /// a single verse; the phone stores it in shorter names.
    public static func address(_ address: Address) -> JsonValue {
        .object(
            JsonObject([
                ("bookIndex", .integer(Int64(address.book))),
                ("startChapterNum", .integer(Int64(address.startChapter))),
                ("startVerseNum", .integer(Int64(address.startVerse))),
                ("endChapterNum", address.endChapter.map { .integer(Int64($0)) } ?? .null),
                ("endVerseNum", address.endVerse.map { .integer(Int64($0)) } ?? .null),
            ]))
    }

    private static func address(_ value: JsonValue) throws(StoredDataError) -> Address {
        let members = try value.asObject()
        func end(_ name: String) throws(StoredDataError) -> Int? {
            guard let end = members[name], end != .null else { return nil }
            return try end.asInt()
        }
        let book = try members.required("bookIndex").asInt()
        let startChapter = try members.required("startChapterNum").asInt()
        let startVerse = try members.required("startVerseNum").asInt()
        let endChapter = try end("endChapterNum")
        let endVerse = try end("endVerseNum")
        do {
            return try Address(book: book, startChapter: startChapter, startVerse: startVerse, endChapter: endChapter, endVerse: endVerse)
        } catch {
            throw StoredDataError("not an address: \(value) (\(error))")
        }
    }

    private static func level(_ value: JsonValue) throws(StoredDataError) -> PassageLevel {
        let number = try value.asInt()
        return try stored(PassageLevel.of(number), "level \(number)")
    }

    /// History's lists hold no decimal, so their text always reads back.
    private static func decoded(_ text: String) -> JsonValue {
        do {
            return try Json.decode(text)
        } catch {
            preconditionFailure("history's own JSON reads back: \(error)")
        }
    }
}
