import Core
import XCTest

final class TextFormatTest: XCTestCase {
    func testANumberIsWrittenInPlainDigitsNeverGrouped() {
        XCTAssertEqual("December 2026", TextFormat.fill("%1$@ %2$ld", ["December", 2026]))
        XCTAssertEqual("1000 days", TextFormat.fill("%1$ld days", [1000]))
        XCTAssertEqual("-1500", TextFormat.fill("%1$ld", [-1500]))
        XCTAssertEqual("1234567", TextFormat.text(1_234_567))
    }

    func testPositionalArgumentsGoWhereTheyPoint() {
        XCTAssertEqual("level 3 to 4", TextFormat.fill("level %2$ld to %1$ld", [4, 3]))
    }

    func testArgumentsWithoutAPositionGoInOrder() {
        XCTAssertEqual("a 1 b", TextFormat.fill("%@ %d %@", ["a", 1, "b"]))
    }

    func testADoubledPercentSignIsOnePercentSign() {
        XCTAssertEqual("+12%", TextFormat.fill("%1$@%%", ["+12"]))
    }

    func testAMissingArgumentLeavesNothing() {
        XCTAssertEqual("x ", TextFormat.fill("x %2$@", ["only"]))
    }

    func testEnglishHasOneOnlyForOne() {
        XCTAssertEqual("one", TextFormat.pluralForm(1, .english))
        for count in [0, 2, 11, 21, 1000] { XCTAssertEqual("other", TextFormat.pluralForm(count, .english), "\(count)") }
    }

    func testUkrainianFormsFollowTheLastDigits() {
        let cases: [(Int, String)] = [
            (1, "one"), (21, "one"), (101, "one"), (1001, "one"),
            (2, "few"), (3, "few"), (4, "few"), (22, "few"), (104, "few"),
            (0, "many"), (5, "many"), (11, "many"), (12, "many"), (14, "many"), (111, "many"), (1000, "many"), (2026, "many"),
        ]
        for (count, form) in cases { XCTAssertEqual(form, TextFormat.pluralForm(count, .ukrainian), "\(count)") }
    }
}
