import Core
import XCTest

final class SeededRandomTest: XCTestCase {
    private func random(_ testCase: JsonValue) throws -> SeededRandom {
        let seed = try testCase.int64("seed")
        switch try testCase.string("seedKind") {
        case "int": return SeededRandom(seed: Int32(seed))
        default: return SeededRandom(seed: seed)
        }
    }

    func testDrawsWhatKotlinsRandomDrawsFromTheSameSeed() throws {
        for testCase in try Fixtures.cases("random") {
            let random = try random(testCase)
            let seed = try testCase.int64("seed")
            let ints = try testCase.array("ints").map { try $0.integer() }
            XCTAssertEqual(ints, ints.map { _ in Int64(random.nextInt()) }, "ints of seed \(seed)")
            for draw in try testCase.array("below") {
                let until = try draw.int("until")
                XCTAssertEqual(try draw.int("value"), random.nextInt(until: until), "below \(until), seed \(seed)")
            }
            for draw in try testCase.array("between") {
                let from = try draw.int("from")
                let until = try draw.int("until")
                XCTAssertEqual(
                    try draw.int("value"), random.nextInt(from: from, until: until),
                    "\(from)..<\(until), seed \(seed)"
                )
            }
            for expected in try testCase.array("doubles") {
                XCTAssertEqual(try expected.number(), random.nextDouble(), "double of seed \(seed)")
            }
            for expected in try testCase.array("floats") {
                XCTAssertEqual(try expected.number(), Double(random.nextFloat()), "float of seed \(seed)")
            }
            for expected in try testCase.array("booleans") {
                XCTAssertEqual(try expected.boolean(), random.nextBoolean(), "boolean of seed \(seed)")
            }
            let shuffled = try testCase.array("shuffled").map { Int(try $0.integer()) }
            XCTAssertEqual(shuffled, Array(0..<10).shuffled(by: random), "shuffle of seed \(seed)")
            XCTAssertEqual(try testCase.int("picked"), [10, 20, 30, 40, 50].randomElement(by: random), "pick of seed \(seed)")
        }
    }

    func testTheSameSeedGivesTheSameNumbers() {
        let first = SeededRandom(seed: Int32(9))
        let second = SeededRandom(seed: Int32(9))
        XCTAssertEqual((0..<20).map { _ in first.nextInt(until: 1000) }, (0..<20).map { _ in second.nextInt(until: 1000) })
    }

    func testDrawsStayInTheirRange() {
        let random = SeededRandom(seed: Int64(77))
        for _ in 0..<2000 {
            XCTAssert((0..<7).contains(random.nextInt(until: 7)))
            XCTAssert((-3..<4).contains(random.nextInt(from: -3, until: 4)))
            let double = random.nextDouble()
            XCTAssert(double >= 0 && double < 1)
        }
    }
}
