import Core
import XCTest

final class PassageHomesTest: XCTestCase {
    private let homes = PassageHomes(["a": "b", "b": "c", "x": "y", "loop1": "loop2", "loop2": "loop1"])

    func testAJoinedPassagesTestsCountWhereItsJoinsEnd() {
        XCTAssertEqual("c", homes.of("a"))
        XCTAssertEqual("c", homes.of("c"))
        XCTAssertEqual("y", homes.of("x"))
        XCTAssertEqual("alone", homes.of("alone"))
    }

    func testALoopOfJoinsEndsWhereItWouldComeBack() {
        XCTAssertEqual("loop2", homes.of("loop1"))
    }

    func testThePassagesWhoseTestsCountInOneAreItsMembers() {
        XCTAssertEqual(["c", "alone", "a", "b"], homes.members(["c", "alone"]))
        XCTAssertEqual(["c": ["c", "a", "b"], "y": ["y", "x"]], homes.groups().filter { !$0.key.hasPrefix("loop") })
    }
}
