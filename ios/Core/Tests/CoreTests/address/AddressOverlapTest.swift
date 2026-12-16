import Core
import XCTest

final class AddressOverlapTest: XCTestCase {
    private let john = 42

    func testAVerseInsideARangeSharesVerses() throws {
        XCTAssertTrue(try addr(john, 3, 16).sharesVerse(with: try addr(john, 3, 1, 3, 21)))
        XCTAssertTrue(try addr(john, 3, 1, 3, 21).sharesVerse(with: try addr(john, 3, 16)))
    }

    func testRangesThatTouchOnlyAtOneVerseShareIt() throws {
        XCTAssertTrue(try addr(john, 3, 1, 3, 5).sharesVerse(with: try addr(john, 3, 5, 3, 9)))
    }

    func testAdjacentVersesAndOtherBooksDoNotShare() throws {
        XCTAssertFalse(try addr(john, 3, 1, 3, 5).sharesVerse(with: try addr(john, 3, 6, 3, 9)))
        XCTAssertFalse(try addr(john, 3, 16).sharesVerse(with: try addr(john, 3, 17)))
        XCTAssertFalse(try addr(john, 3, 16).sharesVerse(with: try addr(john - 1, 3, 16)))
    }

    func testARangeAcrossChaptersSharesTheVersesOfBothChapters() throws {
        let across = try addr(john, 3, 36, 4, 2)
        XCTAssertTrue(across.sharesVerse(with: try addr(john, 4, 1)))
        XCTAssertTrue(across.sharesVerse(with: try addr(john, 3, 36)))
        XCTAssertFalse(across.sharesVerse(with: try addr(john, 4, 3)))
        XCTAssertFalse(across.sharesVerse(with: try addr(john, 3, 35)))
    }
}
