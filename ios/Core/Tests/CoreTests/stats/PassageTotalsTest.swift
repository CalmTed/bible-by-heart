import Core
import XCTest

final class PassageTotalsTest: XCTestCase {
    private let minute: Int64 = 60_000
    private func john316() throws -> Address { try addr(42, 3, 16) }
    private func john318() throws -> Address { try addr(42, 3, 18) }
    private func romans828() throws -> Address { try addr(44, 8, 28) }

    private func passage(_ id: String, _ address: Address? = nil, deleted: Bool = false) throws -> Passage {
        try Passage(id: id, updatedAt: 1, deleted: deleted, createdAt: 1, translationId: "kjv", address: try address ?? john316(), text: "")
    }

    private func john() throws -> Passage { try passage("john") }
    private var count = 0

    private func tested(
        passageId: String = "john",
        level: TestLevel = .l10,
        minutes: [Int64] = [1],
        wrongAddresses: [Address] = [],
        wrongPassageIds: [String] = [],
        wrongWords: [Int] = []
    ) -> HistoryEntry {
        var start: Int64 = 1_000_000
        let tries = minutes.map { m in
            defer { start += m * minute }
            return TestTry(startedAt: start, finishedAt: start + m * minute)
        }
        count += 1
        return HistoryEntry(
            id: "h\(count)", createdAt: start, sessionId: "s", passageId: passageId, level: level,
            tries: tries, question: TestQuestion(), errorCount: 3, wrongAddresses: wrongAddresses,
            wrongPassageIds: wrongPassageIds, wrongWords: wrongWords.map { WrongWord(index: $0, given: "x") }
        )
    }

    private func totals(_ history: HistoryEntry..., passages: [Passage]? = nil) throws -> PassageTotals {
        PassageTotals.of(try john(), history, try passages ?? [john()])
    }

    func testAPassageNeverTrainedHasNothing() throws {
        let totals = try self.totals()
        XCTAssertEqual(0, totals.timeMs)
        XCTAssertEqual(0, totals.tests)
        XCTAssertEqual(0, totals.averageTestMs)
        XCTAssertEqual(Set(PassageLevel.allCases), Set(totals.byLevel.keys))
        XCTAssertEqual(LevelTotal(0, 0), totals.byLevel[.one])
        XCTAssertEqual([:], totals.hardWords)
        XCTAssertEqual([], totals.mixedUpWith)
    }

    func testOnlyThisPassagesTestsCount() throws {
        let totals = try self.totals(tested(minutes: [2]), tested(passageId: "romans", minutes: [5]))
        XCTAssertEqual(1, totals.tests)
        XCTAssertEqual(2 * minute, totals.timeMs)
    }

    func testATestTakesTheTimeOfAllItsTries() throws {
        let totals = try self.totals(tested(minutes: [1, 2]), tested(minutes: [3]))
        XCTAssertEqual(6 * minute, totals.timeMs)
        XCTAssertEqual(3 * minute, totals.averageTestMs)
    }

    func testTestsAndTimeAreSplitByPassageLevel() throws {
        let totals = try self.totals(
            tested(level: .l10, minutes: [1]),
            tested(level: .l11, minutes: [2]),
            tested(level: .l40, minutes: [4])
        )
        XCTAssertEqual(LevelTotal(2, 3 * minute), totals.byLevel[.one])
        XCTAssertEqual(LevelTotal(0, 0), totals.byLevel[.two])
        XCTAssertEqual(LevelTotal(1, 4 * minute), totals.byLevel[.four])
    }

    func testHardWordsCountEachSlipByWordIndex() throws {
        let totals = try self.totals(tested(wrongWords: [3, 7]), tested(wrongWords: [3]))
        XCTAssertEqual([3: 2, 7: 1], totals.hardWords)
    }

    func testHardWordsOfOtherPassagesAreLeftOut() throws {
        XCTAssertEqual([:], try totals(tested(passageId: "romans", wrongWords: [1])).hardWords)
    }

    func testMixedUpAddressesAreRankedMostOftenFirst() throws {
        let totals = try self.totals(
            tested(wrongAddresses: [try romans828()]),
            tested(wrongAddresses: [try john318()]),
            tested(wrongAddresses: [try john318()])
        )
        XCTAssertEqual([try john318(), try romans828()], totals.mixedUpWith)
    }

    func testTiesKeepTheOrderFirstGiven() throws {
        let totals = try self.totals(tested(wrongAddresses: [try romans828(), try john318()]))
        XCTAssertEqual([try romans828(), try john318()], totals.mixedUpWith)
    }

    func testAWrongPassageCountsByItsAddressTogetherWithWrongAddresses() throws {
        let romans = try passage("romans", try romans828())
        let totals = try self.totals(
            tested(wrongAddresses: [try john318()]),
            tested(wrongPassageIds: ["romans"]),
            tested(wrongPassageIds: ["romans"]),
            passages: [try john(), romans]
        )
        XCTAssertEqual([try romans828(), try john318()], totals.mixedUpWith)
    }

    func testADeletedPassageStillCountsAndAnUnknownOneAddsNothing() throws {
        let romans = try passage("romans", try romans828(), deleted: true)
        let totals = try self.totals(tested(wrongPassageIds: ["romans", "gone"]), passages: [try john(), romans])
        XCTAssertEqual([try romans828()], totals.mixedUpWith)
    }

    func testAddressesStartingOnTheSameVerseCountAsOneUnderTheFirstGiven() throws {
        let range = try addr(42, 3, 18, 3, 20)
        let totals = try self.totals(
            tested(wrongAddresses: [try romans828()]),
            tested(wrongAddresses: [range]),
            tested(wrongAddresses: [try john318()])
        )
        XCTAssertEqual([range, try romans828()], totals.mixedUpWith)
    }

    func testMixedUpAddressesStopAtTheLimit() throws {
        let many = try (1...(PassageTotals.mixedUpLimit + 3)).map { try addr(0, 1, $0) }
        let totals = try self.totals(tested(wrongAddresses: many))
        XCTAssertEqual(Array(many.prefix(PassageTotals.mixedUpLimit)), totals.mixedUpWith)
    }

    func testTheWordsThatSlipMostAreThoseThatSlippedMoreThanOnceAtMostThreeEarlierWordsFirstOnATie() throws {
        let totals = try self.totals(
            tested(wrongWords: [9, 4, 2, 6, 8]),
            tested(wrongWords: [9, 4, 2, 6]),
            tested(wrongWords: [9])
        )
        XCTAssertEqual([9, 2, 4], totals.slipping())
    }

    func testAWordThatSlippedOnceIsNotMarked() throws {
        XCTAssertEqual([], try totals(tested(wrongWords: [1, 2])).slipping())
    }

    func testAnAddressIsOftenMixedUpOnceItWasGivenTwice() throws {
        XCTAssertNil(try totals(tested(wrongAddresses: [try john318()])).oftenMixedUpWith)
        let twice = try totals(
            tested(wrongAddresses: [try romans828()]), tested(wrongAddresses: [try john318()]), tested(wrongAddresses: [try john318()])
        )
        XCTAssertEqual(try john318(), twice.oftenMixedUpWith)
    }
}
