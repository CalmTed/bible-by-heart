import Core
import XCTest

final class AddressPickTest: XCTestCase {
    private let ruth = 7
    private let psalms = 18
    private let john = 42
    private let jude = 64
    private let kjv = Numbering.kjv
    private var john3: AddressPick { AddressPick().with(book: john).with(chapter: 3) }

    func testStepsGoFromBookToChapterToVerse() {
        XCTAssertEqual(.book, AddressPick().step)
        XCTAssertEqual(.chapter, AddressPick().with(book: john).step)
        XCTAssertEqual(.verse, john3.step)
    }

    func testOneTapPicksOneVerse() throws {
        let pick = john3.tap(16)
        XCTAssertEqual(try addr(john, 3, 16), pick.address)
        XCTAssertEqual(.end, pick.mark(16))
        XCTAssertEqual(.unmarked, pick.mark(17))
    }

    func testATapOnALaterVerseMakesTheRange() throws {
        let pick = john3.tap(16).tap(18)
        XCTAssertEqual(try addr(john, 3, 16, 3, 18), pick.address)
        XCTAssertEqual([.unmarked, .end, .inside, .end, .unmarked], (15...19).map(pick.mark))
    }

    func testAPickOfAnAddressShowsItPickedInTheChapterItEndsIn() throws {
        let verse = try addr(john, 3, 16)
        XCTAssertEqual(verse, AddressPick.of(verse).address)
        XCTAssertEqual(3, AddressPick.of(verse).chapter)
        let across = try addr(john, 3, 35, 4, 2)
        let pick = AddressPick.of(across)
        XCTAssertEqual(across, pick.address)
        XCTAssertEqual(4, pick.chapter)
        XCTAssertEqual(.end, pick.mark(2))
        XCTAssertEqual(.inside, pick.mark(1))
        XCTAssertTrue(pick.fits(kjv))
    }

    func testATapOnAnEarlierVerseMovesTheStart() throws {
        XCTAssertEqual(try addr(john, 3, 14), john3.tap(16).tap(14).address)
    }

    func testATapOnTheOnlyPickedVerseUnpicksIt() {
        XCTAssertNil(john3.tap(16).tap(16).address)
    }

    func testATapAfterARangeStartsAgainFromTheVerseTapped() throws {
        XCTAssertEqual(try addr(john, 3, 17), john3.tap(16).tap(18).tap(17).address)
        XCTAssertEqual(try addr(john, 3, 30), john3.tap(16).tap(18).tap(30).address)
    }

    func testGoingOnKeepsTheStartAndARangeEndsInTheNextChapter() throws {
        XCTAssertFalse(john3.canGoOn(kjv))
        let next = john3.tap(34).goOn(kjv)
        XCTAssertEqual(4, next.chapter)
        XCTAssertEqual(try addr(john, 3, 34), next.address)
        let range = next.tap(2)
        XCTAssertEqual(try addr(john, 3, 34, 4, 2), range.address)
        XCTAssertEqual(.end, range.mark(2))
        XCTAssertEqual(.inside, range.mark(1))
    }

    func testGoingOnAfterARangeKeepsOnlyItsStartSoATapEndsTheRangeInTheNextChapter() throws {
        let range = john3.tap(16).tap(18).goOn(kjv).tap(2)
        XCTAssertEqual(try addr(john, 3, 16, 4, 2), range.address)
    }

    func testTheLastChapterHasNoNextOne() {
        let last = AddressPick().with(book: john).with(chapter: kjv.chapterCount(john)).tap(1)
        XCTAssertFalse(last.canGoOn(kjv))
        XCTAssertEqual(last, last.goOn(kjv))
    }

    func testBackGoesToTheChapterBeforeWhenThePickWentOnThenToChaptersThenToBooks() {
        let went = john3.tap(34).goOn(kjv).tap(2)
        let back = went.back()
        XCTAssertEqual(AddressPick(book: john, chapter: 3, start: Verse(3, 34), end: Verse(4, 2)), back)
        XCTAssertEqual(.inside, back?.mark(35))
        XCTAssertEqual(AddressPick(book: john), back?.back())
        XCTAssertEqual(AddressPick(), AddressPick(book: john).back())
        XCTAssertNil(AddressPick().back())
    }

    func testChoosingAnotherChapterDropsThePick() {
        XCTAssertNil(john3.tap(16).with(chapter: 4).address)
    }

    func testOverFiveHundredVersesIsTooLong() {
        let psalm119 = AddressPick().with(book: psalms).with(chapter: 119)
        XCTAssertFalse(psalm119.tap(1).tap(176).tooLong(kjv))
        // Psalms 100:1 to 119:176 is far over 500 verses, though under half the book.
        var long = AddressPick().with(book: psalms).with(chapter: 100).tap(1)
        for _ in 0..<19 { long = long.goOn(kjv) }
        long = long.tap(176)
        XCTAssertGreaterThan(long.address?.verseCount(kjv) ?? 0, AddressPick.maxVerses)
        XCTAssertTrue(long.tooLong(kjv))
    }

    func testAcrossChaptersMoreThanHalfTheBookIsTooLong() {
        // Ruth has 85 verses in four chapters.
        let first = AddressPick().with(book: ruth).with(chapter: 1).tap(1)
        let half = first.goOn(kjv).tap(20)
        XCTAssertEqual(42, half.address?.verseCount(kjv))
        XCTAssertFalse(half.tooLong(kjv))
        let over = first.goOn(kjv).goOn(kjv).tap(1)
        XCTAssertEqual(46, over.address?.verseCount(kjv))
        XCTAssertTrue(over.tooLong(kjv))
    }

    func testAWholeShortChapterIsNotTooLongThoughOverHalfTheBook() {
        let whole = AddressPick().with(book: jude).with(chapter: 1).tap(1).tap(25)
        XCTAssertFalse(whole.tooLong(kjv))
    }

    func testAPickFitsOnlyAChapterAndVersesTheNumberingHas() {
        XCTAssertTrue(AddressPick().fits(kjv))
        XCTAssertTrue(john3.tap(34).goOn(kjv).tap(2).back()?.fits(kjv) == true)
        XCTAssertFalse(AddressPick(book: john, chapter: 22).fits(kjv))
        XCTAssertFalse(AddressPick(book: john, chapter: 3, start: Verse(3, 37)).fits(kjv))
        XCTAssertFalse(AddressPick(book: john, chapter: 3, start: Verse(3, 18), end: Verse(3, 16)).fits(kjv))
        XCTAssertFalse(AddressPick(book: john, chapter: 3, start: Verse(4, 1)).fits(kjv))
        XCTAssertFalse(AddressPick(book: 66).fits(kjv))
        XCTAssertFalse(AddressPick(chapter: 1).fits(kjv))
    }
}
