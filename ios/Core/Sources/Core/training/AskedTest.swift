import Foundation

/// A planned test as the training screen shows it: the `prompt` on top, the `options` to choose
/// from at the bottom, which of them is the `right` one, and where the passage stands in its levels.
/// A test answered in the address picker has its `place`; its one option is the right address.
/// A test answered by typing a passage's first words has its `firstWords`; its one option is the
/// start of the right passage. A test answered by putting missing words back has its `gaps`, and
/// its `place` to name the address once they are all back. A test answered by typing the passage
/// has its `typing`; its one option is the address, and its `place` when the address is asked
/// after the text instead of given. Once it is done it shows the `whole` text of its passage.
public struct AskedTest: Hashable, Sendable {
    /// Where the passage is written, for a test answered in the address picker: its `address`, the
    /// picker's `translationId` (own text's for a passage in no listed translation), and the
    /// `language` its addresses are shown in.
    public struct Place: Hashable, Sendable {
        public let address: Address
        public let translationId: String
        public let language: BookNameLanguage

        public init(address: Address, translationId: String, language: BookNameLanguage) {
            self.address = address
            self.translationId = translationId
            self.language = language
        }
    }

    public var planned: PlannedTest
    public var prompt: String
    public var options: [String]
    public var right: Int
    public var standing: LevelStanding
    public var whole: WholeText
    public var place: Place?
    public var firstWords: FirstWords?
    public var gaps: Gaps?
    public var typing: Typing?
    /// Some text it shows is the ESV's, whose owner the screen names.
    public var showsEsv: Bool

    public init(
        planned: PlannedTest,
        prompt: String,
        options: [String],
        right: Int,
        standing: LevelStanding,
        whole: WholeText,
        place: Place? = nil,
        firstWords: FirstWords? = nil,
        gaps: Gaps? = nil,
        typing: Typing? = nil,
        showsEsv: Bool = false
    ) {
        self.planned = planned
        self.prompt = prompt
        self.options = options
        self.right = right
        self.standing = standing
        self.whole = whole
        self.place = place
        self.firstWords = firstWords
        self.gaps = gaps
        self.typing = typing
        self.showsEsv = showsEsv
    }

    public var rightOption: String { options[right] }

    /// The answer is one of the `options`, picked as it is.
    public var choosing: Bool { place == nil && firstWords == nil && typing == nil }

    /// The options are passages' text and the prompt an address, not the other way round.
    public var choosesText: Bool { planned.level == .l11 }

    /// The missing pieces are phrases, the whole asked part put back in order.
    public var inOrder: Bool { planned.level == .l32 }

    /// Whether `answer` is one this test takes: an option of a test with options, an address of one
    /// with a `place`, a passage its `firstWords` can find, a banked word of its `gaps`.
    public func takes(_ answer: Answer) -> Bool {
        switch answer {
        case .option(let index): choosing && options.indices.contains(index)
        case .at: place != nil
        case .found(let passageId): firstWords?.textOf(passageId) != nil
        case .word(_, let word): gaps?.missing.contains(word) == true
        case .taken: typing.map { !$0.checked } == true
        case .typed, .pasted: typing != nil
        }
    }

    public func isRight(_ answer: Answer) -> Bool {
        switch answer {
        case .option(let index): index == right
        case .at(let address): address == place?.address
        case .found(let passageId): passageId == planned.passageId
        case .word(let gap, let word): gaps?.fits(gap, word) == true
        case .taken(let typed, let word): typing?.isRight(typed, word) == true
        case .typed(let text): typing?.done(text) == true
        case .pasted: false
        }
    }

    /// The level the test is asked at.
    public var level: PassageLevel { planned.level.passageLevel }

    /// The test with what it offers in a new `order` (each new place gives the index it had): its
    /// options, or the bank of its missing words. The planned question follows, so a saved session
    /// is built again in the same order.
    public func reordered(_ order: [Int]) -> AskedTest {
        func inOrder<T>(_ items: [T]) -> [T] { items.count == order.count ? order.map { items[$0] } : items }
        var question = planned.question
        var test = self
        if let gaps {
            question.missingWords = inOrder(question.missingWords)
            test.gaps = Gaps(gaps.words, missing: inOrder(gaps.missing), ends: gaps.ends)
        } else {
            question.addressOptions = inOrder(question.addressOptions)
            question.passageOptionIds = inOrder(question.passageOptionIds)
            test.options = inOrder(options)
            if options.count == order.count { test.right = order.firstIndex(of: right) ?? -1 }
        }
        test.planned = PlannedTest(passageId: planned.passageId, level: planned.level, question: question)
        return test
    }

    /// How many things `reordered` puts in a new order: the bank's words, else the options.
    public var offered: Int { gaps?.missing.count ?? options.count }

    /// Level 1's first kind for `passage`, whose text is `text` and level `standing`: the asked
    /// part of the text, and the addresses to choose from with the books named in `language`.
    public static func addressOf(
        _ planned: PlannedTest, _ passage: Passage, _ text: String, _ language: BookNameLanguage, _ standing: LevelStanding
    ) throws(InvalidValue) -> AskedTest {
        let addresses = planned.question.addressOptions
        guard let right = addresses.firstIndex(of: passage.address) else {
            throw InvalidValue("the passage's address is not among the options")
        }
        return AskedTest(
            planned: planned,
            prompt: PassageText.rangeDisplayText(text, planned.question.sentences),
            options: addresses.map { $0.format(language) },
            right: right,
            standing: standing,
            whole: WholeText.of(text, planned.question.sentences),
            showsEsv: EsvCredit.due([passage.translationId])
        )
    }

    /// Level 2's first kind for `passage`, whose text is `text` and level `standing`: the asked
    /// part of the text, to be placed in the address picker, with the addresses shown in `language`.
    public static func placeOf(
        _ planned: PlannedTest, _ passage: Passage, _ text: String, _ language: BookNameLanguage, _ standing: LevelStanding
    ) -> AskedTest {
        AskedTest(
            planned: planned,
            prompt: PassageText.rangeDisplayText(text, planned.question.sentences),
            options: [passage.address.format(language)],
            right: 0,
            standing: standing,
            whole: WholeText.of(text, planned.question.sentences),
            place: Place(address: passage.address, translationId: passage.translationId ?? OwnText.id, language: language),
            showsEsv: EsvCredit.due([passage.translationId])
        )
    }

    /// Level 3 for `passage`, whose text is `text` and level `standing`: the whole text with the
    /// planned words missing, or in its "in order" kind the planned phrases, to be put back, then
    /// placed in the address picker with the addresses shown in `language`.
    public static func gapsOf(
        _ planned: PlannedTest, _ passage: Passage, _ text: String, _ language: BookNameLanguage, _ standing: LevelStanding
    ) -> AskedTest {
        let words = PassageText.words(text)
        let missing = planned.question.missingWords
        let gaps =
            planned.level == .l32
            ? Gaps.ofPhrases(words, firsts: missing, end: Phrases.wordsOf(text, planned.question.sentences).upperBound)
            : Gaps(words, missing: missing)
        var test = placeOf(planned, passage, text, language, standing)
        test.prompt = text
        test.gaps = gaps
        return test
    }

    /// Level 4 or 5 for `passage`, whose text is `text` and level `standing`: the planned part of
    /// the text to type, under its address shown in `language`, or from its first words with the
    /// address picked once it is typed, and the sentences around the part. Level 5 checks the
    /// typed text with the cuts its length earns.
    public static func typingOf(
        _ planned: PlannedTest, _ passage: Passage, _ text: String, _ language: BookNameLanguage, _ standing: LevelStanding
    ) -> AskedTest {
        let range = planned.question.sentences
        let asked = PassageText.rangeText(text, range)
        // A part too short to start from its first words is asked under its address.
        let showsAddress = planned.question.showsAddress != false || PassageText.words(asked).count <= PassageText.firstFewWords
        let sentences = PassageText.sentences(text)
        let placed = placeOf(planned, passage, text, language, standing)
        var test = placed
        test.prompt = passage.address.format(language)
        test.place = showsAddress ? nil : placed.place
        test.typing = Typing(
            asked,
            start: showsAddress ? "" : PassageText.firstWords(asked),
            before: PassageText.contextBefore(text, range, maxSentences: TestRules.contextSentences)?.shownBefore() ?? "",
            after: PassageText.contextAfter(text, range, maxSentences: TestRules.contextSentences)?.shownAfter() ?? "",
            cuts: planned.level == .l50 ? TestRules.checkCuts + max(0, PassageText.sentences(asked).count - 2) : nil,
            firstWord: range.map { SentenceRuns.wordsBefore(sentences, min($0.lowerBound, sentences.count)) } ?? 0
        )
        return test
    }

    /// Level 2's second kind for `passage`, whose level is `standing`: its address with the book
    /// named in `language`, to be found by typing its first words among the passages of `library`
    /// in its own translation that have text, which `textOf` gives.
    public static func firstWordsOf(
        _ planned: PlannedTest,
        _ passage: Passage,
        _ library: [Passage],
        textOf: (Passage) -> String,
        _ language: BookNameLanguage,
        _ standing: LevelStanding
    ) throws(InvalidValue) -> AskedTest {
        let found =
            library
            .filter { $0.translationId == passage.translationId && !$0.deleted }
            .map { FirstWords.Found(passageId: $0.id, text: textOf($0)) }
            .filter { !$0.text.isEmpty }
        guard let right = found.first(where: { $0.passageId == passage.id }) else {
            throw InvalidValue("the passage has no text to find")
        }
        return AskedTest(
            planned: planned,
            prompt: passage.address.format(language),
            options: [FirstWords.shown(right.text)],
            right: 0,
            standing: standing,
            whole: WholeText.of(right.text, planned.question.sentences),
            firstWords: FirstWords(found),
            showsEsv: EsvCredit.due([passage.translationId])
        )
    }

    /// Level 1's second kind for `passage`, whose level is `standing`: its address with the book
    /// named in `language`, and the text of each option among `library`, whose text `textOf`
    /// gives, to choose from.
    public static func textFor(
        _ planned: PlannedTest,
        _ passage: Passage,
        _ library: [Passage],
        textOf: (Passage) -> String,
        _ language: BookNameLanguage,
        _ standing: LevelStanding
    ) throws(InvalidValue) -> AskedTest {
        let ids = planned.question.passageOptionIds
        guard let right = ids.firstIndex(of: passage.id) else { throw InvalidValue("the passage is not among the options") }
        var byId: [String: Passage] = [:]
        for option in library { byId[option.id] = option }
        var options: [String] = []
        for id in ids {
            guard let option = byId[id] else { throw InvalidValue("an option is not in the library: \(id)") }
            options.append(optionText(textOf(option), planned.question.sentences))
        }
        return AskedTest(
            planned: planned, prompt: passage.address.format(language), options: options, right: right, standing: standing,
            whole: WholeText.of(textOf(passage), optionRange(textOf(passage), planned.question.sentences)),
            showsEsv: EsvCredit.due(ids.map { byId[$0]?.translationId })
        )
    }

    /// The sentences of `text` an option shows: the planned `range`, pulled back to what a shorter
    /// text has; nil, all of them, when that part is too short to tell passages apart.
    private static func optionRange(_ text: String, _ range: ClosedRange<Int>?) -> ClosedRange<Int>? {
        guard let range else { return nil }
        let sentences = PassageText.sentences(text)
        let start: Int
        if sentences.count > range.lowerBound {
            start = range.lowerBound
        } else if sentences.count > 1, range.lowerBound > 0 {
            start = 1
        } else {
            start = 0
        }
        let end = max(start, min(range.upperBound + 1, sentences.count))
        let part = PassageText.joinSentences(Array(sentences[start..<end]))
        return part.utf16.count > TestRules.minSentenceLength ? start...(end - 1) : nil
    }

    /// What an option shows of `text`: every option shows the same `range` of sentences (see
    /// `optionRange`), cut with "..." past `TestRules.optionTextMaxLength` characters.
    public static func optionText(_ text: String, _ range: ClosedRange<Int>?) -> String {
        let shown = PassageText.rangeDisplayText(text, optionRange(text, range))
        if shown.utf16.count < TestRules.optionTextMaxLength { return shown }
        let cut = Utf16.string(shown.utf16.prefix(TestRules.optionTextMaxLength)).trimmingCharacters(in: .whitespacesAndNewlines)
        return Utf16.string(cut.utf16.dropLast()) + "..."
    }
}
