import Core
import XCTest

final class WholeTextTest: XCTestCase {
    private typealias F = GeneratorFixtures
    private let text = "One is here. Two follows. Three ends it."

    private func asked(_ whole: WholeText) -> String {
        let units = Array(whole.text.utf16)
        return String(decoding: units[whole.askedRange], as: UTF16.self)
    }

    func testTheAskedSentencesStandInTheWholeText() {
        let whole = WholeText.of(text, 1...1)
        XCTAssertEqual(WholeText(before: "One is here.", asked: "Two follows.", after: "Three ends it."), whole)
        XCTAssertEqual(text, whole.text)
        XCTAssertEqual("Two follows.", asked(whole))
    }

    func testAPartAtEitherEndHasNothingPastIt() {
        let start = WholeText.of(text, 0...1)
        XCTAssertEqual(WholeText(before: "", asked: "One is here. Two follows.", after: "Three ends it."), start)
        XCTAssertEqual("One is here. Two follows.", asked(start))
        let end = WholeText.of(text, 1...5)
        XCTAssertEqual(WholeText(before: "One is here.", asked: "Two follows. Three ends it.", after: ""), end)
        XCTAssertEqual(text, end.text)
    }

    func testAPartIsAskedWhenSentencesAreLeftOnEitherSide() {
        for range in [0...1, 1...1, 1...5] { XCTAssertTrue(WholeText.of(text, range).isPartAsked, "\(range)") }
        for range in [0...2, 3...3] { XCTAssertFalse(WholeText.of(text, range).isPartAsked, "\(range)") }
        XCTAssertFalse(WholeText.of(text, nil).isPartAsked)
    }

    func testWithoutAPartOrWithOnePastAnEditedTextAllOfItWasAsked() {
        XCTAssertEqual(WholeText(before: "", asked: text, after: ""), WholeText.of(text, nil))
        XCTAssertEqual(WholeText(before: "", asked: text, after: ""), WholeText.of(text, 3...3))
    }

    func testAnOptionThatShowsAllOfAShortPartsTextWasAskedWhole() throws {
        let text = "Deliver us from evil, for thine is the kingdom for ever. Amen."
        let prayer = try F.passage("prayer", try addr(39, 6, 13), text: text)
        let planned = PlannedTest(
            passageId: "prayer", level: .l11, question: TestQuestion(passageOptionIds: ["prayer"], sentences: 1...1))
        let test = try AskedTest.textFor(
            planned, prayer, [prayer], textOf: { $0.text }, .english, LevelStanding(passage: prayer, perfectRun: 0))
        XCTAssertEqual(["Deliver us from evil, for thine is the kingdom fo..."], test.options)
        XCTAssertEqual(WholeText(before: "", asked: text, after: ""), test.whole)
    }

    func testATestOfEveryLevelKnowsTheWholeTextItsPartIsFrom() throws {
        let address = try addr(42, 3, 16)
        let john = try F.passage("john", address, text: F.longText)
        let standing = LevelStanding(passage: john, perfectRun: 0)
        for level in TestLevel.allCases {
            let question = TestQuestion(addressOptions: [address], passageOptionIds: ["john"], missingWords: [14], sentences: 1...1)
            let planned = PlannedTest(passageId: "john", level: level, question: question)
            let test =
                switch level {
                case .l10: try AskedTest.addressOf(planned, john, F.longText, .english, standing)
                case .l11: try AskedTest.textFor(planned, john, [john], textOf: { $0.text }, .english, standing)
                case .l20: AskedTest.placeOf(planned, john, F.longText, .english, standing)
                case .l21: try AskedTest.firstWordsOf(planned, john, [john], textOf: { $0.text }, .english, standing)
                case .l30, .l32: AskedTest.gapsOf(planned, john, F.longText, .english, standing)
                case .l40, .l50: AskedTest.typingOf(planned, john, F.longText, .english, standing)
                }
            XCTAssertEqual(F.longText, test.whole.text, "\(level)")
            XCTAssertEqual("That whosoever believeth in him should not perish, but have everlasting life.", test.whole.asked, "\(level)")
        }
    }
}
