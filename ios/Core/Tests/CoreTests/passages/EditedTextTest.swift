import Core
import XCTest

final class EditedTextTest: XCTestCase {
    private let verse = "For God so loved the world"

    func testTheTranslationsTextIsThePassagesTextUntilChangedByHand() {
        let text = EditedText().arrived(verse)
        XCTAssertEqual(verse, text.text)
        XCTAssertFalse(text.canPutBack)

        let changed = text.open().typed("\(verse), that he gave")
        XCTAssertEqual("\(verse), that he gave", changed.text)
        XCTAssertTrue(changed.canPutBack)
    }

    func testTypingTheTranslationsTextAgainIsNoHandChange() {
        let text = EditedText().arrived(verse).open().typed("For God").typed(verse)
        XCTAssertNil(text.own)
        XCTAssertFalse(text.canPutBack)
    }

    func testPuttingBackReturnsTheTranslationsTextAndKeepsTheFieldOpen() {
        let text = EditedText().arrived(verse).open().typed("Something else").putBack()
        XCTAssertEqual(verse, text.text)
        XCTAssertTrue(text.editing)
        XCTAssertFalse(text.canPutBack)
    }

    func testAHandChangeStaysWhenTheTranslationsTextComesLater() {
        let text = EditedText().open().typed("My words").arrived(verse)
        XCTAssertEqual("My words", text.text)
        XCTAssertTrue(text.canPutBack)
    }

    func testAHandChangeEqualToTheTextThatComesIsDropped() {
        let text = EditedText().open().typed(verse).arrived(verse)
        XCTAssertNil(text.own)
        XCTAssertEqual(verse, text.text)
    }

    func testNothingToPutBackWhileTheTranslationsTextHasNotCome() {
        let text = EditedText().open().typed("My words")
        XCTAssertFalse(text.canPutBack)
        XCTAssertTrue(text.ready)
    }

    func testAnEmptiedTextCannotBeAdded() {
        XCTAssertFalse(EditedText().arrived(verse).open().typed("  ").ready)
        XCTAssertFalse(EditedText().ready)
        XCTAssertTrue(EditedText().arrived(verse).ready)
    }

    func testDoneClosesTheFieldAndKeepsTheText() {
        let text = EditedText().arrived(verse).open().typed("Mine").done()
        XCTAssertFalse(text.editing)
        XCTAssertEqual("Mine", text.text)
    }

    func testTheTranslationsTextComesFoldedSoTheFieldOpeningItIsNoHandChange() {
        let text = EditedText().arrived("God so\u{00A0}loved\nthe world").open()
        let field = text.text ?? ""

        XCTAssertEqual("God so loved the world", field)
        XCTAssertFalse(text.typed(field).canPutBack)
    }

    func testAHandChangeOrOwnWordsAreTypedByHandSoAnotherAddressAsksFirst() {
        XCTAssertTrue(EditedText().arrived(verse).open().typed("\(verse), that he gave").typedByHand)
        XCTAssertTrue(EditedText(editing: true).typed("My own words").typedByHand)
    }

    func testTheTranslationsTextOrAnEmptyFieldIsNotTypedByHand() {
        XCTAssertFalse(EditedText().typedByHand)
        XCTAssertFalse(EditedText().arrived(verse).open().typedByHand)
        XCTAssertFalse(EditedText().arrived(verse).open().typed("Mine").typed(verse).typedByHand)
        XCTAssertFalse(EditedText(editing: true).typed("").typedByHand)
        XCTAssertFalse(EditedText().arrived(verse).open().typed("   ").typedByHand)
        XCTAssertFalse(EditedText().arrived(verse).open().typed("Mine").putBack().typedByHand)
    }
}
