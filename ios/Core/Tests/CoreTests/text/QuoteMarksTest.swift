import Core
import XCTest

final class QuoteMarksTest: XCTestCase {
    private func unchanged(_ text: String, file: StaticString = #filePath, line: UInt = #line) {
        XCTAssertEqual(text, textToLearn(text), file: file, line: line)
    }

    func testSpeechThatOnlyOpensOrOnlyClosesInTheTextLosesItsMark() {
        XCTAssertEqual("For God so loved the world.", textToLearn("\"For God so loved the world."))
        XCTAssertEqual("For God so loved the world.", textToLearn("For God so loved the world.\""))
        XCTAssertEqual("And he said to him, You shall love", textToLearn("And he said to him, \"You shall love"))
        XCTAssertEqual("...and they went.", textToLearn("\"...and they went."))
    }

    func testCurlyAndAngledMarksCountAsTheStraightOnes() {
        XCTAssertEqual("For God so loved", textToLearn("\u{201C}For God so loved"))
        XCTAssertEqual("Іди за мною.", textToLearn("Іди за мною.\u{00BB}"))
        unchanged("Він сказав: \u{00AB}Іди за мною\u{00BB}\u{2026} м\u{2019}ясо")
    }

    func testPairedMarksStay() {
        unchanged("He said, \"Follow me.\" And he rose.")
        unchanged("\"You have heard that it was said, 'You shall love your neighbor.'\"")
        unchanged("Він сказав: -\"Іди за мною\", і той пішов.")
        unchanged("no marks at all")
        unchanged("")
    }

    func testOnlyTheMarkWithoutAPairGoes() {
        XCTAssertEqual("Go. He said, \"Come.\" And", textToLearn("\"Go. He said, \"Come.\" And"))
        XCTAssertEqual("it was said, 'Love.' But I say", textToLearn("\"it was said, 'Love.' But I say"))
        XCTAssertEqual("\"it was said, Love\" and", textToLearn("\"it was said, 'Love\" and"))
        XCTAssertEqual("Love. And then", textToLearn("Love.'\" And then"))
    }

    func testAnApostropheIsNoQuoteMark() {
        unchanged("the LORD's house and the priests' bread, м'ясо")
        XCTAssertEqual("the LORD's house", textToLearn("\"the LORD's house"))
    }

    func testAMarkStandingAloneLeavesOneSpace() {
        XCTAssertEqual("one two", textToLearn("one \" two"))
    }
}
