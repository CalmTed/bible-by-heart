/// One finished test, with what was asked and every error made. History is only appended: an
/// entry is never changed or deleted, so `createdAt` is all the time it needs, and a sync sends
/// only the entries the other side has not got. A passage's deletion leaves its entries in place.
///
/// The errors are kept in full for scheduling, hard words and test difficulty. They are never
/// shown to the person as a count.
public struct HistoryEntry: Hashable, Sendable {
    public let id: String
    public let createdAt: Int64
    /// The training session the test was part of.
    public let sessionId: String
    public let passageId: String
    public let level: TestLevel
    /// Each try at the test, the last one the try that finished it.
    public let tries: [TestTry]
    public let question: TestQuestion
    public let errorCount: Int
    public let errorKinds: [TestErrorKind]
    public let wrongAddresses: [Address]
    public let wrongPassageIds: [String]
    public let wrongWords: [WrongWord]

    public init(
        id: String,
        createdAt: Int64,
        sessionId: String,
        passageId: String,
        level: TestLevel,
        tries: [TestTry],
        question: TestQuestion,
        errorCount: Int,
        errorKinds: [TestErrorKind] = [],
        wrongAddresses: [Address] = [],
        wrongPassageIds: [String] = [],
        wrongWords: [WrongWord] = []
    ) {
        self.id = id
        self.createdAt = createdAt
        self.sessionId = sessionId
        self.passageId = passageId
        self.level = level
        self.tries = tries
        self.question = question
        self.errorCount = errorCount
        self.errorKinds = errorKinds
        self.wrongAddresses = wrongAddresses
        self.wrongPassageIds = wrongPassageIds
        self.wrongWords = wrongWords
    }
}

/// One try at a test, in epoch milliseconds.
public struct TestTry: Hashable, Sendable {
    public let startedAt: Int64
    public let finishedAt: Int64

    public init(startedAt: Int64, finishedAt: Int64) {
        self.startedAt = startedAt
        self.finishedAt = finishedAt
    }
}

/// What a test asked, as its generator made it. Each level uses only some of the parts.
public struct TestQuestion: Hashable, Sendable {
    public var addressOptions: [Address]
    public var passageOptionIds: [String]
    /// Indexes of the words the person had to fill in.
    public var missingWords: [Int]
    /// The test showed the address, not the first words.
    public var showsAddress: Bool?
    /// The sentences the test covered, first and last index; nil for the whole passage.
    public var sentences: ClosedRange<Int>?

    public init(
        addressOptions: [Address] = [],
        passageOptionIds: [String] = [],
        missingWords: [Int] = [],
        showsAddress: Bool? = nil,
        sentences: ClosedRange<Int>? = nil
    ) {
        self.addressOptions = addressOptions
        self.passageOptionIds = passageOptionIds
        self.missingWords = missingWords
        self.showsAddress = showsAddress
        self.sentences = sentences
    }
}

/// A word typed or picked wrong: its index in the passage and what was given.
public struct WrongWord: Hashable, Sendable {
    public let index: Int
    public let given: String

    public init(index: Int, given: String) {
        self.index = index
        self.given = given
    }
}

/// The kinds of error a test records. `rawValue` is what is stored.
public enum TestErrorKind: String, CaseIterable, Sendable {
    case wrongAddressForText = "wrong-address-for-text"
    case wrongTextForAddress = "wrong-text-for-address"
    case wrongWord = "wrong-word"
    case wrongFirstWord = "wrong-first-word"
    case moreThanOneCharacter = "more-than-one-character"
    case levelDown = "level-down"
    case other = "other"

    public var code: String { rawValue }

    public static func of(_ code: String) -> TestErrorKind? { TestErrorKind(rawValue: code) }
}
