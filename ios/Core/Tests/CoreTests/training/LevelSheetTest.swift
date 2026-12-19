import Core
import XCTest

final class LevelSheetTest: XCTestCase {
    private func asked(_ reached: PassageLevel) throws -> AskedTest {
        AskedTest(
            planned: PlannedTest(passageId: "john", level: .l10, question: TestQuestion()), prompt: "text", options: ["A"], right: 0,
            standing: LevelStanding(
                passage: try GeneratorFixtures.passage("john", Address(book: 42, startChapter: 3, startVerse: 16), maxLevel: reached),
                perfectRun: 0),
            whole: WholeText.of("text", nil)
        )
    }

    func testOnlyLevelsEarnedAndAskedCanBePicked() throws {
        XCTAssertEqual(.one, LevelSheet.pickable(try asked(.one), developerMode: false))
        XCTAssertEqual(.two, LevelSheet.pickable(try asked(.two), developerMode: false))
        XCTAssertEqual(TrainingPlan.highestAsked, LevelSheet.pickable(try asked(.five), developerMode: false))
    }

    func testDeveloperModePicksEveryLevelASessionAsksAt() throws {
        XCTAssertEqual(TrainingPlan.highestAsked, LevelSheet.pickable(try asked(.one), developerMode: true))
    }
}
