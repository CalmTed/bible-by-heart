/// A training session as its screen saves it, so the app being stopped and opened again builds
/// the same session instead of planning a new one: the session's `sessionId`, its `tests` as
/// planned, in the order they are asked, and where it stands. `run` is where the session stands
/// with its tests left out, the missed tests waiting later in it included; the test being asked
/// has had the `tries` so far, the one under way began at `tryStartedAt` on the wall clock, it has
/// been asked for `spent` milliseconds, and `firstWords` are typed in its field.
///
/// The text lives only in the saved screen state, never in the stored parts, so its member names
/// may change with the app.
public struct SavedTraining: Hashable, Sendable {
    /// A test as it was planned, with the passage's `perfectRun` as the session found it.
    public struct Test: Hashable, Sendable {
        public let planned: PlannedTest
        public let perfectRun: Int

        public init(planned: PlannedTest, perfectRun: Int) {
            self.planned = planned
            self.perfectRun = perfectRun
        }
    }

    public let sessionId: String
    public let tests: [Test]
    public let run: TrainingRun
    public let tries: [TestTry]
    public let tryStartedAt: Int64
    public let spent: Int64
    public let firstWords: String

    public init(
        sessionId: String, tests: [Test], run: TrainingRun, tries: [TestTry], tryStartedAt: Int64, spent: Int64, firstWords: String
    ) {
        self.sessionId = sessionId
        self.tests = tests
        self.run = run
        self.tries = tries
        self.tryStartedAt = tryStartedAt
        self.spent = spent
        self.firstWords = firstWords
    }

    /// The session `sessionId` standing where `run` does, with the test being asked as the rest
    /// says.
    public static func of(
        _ sessionId: String, _ run: TrainingRun, tries: [TestTry], tryStartedAt: Int64, spent: Int64, firstWords: String
    ) -> SavedTraining {
        var bare = run
        bare.tests = []
        return SavedTraining(
            sessionId: sessionId,
            tests: run.tests.map { Test(planned: $0.planned, perfectRun: $0.standing.perfectRun) },
            run: bare,
            tries: tries,
            tryStartedAt: tryStartedAt,
            spent: spent,
            firstWords: firstWords
        )
    }

    public func encode() -> String {
        let members = JsonObject([
            ("sessionId", .string(sessionId)),
            ("tests", .array(tests.map(Self.test))),
            ("current", Self.number(run.current)),
            ("picked", run.picked.map(Self.answer) ?? .null),
            ("wrongs", .array(run.wrongs.map(Self.answer))),
            ("looking", run.looking.map(Self.number) ?? .null),
            ("putBack", .array(run.putBack.map(Self.number))),
            ("typed", .of(run.typed)),
            ("cuts", Self.number(run.cuts)),
            ("hint", run.hint.map(Self.number) ?? .null),
            ("textChecked", .boolean(run.textChecked)),
            ("warned", .boolean(run.warned)),
            ("waiting", .array(run.waiting.keys.sorted().compactMap { at in run.waiting[at].map { Self.waiting(at, $0) } })),
            ("tries", Self.tries(tries)),
            ("tryStartedAt", .integer(tryStartedAt)),
            ("spent", .integer(spent)),
            ("firstWords", .string(firstWords)),
        ])
        do {
            return try Json.encode(.object(members))
        } catch {
            preconditionFailure("a saved session holds no decimal: \(error)")
        }
    }

    /// The session `encode` wrote as `text`; a `StoredDataError` when it is not one.
    public static func decode(_ text: String) throws(StoredDataError) -> SavedTraining {
        let value: JsonValue
        do {
            value = try Json.decode(text)
        } catch {
            throw StoredDataError("not JSON: \(error)")
        }
        let members = try value.asObject()
        let tests = try list(try members.required("tests").asArray(), test)
        var waiting: [Int: TrainingRun.Waiting] = [:]
        for item in try members.required("waiting").asArray() {
            let (at, entry) = try Self.waiting(item)
            waiting[at] = entry
        }
        let run = TrainingRun(
            [],
            current: try members.required("current").asInt(),
            picked: try orNil(try members.required("picked"), answer),
            wrongs: try list(try members.required("wrongs").asArray(), answer),
            looking: try orNil(try members.required("looking")) { (it) throws(StoredDataError) in try it.asInt() },
            putBack: try list(try members.required("putBack").asArray()) { (it) throws(StoredDataError) in try it.asInt() },
            typed: try members.required("typed").asStringOrNil(),
            cuts: try members.required("cuts").asInt(),
            hint: try orNil(try members.required("hint")) { (it) throws(StoredDataError) in try it.asInt() },
            textChecked: try members.required("textChecked").asBoolean(),
            warned: try members.required("warned").asBoolean(),
            waiting: waiting
        )
        guard (0...tests.count).contains(run.current) else {
            throw StoredDataError("the test asked is not in the session: \(run.current)")
        }
        if let stray = run.waiting.keys.sorted().first(where: { !(run.current..<tests.count).contains($0) }) {
            throw StoredDataError("a waiting test is not ahead in the session: \(stray)")
        }
        return SavedTraining(
            sessionId: try members.required("sessionId").asString(),
            tests: tests,
            run: run,
            tries: try tries(try members.required("tries")),
            tryStartedAt: try members.required("tryStartedAt").asInt64(),
            spent: try members.required("spent").asInt64(),
            firstWords: try members.required("firstWords").asString()
        )
    }

    private static func number(_ value: Int) -> JsonValue { .integer(Int64(value)) }

    private static func list<T>(_ items: [JsonValue], _ item: (JsonValue) throws(StoredDataError) -> T) throws(StoredDataError) -> [T] {
        var result: [T] = []
        for value in items { result.append(try item(value)) }
        return result
    }

    private static func orNil<T>(_ value: JsonValue, _ read: (JsonValue) throws(StoredDataError) -> T) throws(StoredDataError) -> T? {
        if case .null = value { return nil }
        return try read(value)
    }

    private static func tries(_ tries: [TestTry]) -> JsonValue {
        .array(tries.map { .array([.integer($0.startedAt), .integer($0.finishedAt)]) })
    }

    private static func tries(_ value: JsonValue) throws(StoredDataError) -> [TestTry] {
        try list(try value.asArray()) { (pair) throws(StoredDataError) in
            let times = try pair.asArray()
            guard times.count == 2 else { throw StoredDataError("a try is a start and a finish: \(pair)") }
            return TestTry(startedAt: try times[0].asInt64(), finishedAt: try times[1].asInt64())
        }
    }

    private static func waiting(_ at: Int, _ waiting: TrainingRun.Waiting) -> JsonValue {
        .object(
            JsonObject([
                ("at", number(at)),
                ("wrongs", .array(waiting.wrongs.map(answer))),
                ("putBack", .array(waiting.putBack.map(number))),
                ("typed", .of(waiting.typed)),
                ("cuts", number(waiting.cuts)),
                ("textChecked", .boolean(waiting.textChecked)),
                ("warned", .boolean(waiting.warned)),
                ("tries", tries(waiting.tries)),
                ("spent", .integer(waiting.spent)),
            ]))
    }

    private static func waiting(_ value: JsonValue) throws(StoredDataError) -> (Int, TrainingRun.Waiting) {
        let members = try value.asObject()
        let at = try members.required("at").asInt()
        return (
            at,
            TrainingRun.Waiting(
                wrongs: try list(try members.required("wrongs").asArray(), answer),
                putBack: try list(try members.required("putBack").asArray()) { (it) throws(StoredDataError) in try it.asInt() },
                typed: try members.required("typed").asStringOrNil(),
                cuts: try members.required("cuts").asInt(),
                textChecked: try members.required("textChecked").asBoolean(),
                warned: try members.required("warned").asBoolean(),
                tries: try tries(try members.required("tries")),
                spent: try members.required("spent").asInt64()
            )
        )
    }

    private static func test(_ test: Test) -> JsonValue {
        .object(
            JsonObject([
                ("passageId", .string(test.planned.passageId)),
                ("level", number(test.planned.level.code)),
                ("question", .string(HistoryJson.question(test.planned.question))),
                ("perfectRun", number(test.perfectRun)),
            ]))
    }

    private static func test(_ value: JsonValue) throws(StoredDataError) -> Test {
        let members = try value.asObject()
        let level = try members.required("level").asInt()
        return Test(
            planned: PlannedTest(
                passageId: try members.required("passageId").asString(),
                level: try stored(TestLevel.of(level), "test level \(level)"),
                question: try HistoryJson.question(try members.required("question").asString())
            ),
            perfectRun: try members.required("perfectRun").asInt()
        )
    }

    private static func answer(_ answer: Answer) -> JsonValue {
        let members: [(String, JsonValue)] =
            switch answer {
            case .option(let index): [("option", number(index))]
            case .at(let address): [("at", HistoryJson.address(address))]
            case .found(let passageId): [("found", .string(passageId))]
            case .word(let gap, let word): [("gap", number(gap)), ("word", number(word))]
            case .taken(let typed, let word): [("taken", .string(word)), ("typed", .string(typed))]
            case .typed(let text): [("text", .string(text))]
            case .pasted(let typed): [("pasted", .string(typed))]
            }
        return .object(JsonObject(members))
    }

    private static func answer(_ value: JsonValue) throws(StoredDataError) -> Answer {
        let members = try value.asObject()
        if let it = members["option"] { return .option(try it.asInt()) }
        if let it = members["at"] { return .at(try HistoryJson.address(it)) }
        if let it = members["found"] { return .found(passageId: try it.asString()) }
        if let it = members["gap"] { return .word(gap: try it.asInt(), word: try members.required("word").asInt()) }
        if let it = members["taken"] { return .taken(typed: try members.required("typed").asString(), word: try it.asString()) }
        if let it = members["text"] { return .typed(try it.asString()) }
        if let it = members["pasted"] { return .pasted(typed: try it.asString()) }
        throw StoredDataError("not an answer: \(value)")
    }
}
