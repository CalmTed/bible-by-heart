import Core
import Foundation
import XCTest

/// The generators, the rests and the daily session's order against the cases the Android app wrote.
final class TrainingFixturesTest: XCTestCase {
    private func address(_ value: JsonValue) throws -> Address {
        guard case .array(let items) = value, let address = Address.of(numbers: try items.map { Int(try $0.integer()) }) else {
            throw FixtureError("\(value) is no address")
        }
        return address
    }

    private func passage(_ value: JsonValue) throws -> Passage {
        let maxLevel = try XCTUnwrap(PassageLevel.of(try value.int("maxLevel")))
        return try Passage(
            id: try value.string("id"), updatedAt: 1, deleted: try value.bool("deleted"), createdAt: 1,
            translationId: try value.optionalString("translationId"), address: try address(value["address"] ?? .null),
            text: try value.string("text"), level: maxLevel, maxLevel: maxLevel
        )
    }

    private func entry(_ value: JsonValue) throws -> HistoryEntry {
        let createdAt = try value.int64("createdAt")
        let passageId = try value.string("passageId")
        return HistoryEntry(
            id: "h\(passageId)\(createdAt)", createdAt: createdAt, sessionId: "s", passageId: passageId,
            level: try XCTUnwrap(TestLevel.of(try value.int("level"))), tries: [TestTry(startedAt: createdAt - 1, finishedAt: createdAt)],
            question: TestQuestion(), errorCount: try value.int("errorCount"),
            wrongAddresses: try value.array("wrongAddresses").map(address),
            wrongWords: try value.array("wrongWords").map { WrongWord(index: try $0.int("index"), given: try $0.string("given")) }
        )
    }

    func testEveryGeneratorMakesTheTestAndroidMakesFromTheSameSeed() throws {
        let generators: [Int: (TestInput, Passage) -> PlannedTest] = [
            10: Level10Generator.create,
            11: Level11Generator.create,
            20: Level20Generator.create,
            21: Level21Generator.create,
            30: Level30Generator.create,
            32: Level32Generator.create,
            40: { Level40Generator.create($0, $1) },
            50: Level50Generator.create,
        ]
        for scenario in try Fixtures.cases("generators") {
            let name = try scenario.string("name")
            let passages = try scenario.array("passages").map(passage)
            let history = try scenario.array("history").map(entry)
            let target = try scenario.string("target")
            let asked = try XCTUnwrap(passages.first { $0.id == target }, name)
            for expected in try scenario.array("tests") {
                let code = try expected.int("generator")
                let seed = try expected.int("seed")
                let create = try XCTUnwrap(generators[code])
                let test = create(TestInput(passages, history, textOf: { $0.text }, random: SeededRandom(seed: Int32(seed))), asked)
                let label = "\(name), level \(code) generator, seed \(seed)"
                XCTAssertEqual(try expected.int("level"), test.level.code, label)
                XCTAssertEqual(try expected.array("addressOptions").map(address), test.question.addressOptions, label)
                XCTAssertEqual(try expected.strings("passageOptionIds"), test.question.passageOptionIds, label)
                let sentences = try expected.optionalInts("sentences")
                XCTAssertEqual(sentences, test.question.sentences.map { [$0.lowerBound, $0.upperBound] }, label)
                XCTAssertEqual(try expected.ints("missingWords"), test.question.missingWords, label)
                let showsAddress: Bool? = if case .boolean(let shown) = expected["showsAddress"] { shown } else { nil }
                XCTAssertEqual(showsAddress, test.question.showsAddress, label)
            }
        }
    }

    func testEveryHistoryRestsAsOnAndroid() throws {
        let kyiv = try XCTUnwrap(TimeZone(identifier: "Europe/Kyiv"))
        for (index, testCase) in try Fixtures.cases("spaced-gaps").enumerated() {
            let outcomes = try testCase.array("outcomes").map { TestOutcome(at: try $0.int64("at"), slipped: try $0.bool("slipped")) }
            let standing = SpacedGap.of(outcomes, kyiv)
            if case .null = testCase["standing"] ?? .null {
                XCTAssertNil(standing, "case \(index)")
            } else {
                let expected = try XCTUnwrap(testCase["standing"])
                XCTAssertEqual(try expected.int("step"), standing?.step, "case \(index)")
                XCTAssertEqual(try expected.int64("restFrom"), standing?.restFrom.epochDay, "case \(index)")
                XCTAssertEqual(try expected.int64("lastDay"), standing?.lastDay.epochDay, "case \(index)")
            }
            let grewTo: Int? = if case .integer(let days) = testCase["grewTo"] { Int(days) } else { nil }
            XCTAssertEqual(
                grewTo, SpacedGap.grewTo(outcomes, try testCase.int64("sessionStart"), try testCase.int64("sessionEnd"), kyiv),
                "case \(index)")
        }
    }

    func testEveryDailySessionTakesThePassagesAndroidTakesInItsOrder() throws {
        let address = try addr(42, 3, 16)
        for (index, testCase) in try Fixtures.cases("daily-mix").enumerated() {
            let passages = try testCase.strings("ids").map { try GeneratorFixtures.passage($0, address) }
            var turns: [String: Turn] = [:]
            for turn in try testCase.array("turns") {
                turns[try turn.string("id")] = Turn(
                    due: try turn.bool("due"), trained: try turn.bool("trained"),
                    restPassed: try XCTUnwrap(turn["restPassed"]).number(), slips: try turn.int("slips")
                )
            }
            let order = DailyMix.order(passages, try testCase.int("count"), turns)
            XCTAssertEqual(try testCase.strings("order"), order.map(\.id), "case \(index)")
        }
    }
}
