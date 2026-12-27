import Core
import XCTest

final class OpenLevelsTest: XCTestCase {
    func testWithoutDeveloperModeOnlyTheEarnedLevelsAreOpen() {
        for earned in PassageLevel.allCases {
            XCTAssertEqual(min(earned, TrainingPlan.highestAsked), OpenLevels.highest(earned, developerMode: false))
        }
    }

    func testDeveloperModeOpensEveryLevelASessionAsksAtWhateverWasEarned() {
        for earned in PassageLevel.allCases {
            XCTAssertEqual(TrainingPlan.highestAsked, OpenLevels.highest(earned, developerMode: true))
        }
    }
}
