/// The lists of a `HistoryEntry` as the JSON text each is stored in, the same text Android
/// writes. The member names are stored and synced, so they never change. Empty and absent parts
/// of a question are left out, so most questions stay a few bytes.
public enum HistoryJson {
    public static func tries(_ tries: [TestTry]) -> String {
        encodeList(tries) { .object(JsonObject([("startedAt", .integer($0.startedAt)), ("finishedAt", .integer($0.finishedAt))])) }
    }

    public static func tries(_ text: String) throws(StoredDataError) -> [TestTry] {
        try decodeList(text) { (item) throws(StoredDataError) in
            let member = try item.asObject()
            return TestTry(startedAt: try member.required("startedAt").asInt64(), finishedAt: try member.required("finishedAt").asInt64())
        }
    }

    public static func question(_ question: TestQuestion) -> String {
        var members = JsonObject()
        if !question.addressOptions.isEmpty {
            members["addressOptions"] = .array(question.addressOptions.map(address))
        }
        if !question.passageOptionIds.isEmpty {
            members["passageOptionIds"] = .array(question.passageOptionIds.map(JsonValue.string))
        }
        if !question.missingWords.isEmpty {
            members["missingWords"] = .array(question.missingWords.map { .integer(Int64($0)) })
        }
        if let showsAddress = question.showsAddress { members["showsAddress"] = .boolean(showsAddress) }
        if let sentences = question.sentences {
            members["sentences"] = .array([.integer(Int64(sentences.lowerBound)), .integer(Int64(sentences.upperBound))])
        }
        return encode(.object(members))
    }

    public static func question(_ text: String) throws(StoredDataError) -> TestQuestion {
        let members = try decode(text).asObject()
        var question = TestQuestion()
        if let options = members["addressOptions"] {
            question.addressOptions = try map(try options.asArray(), address)
        }
        if let ids = members["passageOptionIds"] {
            question.passageOptionIds = try map(try ids.asArray()) { (id) throws(StoredDataError) in try id.asString() }
        }
        if let words = members["missingWords"] {
            question.missingWords = try map(try words.asArray()) { (word) throws(StoredDataError) in try word.asInt() }
        }
        if let showsAddress = members["showsAddress"] { question.showsAddress = try showsAddress.asBoolean() }
        if let sentences = members["sentences"] {
            let range = try sentences.asArray()
            guard range.count == 2 else { throw StoredDataError("sentences are a first and a last: \(range)") }
            let first = try range[0].asInt()
            let last = try range[1].asInt()
            guard first <= last else { throw StoredDataError("sentences run backwards: \(range)") }
            question.sentences = first...last
        }
        return question
    }

    public static func errorKinds(_ kinds: [TestErrorKind]) -> String {
        encodeList(kinds) { .string($0.code) }
    }

    public static func errorKinds(_ text: String) throws(StoredDataError) -> [TestErrorKind] {
        try decodeList(text) { (item) throws(StoredDataError) in try stored(TestErrorKind.of(try item.asString()), "error kind \(item)") }
    }

    public static func addresses(_ addresses: [Address]) -> String { encodeList(addresses, address) }

    public static func addresses(_ text: String) throws(StoredDataError) -> [Address] { try decodeList(text, address) }

    public static func ids(_ ids: [String]) -> String { encodeList(ids, JsonValue.string) }

    public static func ids(_ text: String) throws(StoredDataError) -> [String] {
        try decodeList(text) { (item) throws(StoredDataError) in try item.asString() }
    }

    public static func wrongWords(_ words: [WrongWord]) -> String {
        encodeList(words) { .object(JsonObject([("index", .integer(Int64($0.index))), ("given", .string($0.given))])) }
    }

    public static func wrongWords(_ text: String) throws(StoredDataError) -> [WrongWord] {
        try decodeList(text) { (item) throws(StoredDataError) in
            let member = try item.asObject()
            return WrongWord(index: try member.required("index").asInt(), given: try member.required("given").asString())
        }
    }

    public static func address(_ address: Address) -> JsonValue {
        var members = JsonObject([
            ("book", .integer(Int64(address.book))),
            ("startChapter", .integer(Int64(address.startChapter))),
            ("startVerse", .integer(Int64(address.startVerse))),
        ])
        if let endChapter = address.endChapter { members["endChapter"] = .integer(Int64(endChapter)) }
        if let endVerse = address.endVerse { members["endVerse"] = .integer(Int64(endVerse)) }
        return .object(members)
    }

    public static func address(_ value: JsonValue) throws(StoredDataError) -> Address {
        let members = try value.asObject()
        let book = try members.required("book").asInt()
        let startChapter = try members.required("startChapter").asInt()
        let startVerse = try members.required("startVerse").asInt()
        let endChapter = try members["endChapter"].map { (end) throws(StoredDataError) in try end.asInt() }
        let endVerse = try members["endVerse"].map { (end) throws(StoredDataError) in try end.asInt() }
        do {
            return try Address(book: book, startChapter: startChapter, startVerse: startVerse, endChapter: endChapter, endVerse: endVerse)
        } catch {
            throw StoredDataError("not an address: \(value) (\(error))")
        }
    }

    private static func encodeList<T>(_ items: [T], _ item: (T) -> JsonValue) -> String {
        encode(.array(items.map(item)))
    }

    private static func decodeList<T>(_ text: String, _ item: (JsonValue) throws(StoredDataError) -> T) throws(StoredDataError) -> [T] {
        try map(try decode(text).asArray(), item)
    }

    private static func map<T>(_ items: [JsonValue], _ item: (JsonValue) throws(StoredDataError) -> T) throws(StoredDataError) -> [T] {
        var result: [T] = []
        result.reserveCapacity(items.count)
        for value in items { result.append(try item(value)) }
        return result
    }

    /// History holds no decimal, the one kind JSON cannot always write.
    private static func encode(_ value: JsonValue) -> String {
        do {
            return try Json.encode(value)
        } catch {
            preconditionFailure("stored history holds no decimal: \(error)")
        }
    }

    private static func decode(_ text: String) throws(StoredDataError) -> JsonValue {
        do {
            return try Json.decode(text)
        } catch {
            throw StoredDataError("not JSON: \(error)")
        }
    }
}
