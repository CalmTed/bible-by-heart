import Core
import XCTest

final class AddedPassageTest: XCTestCase {
    func testAnAddedPassageComesBackFromAScreensSavedState() throws {
        let added = AddedPassage(
            "eng-kjv", ChosenPassage(try addr(18, 23, 1, 23, 6), "The LORD is my shepherd"),
            TagChoice(chosenIds: ["t1"], newNames: ["Hope"], archive: false), chosen: false
        )
        XCTAssertEqual(added, AddedPassage.read(added.write()))
    }

    func testEsvTextIsNotWrittenAsItIsKeptOnlyInItsCache() throws {
        let added = AddedPassage(TranslationText.esv, ChosenPassage(try addr(42, 3, 16), "For God so loved"), TagChoice())
        XCTAssertEqual(ChosenPassage(try addr(42, 3, 16), nil), AddedPassage.read(added.write())?.passage)
    }

    func testWhatMakesNoPassageReadsAsNone() {
        XCTAssertNil(AddedPassage.read(JsonObject()))
        XCTAssertNil(AddedPassage.read(JsonObject([("translation", .string("eng-kjv")), ("address", .array([.integer(99)]))])))
    }
}
