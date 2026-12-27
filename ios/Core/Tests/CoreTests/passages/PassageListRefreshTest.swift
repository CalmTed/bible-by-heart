import Core
import XCTest

final class PassageListRefreshTest: XCTestCase {
    private let hope = Tag(id: "hope", updatedAt: 1, name: "Hope")

    private func listed(
        _ id: String,
        _ address: Address? = nil,
        level: PassageLevel = .one,
        trainedAt: Int64? = nil,
        tagIds: [String] = [],
        tagNames: [String] = [],
        wholeText: Bool = false
    ) throws -> ListedPassage {
        ListedPassage(
            id: id, address: try address ?? addr(42, 3, 16), title: "", interfaceTitle: "", text: "", tagNames: tagNames, tagIds: tagIds,
            archived: false, translationId: nil, wholeText: wholeText, level: level, maxLevel: level,
            createdAt: 1, trained: trainedAt.map { LastTrained(at: $0, day: LocalDate(epochDay: 0)) }
        )
    }

    func testAFreshReadBringsTheTrainingOfAnotherScreen() throws {
        let shown = [try listed("j", level: .one, trainedAt: nil)]
        let fresh = [try listed("j", level: .three, trainedAt: 900)]

        let refreshed = PassageList.refreshed(fresh, shown: shown, pending: [], storingWholeText: [], tag: hope)

        XCTAssertEqual([try listed("j", level: .three, trainedAt: 900)], refreshed)
    }

    func testASwipeChangeNotStoredYetIsMadeAgainOnTheFreshRead() throws {
        let shown = [try listed("j")]
        let fresh = [try listed("j")]

        let refreshed = PassageList.refreshed(
            fresh, shown: shown, pending: [("j", .tagged(tagId: "hope", on: true))], storingWholeText: [], tag: hope
        )

        XCTAssertEqual(["hope"], refreshed.first?.tagIds)
        XCTAssertEqual(["Hope"], refreshed.first?.tagNames)
    }

    func testADeletionNotStoredYetStaysDeletedOnTheFreshRead() throws {
        let fresh = [try listed("j"), try listed("g", try addr(0, 1, 1))]

        let refreshed = PassageList.refreshed(fresh, shown: [], pending: [("j", .removed)], storingWholeText: [], tag: hope)

        XCTAssertEqual(["g"], refreshed.map(\.id))
    }

    func testAWholeTextChoiceStillBeingStoredIsKeptOnTheFreshRead() throws {
        let shown = [try listed("j", wholeText: true), try listed("g", try addr(0, 1, 1), wholeText: true)]
        let fresh = [try listed("j"), try listed("g", try addr(0, 1, 1))]

        let refreshed = PassageList.refreshed(fresh, shown: shown, pending: [], storingWholeText: ["j"], tag: hope)

        XCTAssertEqual(true, refreshed.first { $0.id == "j" }?.wholeText)
        XCTAssertEqual(false, refreshed.first { $0.id == "g" }?.wholeText)
    }

    func testAStoredChangeIsNotMadeTwiceWhenTheFreshReadHasIt() throws {
        let fresh = [try listed("j", tagIds: ["hope"], tagNames: ["Hope"])]

        let refreshed = PassageList.refreshed(
            fresh, shown: fresh, pending: [("j", .tagged(tagId: "hope", on: true))], storingWholeText: [], tag: hope
        )

        XCTAssertEqual(["hope"], refreshed.first?.tagIds)
        XCTAssertEqual(["Hope"], refreshed.first?.tagNames)
    }
}
