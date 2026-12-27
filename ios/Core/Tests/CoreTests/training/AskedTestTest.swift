import Core
import XCTest

final class AskedTestTest: XCTestCase {
    private typealias F = GeneratorFixtures

    private func john316() throws -> Address { try addr(42, 3, 16) }
    private func john() throws -> Passage { try F.passage("john", try john316(), text: F.longText) }
    private func standing() throws -> LevelStanding { LevelStanding(passage: try john(), perfectRun: 0) }

    private func planned(_ sentences: ClosedRange<Int>? = nil) throws -> PlannedTest {
        PlannedTest(
            passageId: "john", level: .l10,
            question: TestQuestion(addressOptions: [try addr(44, 5, 8), try john316(), try addr(61, 4, 9)], sentences: sentences)
        )
    }

    private func addressTest(_ sentences: ClosedRange<Int>? = nil, _ language: BookNameLanguage = .english) throws -> AskedTest {
        try AskedTest.addressOf(try planned(sentences), try john(), F.longText, language, try standing())
    }

    func testShowsAddressesInThePassageLanguageWithTheRightOneMarked() throws {
        let asked = try addressTest()
        XCTAssertEqual(["Romans 5:8", "John 3:16", "1 John 4:9"], asked.options)
        XCTAssertEqual(1, asked.right)
        XCTAssertEqual("John 3:16", asked.rightOption)
    }

    func testNamesBooksInUkrainianForAUkrainianTranslation() throws {
        XCTAssertEqual(try john316().format(.ukrainian), try addressTest(nil, .ukrainian).rightOption)
    }

    private func short() throws -> Passage { try F.passage("romans", try addr(44, 5, 8), text: "But God commendeth his love toward us.") }
    private func long() throws -> Passage {
        try F.passage("isaiah", try addr(22, 52, 5), text: "But he was wounded for our transgressions, he was bruised for our iniquities.")
    }

    private func plannedText(_ sentences: ClosedRange<Int>? = nil) -> PlannedTest {
        PlannedTest(
            passageId: "john", level: .l11, question: TestQuestion(passageOptionIds: ["romans", "john", "isaiah"], sentences: sentences))
    }

    func testChoosingTextShowsTheAddressAndEachOptionsTextWithTheRightOneMarked() throws {
        let asked = try AskedTest.textFor(
            plannedText(), try john(), [try long(), try john(), try short()], textOf: { $0.text }, .english, try standing())
        XCTAssertEqual("John 3:16", asked.prompt)
        XCTAssertEqual(1, asked.right)
        XCTAssertTrue(asked.choosesText)
        XCTAssertEqual("But God commendeth his love toward us.", asked.options[0])
        XCTAssertEqual("For God so loved the world, that he gave his onl...", asked.options[1])
        XCTAssertEqual("But he was wounded for our transgressions, he wa...", asked.options[2])
    }

    func testChoosingAnAddressIsNotChoosingText() throws {
        XCTAssertFalse(try addressTest().choosesText)
    }

    func testOptionTextShowsTheSamePartPulledBackToWhatAShorterTextHas() {
        XCTAssertEqual("...That whosoever believeth in him should not per...", AskedTest.optionText(F.longText, 1...1))
        XCTAssertEqual("...But that the world through him might be saved.", AskedTest.optionText(F.longText, 3...3))
        let two = "First sentence of this one. Second sentence, also long enough."
        XCTAssertEqual("...Second sentence, also long enough.", AskedTest.optionText(two, 2...3))
    }

    func testOptionTextIsTheWholeTextWhenThePartIsTooShort() {
        let text = "Jesus wept. And the Jews said, Behold how he loved him!"
        XCTAssertEqual("Jesus wept. And the Jews said, Behold how he love...", AskedTest.optionText(text, 0...0))
        XCTAssertEqual("Jesus wept.", AskedTest.optionText("Jesus wept.", 0...0))
    }

    func testAChoosingTextOptionMissingFromTheLibraryIsRefused() throws {
        let library = [try john(), try short()]
        let standing = try standing()
        XCTAssertThrowsError(try AskedTest.textFor(plannedText(), try john(), library, textOf: { $0.text }, .english, standing)) {
            XCTAssertTrue($0 is InvalidValue)
        }
    }

    private func plannedPlace(_ sentences: ClosedRange<Int>? = nil) -> PlannedTest {
        PlannedTest(passageId: "john", level: .l20, question: TestQuestion(sentences: sentences))
    }

    func testPlacingTheTextShowsItsPartAndTakesOnlyThePassageAddress() throws {
        let asked = AskedTest.placeOf(plannedPlace(1...1), try john(), F.longText, .english, try standing())
        XCTAssertEqual("...That whosoever believeth in him should not perish, but have everlasting life....", asked.prompt)
        XCTAssertEqual("John 3:16", asked.rightOption)
        XCTAssertEqual(AskedTest.Place(address: try john316(), translationId: ShippedTranslations.kjv, language: .english), asked.place)
        XCTAssertTrue(asked.isRight(.at(try john316())))
        XCTAssertFalse(asked.isRight(.at(try addr(42, 3, 16, 3, 17))))
        XCTAssertFalse(asked.isRight(.at(try addr(42, 3, 17))))
        XCTAssertTrue(asked.takes(.at(try addr(0, 1, 1))))
        XCTAssertFalse(asked.takes(.option(0)))
    }

    func testOwnTextIsPlacedInTheOwnTextNumbering() throws {
        let own = try F.passage("own", try john316(), translationId: nil, text: F.longText)
        let asked = AskedTest.placeOf(plannedPlace(), own, F.longText, .ukrainian, LevelStanding(passage: own, perfectRun: 0))
        XCTAssertEqual(OwnText.id, asked.place?.translationId)
        XCTAssertEqual(F.longText, asked.prompt)
    }

    func testATestWithOptionsTakesOnlyItsOwnOptions() throws {
        let asked = try addressTest()
        XCTAssertTrue(asked.takes(.option(2)))
        XCTAssertFalse(asked.takes(.option(3)))
        XCTAssertFalse(asked.takes(.at(try john316())))
        XCTAssertTrue(asked.isRight(.option(1)))
        XCTAssertFalse(asked.isRight(.option(0)))
    }

    func testShowsTheWholeTextOrTheAskedPartWithDotsWhereItGoesOn() throws {
        XCTAssertEqual(F.longText, try addressTest().prompt)
        XCTAssertEqual(
            "...That whosoever believeth in him should not perish, but have everlasting life....", try addressTest(1...1).prompt
        )
    }

    func testATestThatShowsEsvTextSaysSoAtEveryLevel() throws {
        let at = try john316()
        let esv = try F.passage("john", at, translationId: TranslationText.esv, text: "")
        let isaiah = try F.passage("isaiah", try addr(22, 53, 5))
        let textOf = { (p: Passage) in p.text.isEmpty ? F.longText : p.text }
        func everyLevel(_ passage: Passage) throws -> [AskedTest] {
            let standing = try standing()
            return [
                try AskedTest.addressOf(try planned(), passage, F.longText, .english, standing),
                AskedTest.placeOf(plannedPlace(), passage, F.longText, .english, standing),
                try AskedTest.firstWordsOf(plannedPlace(), passage, [passage], textOf: textOf, .english, standing),
                AskedTest.gapsOf(plannedPlace(), passage, F.longText, .english, standing),
                AskedTest.typingOf(plannedPlace(), passage, F.longText, .english, standing),
                try AskedTest.textFor(plannedText(), passage, [try short(), passage, isaiah], textOf: textOf, .english, standing),
            ]
        }
        XCTAssertTrue(try everyLevel(esv).allSatisfy(\.showsEsv))
        XCTAssertFalse(try everyLevel(try john()).contains(where: \.showsEsv))
        // An option to choose from may be the ESV's while the passage asked is not.
        let option = try F.passage("romans", try addr(44, 5, 8), translationId: TranslationText.esv, text: "")
        let mixed = try AskedTest.textFor(
            plannedText(), try john(), [option, try john(), isaiah], textOf: textOf, .english, try standing())
        XCTAssertTrue(mixed.showsEsv)
    }
}

final class AskedFirstWordsTest: XCTestCase {
    private typealias F = GeneratorFixtures

    private func john() throws -> Passage { try F.passage("john", try addr(42, 3, 16), text: F.longText) }
    private func fear() throws -> Passage {
        try F.passage("fear", try addr(55, 1, 7), text: "For God hath not given us the spirit of fear.")
    }
    private func textless() throws -> Passage { try F.passage("textless", try addr(1, 1, 1), text: "") }
    private let planned = PlannedTest(passageId: "john", level: .l21, question: TestQuestion())

    private func asked() throws -> AskedTest {
        let ukrainian = try F.passage(
            "ukrainian", try addr(42, 3, 16), translationId: ShippedTranslations.turkoniak, text: "Бо Бог так полюбив світ.")
        let gone = try F.passage("gone", try addr(1, 1, 2), text: "For God created the heaven.", deleted: true)
        let john = try john()
        return try AskedTest.firstWordsOf(
            planned, john, [try fear(), john, try textless(), ukrainian, gone], textOf: { $0.text }, .english,
            LevelStanding(passage: john, perfectRun: 0)
        )
    }

    func testShowsTheAddressAndTheStartOfTheRightPassage() throws {
        let asked = try asked()
        XCTAssertEqual("John 3:16", asked.prompt)
        XCTAssertEqual(["For God so loved the world, that he gave his onl..."], asked.options)
        XCTAssertFalse(asked.choosesText)
    }

    func testFindsAmongLivePassagesWithTextInItsOwnTranslation() throws {
        XCTAssertEqual(["fear", "john"], try asked().firstWords?.passages.map(\.passageId))
    }

    func testTakesAFoundPassageAndIsRightOnlyForItsOwn() throws {
        let asked = try asked()
        XCTAssertTrue(asked.takes(.found(passageId: "fear")))
        XCTAssertFalse(asked.takes(.found(passageId: "ukrainian")))
        XCTAssertFalse(asked.takes(.option(0)))
        XCTAssertFalse(asked.takes(.at(try addr(42, 3, 16))))
        XCTAssertTrue(asked.isRight(.found(passageId: "john")))
        XCTAssertFalse(asked.isRight(.found(passageId: "fear")))
    }

    func testAPassageWithoutTextCannotBeFound() throws {
        let textless = try textless()
        let library = [textless, try fear()]
        XCTAssertThrowsError(
            try AskedTest.firstWordsOf(
                planned, textless, library, textOf: { $0.text }, .english, LevelStanding(passage: textless, perfectRun: 0))
        ) { XCTAssertTrue($0 is InvalidValue) }
    }
}

final class AskedTypingTest: XCTestCase {
    private typealias F = GeneratorFixtures

    private func john316() throws -> Address { try addr(42, 3, 16) }

    private func asked(showsAddress: Bool, sentences: ClosedRange<Int>? = nil, level: TestLevel = .l40) throws -> AskedTest {
        let john = try F.passage("john", try john316(), text: F.longText)
        return AskedTest.typingOf(
            PlannedTest(passageId: "john", level: level, question: TestQuestion(showsAddress: showsAddress, sentences: sentences)),
            john, F.longText, .english, LevelStanding(passage: john, perfectRun: 0)
        )
    }

    func testLevelFiveChecksWithMoreCutsForEachSentencePastTwo() throws {
        XCTAssertNil(try asked(showsAddress: true).typing?.cuts)
        XCTAssertEqual(TestRules.checkCuts + 2, try asked(showsAddress: true, level: .l50).typing?.cuts)
        XCTAssertEqual(TestRules.checkCuts, try asked(showsAddress: true, sentences: 1...2, level: .l50).typing?.cuts)
    }

    func testUnderTheAddressTheWholeTextIsTypedFromNothing() throws {
        let asked = try asked(showsAddress: true)
        XCTAssertEqual("John 3:16", asked.prompt)
        XCTAssertEqual(F.longText, asked.typing?.text)
        XCTAssertEqual("", asked.typing?.start)
        XCTAssertNil(asked.place)
        XCTAssertFalse(asked.choosing)
        XCTAssertFalse(asked.takes(.option(0)))
        XCTAssertFalse(asked.takes(.at(try john316())))
    }

    func testFromItsFirstWordsTheAskedPartIsTypedThenPlaced() throws {
        let asked = try asked(showsAddress: false, sentences: 1...1)
        XCTAssertEqual("That whosoever believeth in him should not perish, but have everlasting life.", asked.typing?.text)
        XCTAssertEqual("That whosoever believeth in ", asked.typing?.start)
        XCTAssertEqual(try john316(), asked.place?.address)
        XCTAssertEqual(["John 3:16"], asked.options)
        XCTAssertTrue(asked.takes(.at(try john316())))
    }

    func testAPartOfALongerPassageHasTheSentencesAroundItQuietlyPointingAtIt() throws {
        let typing = try asked(showsAddress: true, sentences: 1...2).typing
        XCTAssertEqual("For God so loved the world, that he gave his only begotten Son. …", typing?.before)
        XCTAssertEqual("… But that the world through him might be saved.", typing?.after)
    }

    func testTheWholePassageHasNothingAroundIt() throws {
        let typing = try asked(showsAddress: true).typing
        XCTAssertEqual("", typing?.before)
        XCTAssertEqual("", typing?.after)
    }

    func testAPartAtThePassagesStartHasOnlyTheSentencesAfterIt() throws {
        let typing = try asked(showsAddress: false, sentences: 0...1).typing
        XCTAssertEqual("", typing?.before)
        XCTAssertEqual(
            "… For God sent not his Son into the world to condemn the world. But that the world through him might be saved.", typing?.after
        )
    }

    func testAPartTooShortToStartFromItsFirstWordsIsAskedUnderTheAddress() throws {
        let short = try F.passage("short", try john316(), text: "Jesus wept. And the Jews said, Behold how he loved him!")
        let asked = AskedTest.typingOf(
            PlannedTest(passageId: "short", level: .l40, question: TestQuestion(showsAddress: false, sentences: 0...0)),
            short, short.text, .english, LevelStanding(passage: short, perfectRun: 0)
        )
        XCTAssertEqual("", asked.typing?.start)
        XCTAssertNil(asked.place)
    }
}
