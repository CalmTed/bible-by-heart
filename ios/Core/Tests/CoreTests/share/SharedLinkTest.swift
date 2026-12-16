import Core
import Foundation
import XCTest

final class SharedLinkTest: XCTestCase {
    func testCarriesTheSharedTextWholeThroughTheLink() throws {
        let shared = "“For God so loved” & more = 100% + #1?\n\nJohn 3:16 ESV\nhttps://www.bible.com/bible/59/JHN.3.16?a=1&b=2"
        let url = try XCTUnwrap(SharedLink.url(shared))
        XCTAssertEqual("bbh", url.scheme)
        XCTAssertEqual(shared, SharedLink.text(url))
    }

    func testCarriesUkrainianTextWhole() throws {
        let shared = "Лк 2:22: «А коли сповнились дні очищення їх» (Огієнко)"
        XCTAssertEqual(shared, SharedLink.text(try XCTUnwrap(SharedLink.url(shared))))
    }

    func testMakesNoLinkForBlankText() {
        XCTAssertNil(SharedLink.url("  \n "))
    }

    func testReadsNoTextFromAnotherLink() throws {
        XCTAssertNil(SharedLink.text(try XCTUnwrap(URL(string: "bbh://other?text=hello"))))
        XCTAssertNil(SharedLink.text(try XCTUnwrap(URL(string: "https://share?text=hello"))))
        XCTAssertNil(SharedLink.text(try XCTUnwrap(URL(string: "bbh://share"))))
        XCTAssertNil(SharedLink.text(try XCTUnwrap(URL(string: "bbh://share?text=%20"))))
    }
}
