import Core
import XCTest

final class AddressPickerAddTest: XCTestCase {
    private let ruth = 7
    private let john = 42
    private let kjv = ShippedTranslations.kjv
    private let english = BookNameLanguage.english

    func testAPickedVerseCanBeAdded() throws {
        let pick = AddressPick().with(book: john).with(chapter: 3).tap(16)
        XCTAssertEqual(try Address(book: john, startChapter: 3, startVerse: 16), AddressPickerAdd.addable(pick, kjv, english))
    }

    func testNothingPickedCannotBeAdded() {
        XCTAssertNil(AddressPickerAdd.addable(AddressPick().with(book: john).with(chapter: 3), kjv, english))
    }

    func testAPickTooLongToLearnCannotBeAdded() {
        // Ruth has 85 verses in four chapters: from 1:1 into chapter 3 is over half the book.
        var pick = AddressPick().with(book: ruth).with(chapter: 1).tap(1)
        for _ in 0..<2 { pick = pick.goOn(Numbering.kjv) }
        XCTAssertNil(AddressPickerAdd.addable(pick.tap(1), kjv, english))
    }
}
