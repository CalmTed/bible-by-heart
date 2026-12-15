import Core
import XCTest

final class TextSizeTest: XCTestCase {
    private let everyStyle: [TextStyle] = [
        .overline, .display, .title, .heading, .body, .bodyStrong, .caption, .captionStrong,
        .button, .scripture, .scriptureCard, .address, .addressLarge, .scriptureInput,
    ]

    func testMediumKeepsEveryStyleAsItIs() {
        for style in everyStyle {
            XCTAssertEqual(style.size, style.size(at: .medium), accuracy: 0.001)
        }
    }

    func testTheChosenSizeScalesEveryStyleTheSameWay() {
        for style in everyStyle {
            XCTAssertEqual(style.size * ScriptureSize.large.size / 19, style.size(at: .large), accuracy: 0.001)
        }
    }

    func testScriptureReadsLargerAndItsSmallerStylesKeepTheirOrderAtEverySize() {
        for size in ScriptureSize.allCases {
            XCTAssertLessThan(TextStyle.scriptureCard.size(at: size), TextStyle.scripture.size(at: size))
            XCTAssertLessThan(TextStyle.scriptureInput.size(at: size), TextStyle.scripture.size(at: size))
            XCTAssertLessThan(TextStyle.caption.size(at: size), TextStyle.body.size(at: size))
        }
    }
}
