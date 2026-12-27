import Core
import XCTest

final class TestRecordTest: XCTestCase {
    private typealias F = GeneratorFixtures

    private func john() throws -> Passage { try F.passage("john", try addr(42, 3, 16)) }
    private func standing() throws -> LevelStanding { LevelStanding(passage: try john(), perfectRun: 0) }
    private let tries = [TestTry(startedAt: 1, finishedAt: 2), TestTry(startedAt: 3, finishedAt: 7)]
    private func addresses() throws -> [Address] {
        [try addr(42, 3, 16), try addr(0, 1, 1), try addr(18, 23, 1), try addr(44, 8, 28)]
    }

    private func addressTest() throws -> AskedTest {
        let john = try john()
        return try AskedTest.addressOf(
            PlannedTest(passageId: "john", level: .l10, question: TestQuestion(addressOptions: try addresses())),
            john, john.text, .english, try standing()
        )
    }

    func testARightAnswerWithNoErrorsIsRecordedClean() throws {
        let entry = TestRecord.of("e", "s", try addressTest(), [], tries)
        XCTAssertEqual(0, entry.errorCount)
        XCTAssertTrue(entry.errorKinds.isEmpty)
        XCTAssertEqual(7, entry.createdAt)
        XCTAssertEqual("john", entry.passageId)
        XCTAssertEqual("s", entry.sessionId)
        XCTAssertEqual(.l10, entry.level)
        XCTAssertEqual(tries, entry.tries)
    }

    func testAWrongAddressIsRecordedWithTheAddressGiven() throws {
        let entry = TestRecord.of("e", "s", try addressTest(), [.option(1), .at(try addr(18, 23, 1))], tries)
        XCTAssertEqual(2, entry.errorCount)
        XCTAssertEqual([.wrongAddressForText, .wrongAddressForText], entry.errorKinds)
        XCTAssertEqual([try addr(0, 1, 1), try addr(18, 23, 1)], entry.wrongAddresses)
    }

    func testAWrongPassageIsRecordedByItsId() throws {
        let john = try john()
        let test = AskedTest.placeOf(
            PlannedTest(passageId: "john", level: .l21, question: TestQuestion()), john, john.text, .english, try standing())
        let entry = TestRecord.of("e", "s", test, [.found(passageId: "romans")], tries)
        XCTAssertEqual([.wrongTextForAddress], entry.errorKinds)
        XCTAssertEqual(["romans"], entry.wrongPassageIds)
    }

    func testAWrongWordInAPartIsCountedFromThePassagesStart() throws {
        let john = try john()
        let planned = PlannedTest(passageId: "john", level: .l40, question: TestQuestion(showsAddress: true, sentences: 1...1))
        let test = AskedTest.typingOf(planned, john, john.text, .english, try standing())
        XCTAssertEqual("It has two sentences.", test.typing?.text)
        let entry = TestRecord.of("e", "s", test, [.taken(typed: "It ha", word: "hat"), .typed("It has to")], tries)
        XCTAssertEqual([WrongWord(index: 4, given: "hat"), WrongWord(index: 5, given: "to")], entry.wrongWords)
        XCTAssertEqual([.wrongWord, .wrongWord], entry.errorKinds)
    }

    func testAWrongGapWordIsRecordedWhereItsGapStands() throws {
        let john = try john()
        let planned = PlannedTest(passageId: "john", level: .l30, question: TestQuestion(missingWords: [2, 5]))
        let test = AskedTest.gapsOf(planned, john, john.text, .english, try standing())
        let entry = TestRecord.of("e", "s", test, [.word(gap: 0, word: 5)], tries)
        XCTAssertEqual([WrongWord(index: 2, given: "two")], entry.wrongWords)
    }

    func testPastingAndSteppingBackAreErrorsOfTheirOwn() throws {
        let john = try john()
        let planned = PlannedTest(passageId: "john", level: .l50, question: TestQuestion(showsAddress: true))
        let test = AskedTest.typingOf(planned, john, john.text, .english, try standing())
        let entry = TestRecord.of("e", "s", test, [.pasted(typed: "Text")], tries, steppedBack: true)
        XCTAssertEqual([.moreThanOneCharacter, .levelDown], entry.errorKinds)
        XCTAssertEqual(2, entry.errorCount)
        XCTAssertTrue(entry.wrongWords.isEmpty)
    }
}
