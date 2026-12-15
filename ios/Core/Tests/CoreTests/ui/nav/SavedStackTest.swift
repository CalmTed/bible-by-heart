import Core
import XCTest

final class SavedStackTest: XCTestCase {
    private func make(_ saved: SavedScreen) -> SavedScreen? {
        saved.kind == "unknown" ? nil : saved
    }

    func testTheStackComesBackBottomFirstWithEachScreensStateAndViews() {
        let screens = [
            SavedScreen(kind: "home"),
            SavedScreen(
                kind: "passage",
                state: JsonObject([("id", .string("p1")), ("page", .integer(2))]),
                views: JsonObject([("list", .decimal(120.5))])
            ),
        ]
        XCTAssertEqual(screens, SavedStack.restore(SavedStack.save(screens), create: make))
    }

    func testAKindTheAppDoesNotKnowRestoresNothing() {
        let saved = SavedStack.save([SavedScreen(kind: "home"), SavedScreen(kind: "unknown")])
        XCTAssertNil(SavedStack.restore(saved, create: make))
    }

    func testAnEmptyOrDamagedSaveRestoresNothing() {
        XCTAssertNil(SavedStack.restore(SavedStack.save([]), create: make))
        XCTAssertNil(SavedStack.restore("", create: make))
        XCTAssertNil(SavedStack.restore("[{\"state\":{}}]", create: make))
        XCTAssertNil(SavedStack.restore("{\"kind\":\"home\"}", create: make))
    }

    func testAScreenSavedWithoutStateGetsEmptyState() {
        let restored = SavedStack.restore("[{\"kind\":\"home\"}]", create: make)
        XCTAssertEqual([SavedScreen(kind: "home")], restored)
    }
}
