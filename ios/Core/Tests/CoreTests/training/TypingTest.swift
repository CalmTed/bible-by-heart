import Core
import XCTest

final class TypingTest: XCTestCase {
    private let typing = Typing("In the beginning God created the heaven - and the earth.")
    private let checked = Typing("In the beginning God created the heaven - and the earth.", cuts: 5)

    func testTheRowOffersThePassagesOwnWordsFromHereOnThatStartWithWhatIsTyped() {
        XCTAssertEqual(["the"], typing.row("In the beginning God created th"))
        XCTAssertEqual(["heaven"], typing.row("In the beginning God created h"))
        XCTAssertEqual(["created"], typing.row("In the beginning God c"))
        XCTAssertTrue(typing.row("In the beginning God created the heaven - and the earth. In").isEmpty)
    }

    func testTheRowOffersEachWordOnceTheLikestFirst() {
        XCTAssertEqual(["the", "then"], Typing("in the heaven and then the earth").row("in th"))
    }

    func testTheRowIsEmptyBeforeAWordIsStartedAndOnceItIsTypedOut() {
        XCTAssertTrue(typing.row("").isEmpty)
        XCTAssertTrue(typing.row("In the ").isEmpty)
        XCTAssertTrue(typing.row("In the").isEmpty)
        XCTAssertEqual(["the"], typing.row("In th"))
    }

    func testTheRowForgivesCaseAndLookalikes() {
        XCTAssertEqual(["Господь"], Typing("Господь мій Пастир").row("гос"))
        XCTAssertEqual(["created"], typing.row("In the beginning God CREА"))
    }

    func testARightWordGoesInAsThePassageWritesItWithASpace() {
        XCTAssertTrue(typing.isRight("In the beg", "beginning"))
        XCTAssertEqual("In the beginning ", typing.take("In the beg", "BEGINNING"))
    }

    func testALoneMarkComesAlongWithTheWordBeforeIt() {
        XCTAssertEqual("In the beginning God created the heaven - ", typing.take("In the beginning God created the he", "heaven"))
    }

    func testAWordTakenWhereAnotherStandsIsWrong() {
        XCTAssertFalse(typing.isRight("In the beginning God created th", "heaven"))
        XCTAssertEqual("In the beginning God created heaven ", typing.take("In the beginning God created th", "heaven"))
    }

    func testFittingCountsTheTypedLettersThatMatchTheStart() {
        XCTAssertEqual(6, typing.fitting("In the"))
        XCTAssertEqual(8, typing.fitting("In the bx"))
        XCTAssertEqual(5, typing.fitting("IN thx"))
        XCTAssertEqual(0, typing.fitting("x"))
    }

    func testFittingForgivesPunctuationLeftOutOrAdded() {
        let typing = Typing("Behold, the days come - saith the Lord.")
        XCTAssertEqual(10, typing.fitting("Behold the"))
        XCTAssertEqual(12, typing.fitting("Behold, the,"))
        XCTAssertEqual(20, typing.fitting("Behold the days come"))
        XCTAssertEqual(26, typing.fitting("Behold the days come saith"))
        XCTAssertEqual(6, typing.fitting("Behold,the"))
    }

    func testTheTextIsDoneWhenTheWholeOfItIsTypedPunctuationForgiven() {
        XCTAssertFalse(typing.done("In the beginning God created the heaven - and the"))
        XCTAssertTrue(typing.done("in the beginning God created the heaven and the earth"))
    }

    func testTheWordBeingTypedIsCountedBySpaces() {
        XCTAssertEqual(0, typing.at(""))
        XCTAssertEqual(1, typing.at("In t"))
        XCTAssertEqual(2, typing.at("In the "))
    }

    func testACheckedTypingHasNoRow() {
        XCTAssertFalse(typing.checked)
        XCTAssertTrue(checked.checked)
        XCTAssertTrue(checked.row("In th").isEmpty)
    }

    func testACutKeepsTheRightPartAndAddsTheNextLetter() {
        XCTAssertEqual("In the be", checked.cut("In the bx"))
        XCTAssertEqual("In the be", checked.cut("in THE bx and more"))
        XCTAssertEqual("I", checked.cut(""))
        XCTAssertEqual("I", checked.cut("On"))
    }

    func testACutSkipsSpacesAndMarksOnTheWayToTheNextLetter() {
        XCTAssertEqual("In the b", checked.cut("In the"))
        XCTAssertEqual("In the beginning God created the heaven - and t", checked.cut("In the beginning God created the heaven and"))
    }

    func testACutOfTheWholeTextIsTheWholeText() {
        XCTAssertEqual(
            "In the beginning God created the heaven - and the earth.",
            checked.cut("In the beginning God created the heaven - and the earth.")
        )
    }

    func testTheWrongWordIsTheFirstThatIsNotThePassages() {
        XCTAssertEqual(Typing.WrongWord(2, "beginnin"), checked.wrongWord("In the beginnin God"))
        XCTAssertEqual(Typing.WrongWord(2, nil), checked.wrongWord("In the"))
        XCTAssertEqual(Typing.WrongWord(1, "tha"), checked.wrongWord("In tha beginning"))
        XCTAssertEqual(Typing.WrongWord(0, nil), checked.wrongWord(""))
        XCTAssertEqual(Typing.WrongWord(10, "More"), checked.wrongWord("In the beginning God created the heaven - and the earth. More"))
    }

    func testALoneMarkLeftOutDoesNotMoveTheWrongWord() {
        XCTAssertEqual(Typing.WrongWord(10, "erth"), checked.wrongWord("In the beginning God created the heaven and the erth"))
        XCTAssertEqual(Typing.WrongWord(9, "tha"), checked.wrongWord("In the beginning God created the heaven - - and tha earth"))
    }
}
