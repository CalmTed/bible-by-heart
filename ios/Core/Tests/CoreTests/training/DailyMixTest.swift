import Core
import Foundation
import XCTest

final class DailyMixTest: XCTestCase {
    private static let utc = TimeZone(secondsFromGMT: 0) ?? .current
    private let dayMs: Int64 = 86_400_000

    private func passage(_ id: String, every: Int? = nil) throws -> Passage {
        try Passage(
            id: id, updatedAt: 1, createdAt: 1, translationId: ShippedTranslations.kjv, address: try addr(42, 3, 16),
            text: "For God so loved the world.", repeatEveryDays: every, repeatReminderOn: every != nil
        )
    }

    private func due(_ restPassed: Double, slips: Int = 0) -> Turn { Turn(due: true, trained: true, restPassed: restPassed, slips: slips) }
    private func notDue(_ restPassed: Double) -> Turn { Turn(due: false, trained: true, restPassed: restPassed, slips: 0) }
    private func ids(_ passages: [Passage]) -> [String] { passages.map(\.id) }

    func testTheDueComeWeakestFirstThenMostOverdueAndNeverTrainedAfterThem() throws {
        let passages = try ["new", "late", "slipped", "onTime"].map { try passage($0) }
        let turns = ["late": due(3.0), "slipped": due(1.0, slips: 2), "onTime": due(1.0)]
        XCTAssertEqual(["slipped", "late", "onTime", "new"], ids(DailyMix.order(passages, 4, turns)))
    }

    func testAThirdOrSoOfTheSessionIsKeptForPassagesNotDueNearestTheirTurnFirst() throws {
        let dueOnes = try (1...20).map { try passage("due\($0)") }
        let rest = try ["near", "far", "mid", "farthest"].map { try passage($0) }
        var turns = Dictionary(uniqueKeysWithValues: dueOnes.map { ($0.id, due(1.0)) })
        turns.merge(["near": notDue(0.9), "far": notDue(0.2), "mid": notDue(0.5), "farthest": notDue(0.1)]) { $1 }
        let picked = ids(DailyMix.order(dueOnes + rest, 10, turns))
        XCTAssertEqual(7, picked.filter { $0.hasPrefix("due") }.count)
        XCTAssertEqual(["near", "mid", "far"], picked.filter { !$0.hasPrefix("due") })
    }

    func testWhenOneSideRunsShortTheOtherFillsTheSession() throws {
        let few = try ["due", "a", "b", "c", "d"].map { try passage($0) }
        let turns = ["due": due(1.0), "a": notDue(0.9), "b": notDue(0.8), "c": notDue(0.7), "d": notDue(0.6)]
        XCTAssertEqual(["due", "a", "b", "c"], ids(DailyMix.order(few, 4, turns)))
        let allDue = try (1...5).map { try passage("p\($0)") }
        XCTAssertEqual(4, DailyMix.order(allDue, 4, Dictionary(uniqueKeysWithValues: allDue.map { ($0.id, due(1.0)) })).count)
        XCTAssertEqual(5, DailyMix.order(allDue, 10, [:]).count, "never more than there are")
    }

    func testAPassageRepeatedEverySoManyDaysIsDueByItsOwnDaysNotItsRest() throws {
        let today = try LocalDate(year: 2026, month: 3, day: 10)
        let now = today.epochDay * dayMs + 12 * 3_600_000
        let trained = now - 2 * dayMs
        let longRest = SpacedGap.Standing(step: 4, restFrom: today.plusDays(-2))
        XCTAssertTrue(DailyMix.turn(try passage("own", every: 1), longRest, trained, 0, now, today).due)
        XCTAssertFalse(DailyMix.turn(try passage("spaced"), longRest, trained, 0, now, today).due)
        let shortRest = SpacedGap.Standing(step: 0, restFrom: today.plusDays(-2))
        XCTAssertFalse(DailyMix.turn(try passage("own", every: 5), shortRest, trained, 0, now, today).due)
        XCTAssertTrue(DailyMix.turn(try passage("spaced"), shortRest, trained, 0, now, today).due)
        XCTAssertEqual(Turn.never, DailyMix.turn(try passage("new"), nil, nil, 0, now, today))
    }

    /// Half a year of one ten-test session a day over 40 passages: 20 held well (a slip one test
    /// in 50), 12 half known (one in 6) and 8 weak (one in 2).
    private final class HalfAYear {
        let strong = HalfAYear.ids("strong", 20)
        let medium = HalfAYear.ids("medium", 12)
        let weak = HalfAYear.ids("weak", 8)
        let passages: [Passage]
        var outcomes: [String: [TestOutcome]] = [:]
        var times: [String: Int] = [:]
        var notDueTaken: [Int] = []
        var dueLeft: [Int] = []
        var notDueThere: [Int] = []

        init(seed: Int32) throws {
            let address = try addr(42, 3, 16)
            passages = try (Self.ids("strong", 20) + Self.ids("medium", 12) + Self.ids("weak", 8)).map {
                try Passage(id: $0, updatedAt: 1, createdAt: 1, translationId: nil, address: address, text: "Text.")
            }
            var slipChance: [String: Double] = [:]
            for id in strong { slipChance[id] = 0.02 }
            for id in medium { slipChance[id] = 1.0 / 6 }
            for id in weak { slipChance[id] = 0.5 }
            let random = SeededRandom(seed: seed)
            let first = try LocalDate(year: 2026, month: 1, day: 1)
            for day in 0..<182 {
                let now = first.plusDays(Int64(day)).epochDay * 86_400_000 + 19 * 3_600_000
                let last = outcomes.compactMapValues { $0.last?.at }
                let slips = outcomes.mapValues { $0.suffix(DailyMix.recentTests).filter(\.slipped).count }
                let turns = DailyMix.turns(
                    passages, outcomes: outcomes, lastTrainedAt: last, slips: slips, now: now, zone: DailyMixTest.utc)
                let picked = TrainModePassages.pick(TrainingPlan.everyPassage, passages, developerMode: false, random: random, turns: turns)
                notDueTaken.append(picked.filter { turns[$0.id]?.due == false }.count)
                notDueThere.append(turns.values.filter { !$0.due }.count)
                dueLeft.append(turns.filter { id, turn in turn.due && !picked.contains { $0.id == id } }.count)
                for (i, passage) in picked.enumerated() {
                    let slipped = random.nextDouble() < (slipChance[passage.id] ?? 0)
                    outcomes[passage.id, default: []].append(TestOutcome(at: now + Int64(i) * 60_000, slipped: slipped))
                    times[passage.id, default: 0] += 1
                }
            }
        }

        private static func ids(_ name: String, _ count: Int) -> [String] { (0..<count).map { "\(name)\($0)" } }

        func rest(_ id: String) -> Int { SpacedGap.of(outcomes[id] ?? [], DailyMixTest.utc)?.days ?? 0 }
        func timesEach(_ ids: [String]) -> Double { Double(ids.map { times[$0] ?? 0 }.reduce(0, +)) / Double(ids.count) }
    }

    func testOverHalfAYearWellHeldPassagesRestLongAndWeakOnesComeOftenest() throws {
        for seed in Int32(1)...5 {
            let year = try HalfAYear(seed: seed)
            let strongRests = year.strong.map { year.rest($0) }
            XCTAssertGreaterThanOrEqual(
                strongRests.filter { $0 >= 30 }.count, 15, "seed \(seed): most well held passages rest a month or more: \(strongRests)")
            let weakRests = year.weak.map { year.rest($0) }
            XCTAssertLessThanOrEqual(
                Double(weakRests.reduce(0, +)) / Double(weakRests.count), 7, "seed \(seed): weak passages stay near the start: \(weakRests)"
            )
            let strong = year.timesEach(year.strong)
            let medium = year.timesEach(year.medium)
            let weak = year.timesEach(year.weak)
            XCTAssertTrue(weak > medium && medium > strong, "seed \(seed): weak \(weak) > medium \(medium) > strong \(strong)")
            XCTAssertGreaterThanOrEqual(weak, 3 * strong, "seed \(seed): weak ones come at least three times as often as strong ones")
            XCTAssertTrue(year.passages.allSatisfy { (year.times[$0.id] ?? 0) > 0 }, "seed \(seed): every passage trained")
        }
    }

    func testOverHalfAYearSessionsMixInPassagesNotDueWheneverTheDueOnesCouldFillThem() throws {
        let year = try HalfAYear(seed: 7)
        let crowded = year.dueLeft.indices.filter { year.dueLeft[$0] > 0 && year.notDueThere[$0] >= 3 }
        XCTAssertFalse(crowded.isEmpty, "some days have more due than a session takes")
        XCTAssertTrue(crowded.allSatisfy { year.notDueTaken[$0] == 3 })
        let settled = year.dueLeft.dropFirst(60)
        XCTAssertLessThan(
            Double(settled.reduce(0, +)) / Double(settled.count), 2.0,
            "after two months the due ones are mostly kept up with: \(Array(settled))")
    }
}
