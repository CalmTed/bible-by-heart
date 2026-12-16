import Core
import XCTest

final class EntranceTest: XCTestCase {
    func testBarsStartEmptyAndEndWhole() {
        for i in 0..<7 {
            XCTAssertEqual(0, Entrance.grown(0, index: i, count: 7))
            XCTAssertEqual(1, Entrance.grown(1, index: i, count: 7))
        }
    }

    func testEachBarIsBehindTheOneBeforeItWhileGrowing() {
        let shown: Float = 0.4
        for i in 1..<7 {
            XCTAssertLessThan(Entrance.grown(shown, index: i, count: 7), Entrance.grown(shown, index: i - 1, count: 7), "bar \(i)")
        }
    }

    func testABarNeverShrinksAsTheGrowthGoesOn() {
        for i in 0..<7 {
            var last: Float = 0
            for step in 0...100 {
                let grown = Entrance.grown(Float(step) / 100, index: i, count: 7)
                XCTAssertGreaterThanOrEqual(grown, last)
                last = grown
            }
        }
    }

    func testASpringPassingItsEndDoesNotGrowABarPastWhole() {
        XCTAssertEqual(1, Entrance.grown(1.08, index: 0, count: 7))
    }

    func testALoneBarGrowsWithTheWhole() {
        XCTAssertEqual(0.5, Entrance.grown(0.5 / 1.6, index: 0, count: 1), accuracy: 0.0001)
        XCTAssertEqual(1, Entrance.grown(1, index: 0, count: 1))
    }
}
