import Core
import XCTest

final class HomePictureTest: XCTestCase {
    private let line: UInt32 = 0xFF12_3456

    func testTheCrownOfThornsStandsFromPalmSundayToGoodFriday() throws {
        XCTAssertEqual(.sword, HomePicture.kind(try LocalTimes.date("2027-03-20")))
        XCTAssertEqual(.crown, HomePicture.kind(try LocalTimes.date("2027-03-21")))
        XCTAssertEqual(.crown, HomePicture.kind(try LocalTimes.date("2027-03-26")))
    }

    func testTheTombIsClosedOnTheSaturdayAndOpenFromEasterSundayToTheNextSaturday() throws {
        XCTAssertEqual(.closedTomb, HomePicture.kind(try LocalTimes.date("2027-03-27")))
        XCTAssertEqual(.openTomb, HomePicture.kind(try LocalTimes.date("2027-03-28")))
        XCTAssertEqual(.openTomb, HomePicture.kind(try LocalTimes.date("2027-04-03")))
        XCTAssertEqual(.sword, HomePicture.kind(try LocalTimes.date("2027-04-04")))
    }

    func testDecemberShowsTheMangerAndTheDaysOutsideASeasonTheSword() throws {
        XCTAssertEqual(.manger, HomePicture.kind(try LocalTimes.date("2026-12-01")))
        XCTAssertEqual(.manger, HomePicture.kind(try LocalTimes.date("2026-12-31")))
        XCTAssertEqual(.sword, HomePicture.kind(try LocalTimes.date("2026-11-30")))
        XCTAssertEqual(.sword, HomePicture.kind(try LocalTimes.date("2027-01-01")))
        XCTAssertEqual(.sword, HomePicture.kind(try LocalTimes.date("2027-07-15")))
    }

    func testEachKindDrawsItsOwnPicture() {
        XCTAssertEqual(Manger.width, HomePicture.of(.manger, trainedToday: true, lineColor: line).width)
        XCTAssertEqual(CrownOfThorns.width, HomePicture.of(.crown, trainedToday: true, lineColor: line).width)
        XCTAssertEqual(
            Tomb.of(open: true, trainedToday: true, lineColor: line), HomePicture.of(.openTomb, trainedToday: true, lineColor: line))
        XCTAssertEqual(Sword.width, HomePicture.of(.sword, trainedToday: true, lineColor: line).width)
    }

    func testATrainedDayShowsTheSwordInColorWithNoOutline() {
        let shapes = Sword.of(trainedToday: true, lineColor: line).shapes
        XCTAssertEqual(4, shapes.count)
        XCTAssertTrue(shapes.allSatisfy { if case .linear? = $0.fill { $0.stroke == nil } else { false } })
    }

    func testADayNotTrainedYetShowsOnlyTheSwordsOutlineInTheLineColor() {
        let colored = Sword.of(trainedToday: true, lineColor: line).shapes
        let shapes = Sword.of(trainedToday: false, lineColor: line).shapes
        XCTAssertEqual(colored.map(\.d), shapes.map(\.d))
        XCTAssertTrue(shapes.allSatisfy { $0.fill == nil && $0.stroke == line && $0.strokeWidth == 2 })
    }
}
