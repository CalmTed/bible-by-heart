import Core
import XCTest

final class RememberedPartTest: XCTestCase {
    private let john = "For God so loved the world, that he gave his only begotten Son."

    func testAPartInTheMiddleTrailsOffOnBothSides() {
        XCTAssertEqual("…God so loved the world…", RememberedPart(john, "God so loved the world").short)
    }

    func testAPartThatStartsTheTextHasNoEllipsisBeforeIt() {
        XCTAssertEqual("For God so loved the world…", RememberedPart(john, "For God so loved the world").short)
    }

    func testOnlyPunctuationAfterThePartIsNotGoingOn() {
        XCTAssertEqual("…his only begotten Son", RememberedPart(john, "his only begotten Son").short)
    }

    func testTheWholeTextIsMarkedWhereThePartStands() {
        let part = RememberedPart(john, "so loved the world")
        XCTAssertTrue(part.isFound)
        let units = Array(john.utf16)
        XCTAssertEqual("so loved the world", String(decoding: units[part.start..<part.end], as: UTF16.self))
    }

    func testThePlacesCountUtf16UnitsAsAnAttributedStringDoes() {
        let part = RememberedPart("Ось 😀 Бог так полюбив", "так полюбив")
        XCTAssertEqual(11, part.start)
        XCTAssertEqual(22, part.end)
    }

    func testWithNoPartOrAPartNotInTheTextTheWholeTextIsShownUnmarked() {
        for missing in [nil, "", "loved the Word"] as [String?] {
            let part = RememberedPart(john, missing)
            XCTAssertFalse(part.isFound, String(describing: missing))
            XCTAssertEqual(john, part.short, String(describing: missing))
            XCTAssertEqual(part.start, part.end, String(describing: missing))
        }
    }
}
