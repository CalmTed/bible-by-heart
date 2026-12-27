import XCTest

@testable import Core

final class TrainModeEditTest: XCTestCase {
    func testAModeThatShipsWithTheAppCannotBeDeleted() {
        XCTAssertFalse(TrainModeEdit.canDelete(TrainMode(id: "built", updatedAt: 1, name: "Daily", builtIn: true)))
    }

    func testAModeTheUserMadeCanBeDeleted() {
        XCTAssertTrue(TrainModeEdit.canDelete(TrainMode(id: "mine", updatedAt: 1, name: "Mine")))
    }

    func testTheSessionLengthsStartWithAllPassagesAndCoverFiveToNineteenTests() {
        XCTAssertNil(TrainModeEdit.lengths[0])
        XCTAssertEqual(Array(5...19), TrainModeEdit.lengths.dropFirst().compactMap { $0 })
        XCTAssertEqual(15, TrainModeEdit.lengths.count - 1)
    }

    func testTheDefaultSessionLengthIsOneOfTheLengthsOffered() {
        XCTAssertTrue(TrainModeEdit.lengths.contains(TrainMode.defaultSessionLength))
    }

    func testTheLevelsStartWithEachPassagesOwnLevelAndCoverFiveLevels() {
        XCTAssertNil(TrainModeEdit.levels[0])
        XCTAssertEqual(5, TrainModeEdit.levels.dropFirst().compactMap { $0 }.count)
    }

    func testIncludingATagAgainTakesItOffTheIncludedList() {
        let included = TrainModeEdit.toggleInclude(TrainMode(id: "m", updatedAt: 1, name: "Mine"), "faith")
        XCTAssertEqual(["faith"], included.includeTagIds)
        XCTAssertEqual([], TrainModeEdit.toggleInclude(included, "faith").includeTagIds)
    }

    func testATagIncludedIsTakenOffTheLeftOutList() {
        let included = TrainModeEdit.toggleInclude(TrainMode(id: "m", updatedAt: 1, name: "Mine", excludeTagIds: ["hope"]), "hope")
        XCTAssertEqual(["hope"], included.includeTagIds)
        XCTAssertEqual([], included.excludeTagIds)
    }

    func testATagLeftOutIsTakenOffTheIncludedList() {
        let left = TrainModeEdit.toggleExclude(TrainMode(id: "m", updatedAt: 1, name: "Mine", includeTagIds: ["love"]), "love")
        XCTAssertEqual([], left.includeTagIds)
        XCTAssertEqual(["love"], left.excludeTagIds)
        XCTAssertEqual([], TrainModeEdit.toggleExclude(left, "love").excludeTagIds)
    }

    func testTheEditorOffersLiveTagsAndThoseTheModeUsesButNeverTheArchive() {
        let live = Tag(id: "live", updatedAt: 0, name: "Faith")
        let used = Tag(id: "used", updatedAt: 0, name: "Hope")
        let unused = Tag(id: "unused", updatedAt: 0, name: "Love")
        let archive = Tag(id: "a", updatedAt: 0, name: Tag.archivedName)
        let mode = TrainMode(id: "m", updatedAt: 1, name: "Mine", excludeTagIds: ["used", "a"])
        XCTAssertEqual(
            ["live", "used"], TrainModeEdit.offered(mode, [live, used, unused, archive], live: [live, archive]).map(\.id))
    }

    func testAnEditorOpenedBeforeASyncStoresOnlyItsOwnChange() {
        let opened = TrainMode(id: "m", updatedAt: 1, name: "Mine", includeTagIds: ["a"])
        var synced = opened
        synced.updatedAt = 5
        synced.name = "Ours"
        synced.sessionLength = 12
        synced.excludeTagIds = ["x"]
        var edited = opened
        edited.enabled = false
        var expected = synced
        expected.enabled = false

        XCTAssertEqual(expected, TrainModeEdit.onto(opened: opened, edited: edited, stored: synced))
    }

    func testATagTheEditorIncludesLeavesTheLeftOutListASyncPutItOn() {
        let opened = TrainMode(id: "m", updatedAt: 1, name: "Mine")
        var synced = opened
        synced.updatedAt = 5
        synced.excludeTagIds = ["t", "x"]
        let stored = TrainModeEdit.onto(opened: opened, edited: TrainModeEdit.toggleInclude(opened, "t"), stored: synced)

        XCTAssertEqual(["t"], stored.includeTagIds)
        XCTAssertEqual(["x"], stored.excludeTagIds)
    }
}
