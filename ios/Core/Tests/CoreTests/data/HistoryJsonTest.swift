import Core
import XCTest

final class HistoryJsonTest: XCTestCase {
    private var john316: Address { get throws { try Address(book: 42, startChapter: 3, startVerse: 16) } }
    private var psalm23: Address {
        get throws { try Address(book: 18, startChapter: 23, startVerse: 1, endChapter: 23, endVerse: 6) }
    }

    func testEveryStoredTextAndroidWroteReadsBackAndWritesTheSameText() throws {
        for testCase in try Fixtures.cases("history-json") {
            let kind = try testCase.string("kind")
            let text = try testCase.string("text")
            let written: String =
                switch kind {
                case "tries": HistoryJson.tries(try HistoryJson.tries(text))
                case "question": HistoryJson.question(try HistoryJson.question(text))
                case "errorKinds": HistoryJson.errorKinds(try HistoryJson.errorKinds(text))
                case "addresses": HistoryJson.addresses(try HistoryJson.addresses(text))
                case "ids": HistoryJson.ids(try HistoryJson.ids(text))
                case "wrongWords": HistoryJson.wrongWords(try HistoryJson.wrongWords(text))
                default: throw FixtureError("unknown kind \(kind)")
                }
            XCTAssertEqual(text, written, kind)
        }
    }

    func testAFullQuestionReadsBackAsWritten() throws {
        let question = TestQuestion(
            addressOptions: [try john316, try psalm23],
            passageOptionIds: ["p1", "p2"],
            missingWords: [0, 4, 7],
            showsAddress: false,
            sentences: 1...2
        )
        XCTAssertEqual(question, try HistoryJson.question(HistoryJson.question(question)))
    }

    func testAnEmptyQuestionIsStoredAsAnEmptyObject() throws {
        XCTAssertEqual("{}", HistoryJson.question(TestQuestion()))
        XCTAssertEqual(TestQuestion(), try HistoryJson.question("{}"))
    }

    func testTheStoredShapeStaysAsWritten() throws {
        XCTAssertEqual(#"[{"startedAt":1,"finishedAt":2}]"#, HistoryJson.tries([TestTry(startedAt: 1, finishedAt: 2)]))
        XCTAssertEqual(
            #"[{"book":18,"startChapter":23,"startVerse":1,"endChapter":23,"endVerse":6},"#
                + #"{"book":42,"startChapter":3,"startVerse":16}]"#,
            HistoryJson.addresses([try psalm23, try john316])
        )
        XCTAssertEqual(#"["wrong-word","level-down"]"#, HistoryJson.errorKinds([.wrongWord, .levelDown]))
        XCTAssertEqual(#"[{"index":3,"given":"\"світ\""}]"#, HistoryJson.wrongWords([WrongWord(index: 3, given: "\"світ\"")]))
        XCTAssertEqual(#"{"sentences":[0,0]}"#, HistoryJson.question(TestQuestion(sentences: 0...0)))
    }

    func testEveryListReadsBackAsWritten() throws {
        let tries = [TestTry(startedAt: 1_700_000_000_000, finishedAt: 1_700_000_004_321), TestTry(startedAt: 5, finishedAt: 6)]
        XCTAssertEqual(tries, try HistoryJson.tries(HistoryJson.tries(tries)))
        let kinds = TestErrorKind.allCases
        XCTAssertEqual(kinds, try HistoryJson.errorKinds(HistoryJson.errorKinds(kinds)))
        let addresses = [try john316, try psalm23]
        XCTAssertEqual(addresses, try HistoryJson.addresses(HistoryJson.addresses(addresses)))
        let ids = ["a", "b,c"]
        XCTAssertEqual(ids, try HistoryJson.ids(HistoryJson.ids(ids)))
        let words = [WrongWord(index: 0, given: "Бо"), WrongWord(index: 12, given: "")]
        XCTAssertEqual(words, try HistoryJson.wrongWords(HistoryJson.wrongWords(words)))
    }

    func testUnreadableTextIsReportedNotGuessed() {
        XCTAssertThrowsError(try HistoryJson.tries("[{"))
        XCTAssertThrowsError(try HistoryJson.tries(#"[{"startedAt":1}]"#))
        XCTAssertThrowsError(try HistoryJson.errorKinds(#"["typo"]"#))
        XCTAssertThrowsError(try HistoryJson.addresses(#"[{"book":66,"startChapter":1,"startVerse":1}]"#))
        XCTAssertThrowsError(try HistoryJson.question(#"{"sentences":[1]}"#))
        XCTAssertThrowsError(try HistoryJson.question(#"{"sentences":[2,1]}"#))
        XCTAssertThrowsError(try HistoryJson.ids("[1]"))
        XCTAssertThrowsError(try HistoryJson.wrongWords("{}"))
    }
}
