import Core
import XCTest

final class TagChoiceTest: XCTestCase {
    private typealias Offered = TagChoice.Offered

    private let gospel = Tag(id: "g", updatedAt: 1, name: "Gospel")
    private let love = Tag(id: "l", updatedAt: 1, name: "Love")
    private let archive = Tag(id: "a", updatedAt: 1, name: Tag.archivedName)
    private let gone = Tag(id: "x", updatedAt: 1, deleted: true, name: "Gone")
    private var saved: [Tag] { [gospel, archive, love, gone] }

    func testEverySavedTagButTheArchiveIsOfferedInItsOrderThePassagesOnesChosen() {
        XCTAssertEqual(
            [Offered(id: "g", name: "Gospel", chosen: false), Offered(id: "l", name: "Love", chosen: true)],
            TagChoice(chosenIds: ["l"]).offered(saved)
        )
    }

    func testATapPutsATagOnAndASecondTapTakesItOffWithoutMovingIt() {
        let on = TagChoice().switched("l")
        XCTAssertEqual(["l"], on.chosenIds)
        XCTAssertEqual(["Gospel", "Love"], on.offered(saved).map(\.name))
        XCTAssertEqual(TagChoice(), on.switched("l"))
    }

    func testATypedTagComesAfterTheSavedOnesChosenTrimmedAndCut() {
        let typed = TagChoice().typed("  Hope for the hard days ahead  ", saved)
        XCTAssertEqual(["Hope for the hard da"], typed.newNames)
        XCTAssertEqual(Offered(id: nil, name: "Hope for the hard da", chosen: true), typed.offered(saved).last)
    }

    func testTheCutNeverSplitsACharacterOfTwoUnits() {
        let typed = TagChoice().typed("Nineteen letters ok🙏 after", saved)
        XCTAssertEqual(["Nineteen letters ok"], typed.newNames)
    }

    func testATypedNameOfASavedTagChoosesItInsteadOfMakingASecond() {
        let typed = TagChoice().typed("love", saved)
        XCTAssertEqual(TagChoice(chosenIds: ["l"]), typed)
        XCTAssertEqual(typed, typed.typed("LOVE", saved))
    }

    func testABlankNameTheArchiveOrANameTypedTwiceChangesNothing() {
        let choice = TagChoice(newNames: ["Hope"])
        XCTAssertEqual(choice, choice.typed("   ", saved))
        XCTAssertEqual(choice, choice.typed("archived", saved))
        XCTAssertEqual(choice, choice.typed("hope", saved))
    }

    func testADeletedTagsNameMakesANewTag() {
        XCTAssertEqual(["Gone"], TagChoice().typed("Gone", saved).newNames)
    }

    func testANewTagTakenOffIsGone() {
        XCTAssertEqual(TagChoice(), TagChoice(newNames: ["Hope"]).dropped("Hope"))
    }

    func testAChosenTagNoLongerSavedIsNotOffered() {
        XCTAssertEqual([false, false], TagChoice(chosenIds: ["x"]).offered(saved).map(\.chosen))
    }

    func testAPassageIsArchivedWhileItCarriesAnArchiveTagUnlessThePersonChoseOtherwise() {
        XCTAssertFalse(TagChoice(chosenIds: ["l"]).archived(saved))
        XCTAssertTrue(TagChoice(chosenIds: ["l", "a"]).archived(saved))
        XCTAssertFalse(TagChoice(chosenIds: ["l", "a"], archive: false).archived(saved))
        XCTAssertTrue(TagChoice(archive: true).archived(saved))
        // A tag named like the archive is known only once the saved tags are there.
        XCTAssertFalse(TagChoice(chosenIds: ["a"]).archived([]))
    }

    func testArchivingAndTakingOutAgainComesBackToNoChange() {
        let kept = TagChoice(chosenIds: ["l"])
        let archived = kept.archivedAs(true, saved)
        XCTAssertEqual(true, archived.archive)
        XCTAssertTrue(archived.archived(saved))
        XCTAssertEqual(kept, archived.archivedAs(false, saved))

        let inArchive = TagChoice(chosenIds: ["l", "a"])
        XCTAssertEqual(false, inArchive.archivedAs(false, saved).archive)
        XCTAssertEqual(inArchive, inArchive.archivedAs(false, saved).archivedAs(true, saved))
        XCTAssertEqual(inArchive, inArchive.archivedAs(true, saved))
    }

    func testTheChoiceComesBackFromAScreensSavedState() {
        for choice in [TagChoice(), TagChoice(chosenIds: ["g", "l"], newNames: ["Hope"], archive: true), TagChoice(archive: false)] {
            var state = JsonObject()
            choice.write(into: &state)
            XCTAssertEqual(choice, TagChoice.read(state))
        }
        XCTAssertEqual(TagChoice(), TagChoice.read(JsonObject()))
    }
}
