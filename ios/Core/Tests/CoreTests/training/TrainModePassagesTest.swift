import Core
import XCTest

final class TrainModePassagesTest: XCTestCase {
    private func passage(
        _ id: String,
        translationId: String? = ShippedTranslations.kjv,
        tags: [String] = [],
        maxLevel: PassageLevel = .one
    ) throws -> Passage {
        try Passage(
            id: id, updatedAt: 1, createdAt: 1, translationId: translationId, address: try addr(42, 3, 16),
            text: "For God so loved the world.", tagIds: tags, level: maxLevel, maxLevel: maxLevel
        )
    }

    private func mode(
        _ id: String = "m",
        translationId: String? = nil,
        include: [String] = [],
        exclude: [String] = [],
        testAsLevel: PassageLevel? = nil,
        sessionLength: Int? = TrainMode.defaultSessionLength,
        enabled: Bool = true,
        order: PassageOrder = .oldestTrained
    ) -> TrainMode {
        TrainMode(
            id: id, updatedAt: 1, name: id, enabled: enabled, sessionLength: sessionLength, translationId: translationId,
            includeTagIds: include, excludeTagIds: exclude, testAsLevel: testAsLevel, order: order
        )
    }

    func testTheCountsLeaveOutArchivedPassagesAsTheSessionDoes() throws {
        let tags = [Tag(id: "a", updatedAt: 1, name: Tag.archivedName), Tag(id: "g", updatedAt: 1, name: "Gospel")]
        let passages = [
            try passage("p1"), try passage("p2", tags: ["a"]), try passage("p3", tags: ["g", "a"]), try passage("p4", tags: ["g"]),
        ]
        let trainable = TrainModePassages.unarchived(passages, tags)
        XCTAssertEqual(["p1", "p4"], trainable.map(\.id))
        XCTAssertEqual(2, TrainModePassages.count(mode(), trainable, developerMode: false))
    }

    func testAModeWithoutATranslationTakesEveryTranslationAndOneWithItOnlyThatOne() throws {
        let typed = try passage("typed", translationId: nil)
        XCTAssertTrue(TrainModePassages.takes(mode(), typed, developerMode: false))
        XCTAssertTrue(TrainModePassages.takes(mode(translationId: ShippedTranslations.kjv), try passage("kjv"), developerMode: false))
        XCTAssertFalse(TrainModePassages.takes(mode(translationId: ShippedTranslations.kjv), typed, developerMode: false))
        XCTAssertFalse(
            TrainModePassages.takes(mode(translationId: ShippedTranslations.turkoniak), try passage("kjv"), developerMode: false))
    }

    func testAPassageNeedsEveryIncludedTagAndNoneOfTheLeftOutOnes() throws {
        let both = try passage("both", tags: ["psalms", "morning"])
        let one = try passage("one", tags: ["psalms"])
        XCTAssertTrue(TrainModePassages.takes(mode(include: ["psalms", "morning"]), both, developerMode: false))
        XCTAssertFalse(TrainModePassages.takes(mode(include: ["psalms", "morning"]), one, developerMode: false))
        XCTAssertFalse(TrainModePassages.takes(mode(exclude: ["morning", "archived"]), both, developerMode: false))
        XCTAssertTrue(TrainModePassages.takes(mode(exclude: ["morning", "archived"]), one, developerMode: false))
    }

    func testTestingAtASetLevelTakesOnlyPassagesThatEarnedItUnlessInDeveloperMode() throws {
        let three = mode(testAsLevel: .three)
        XCTAssertFalse(TrainModePassages.takes(three, try passage("two", maxLevel: .two), developerMode: false))
        XCTAssertTrue(TrainModePassages.takes(three, try passage("three", maxLevel: .three), developerMode: false))
        XCTAssertTrue(TrainModePassages.takes(three, try passage("two", maxLevel: .two), developerMode: true))
    }

    func testTheCountStopsAtTheSessionLengthOrAtAHundredWhenThereIsNone() throws {
        let many = try (1...150).map { try passage("p\($0)") }
        XCTAssertEqual(10, TrainModePassages.count(mode(), many, developerMode: false))
        XCTAssertEqual(TrainModePassages.most, TrainModePassages.count(mode(sessionLength: nil), many, developerMode: false))
        XCTAssertEqual(3, TrainModePassages.count(mode(sessionLength: nil), Array(many.prefix(3)), developerMode: false))
        XCTAssertEqual(2, TrainModePassages.count(mode(), Array(many.prefix(2)), developerMode: false))
    }

    func testATurnedOffModeTakesNothing() throws {
        XCTAssertEqual(0, TrainModePassages.count(mode(enabled: false), [try passage("p")], developerMode: false))
    }

    private func dated(_ id: String, created: Int64 = 1, address: Address? = nil, level: PassageLevel = .one) throws -> Passage {
        var dated = try passage(id, maxLevel: level)
        dated.createdAt = created
        if let address { dated.address = address }
        return dated
    }

    func testOldestTrainedTakesThePassagesAsTheDailySessionDoes() throws {
        let turns = [
            "due": Turn(due: true, trained: true, restPassed: 1.5, slips: 0),
            "near": Turn(due: false, trained: true, restPassed: 0.9, slips: 0),
            "far": Turn(due: false, trained: true, restPassed: 0.1, slips: 0),
        ]
        let picked = TrainModePassages.pick(
            mode(sessionLength: 2), [try dated("far"), try dated("near"), try dated("due")],
            developerMode: false, random: SeededRandom(seed: Int32(0)), turns: turns
        )
        XCTAssertEqual(["due", "near"], Set(picked.map(\.id)))
    }

    func testTheOtherOrdersTakeTheFirstPassagesOfTheirOrder() throws {
        let genesis = try dated("genesis", created: 1, address: try addr(0, 1, 1), level: .one)
        let john = try dated("john", created: 3, address: try addr(42, 3, 16), level: .three)
        let jude = try dated("jude", created: 2, address: try addr(64, 1, 1), level: .two)
        func first(_ order: PassageOrder) -> String? {
            TrainModePassages.pick(
                mode(sessionLength: 1, order: order), [john, jude, genesis], developerMode: false, random: SeededRandom(seed: Int32(0))
            ).first?.id
        }
        XCTAssertEqual("genesis", first(.address))
        XCTAssertEqual("john", first(.recentlyCreated))
        XCTAssertEqual("john", first(.level))
        XCTAssertEqual("john", first(.maxLevel))
    }

    func testPickTakesOnlyWhatTheModeTakesAndNothingWhenItIsOff() throws {
        let kept = try passage("kept", tags: ["a"])
        let left = try passage("left")
        let picked = TrainModePassages.pick(mode(include: ["a"]), [kept, left], developerMode: false, random: SeededRandom(seed: Int32(0)))
        XCTAssertEqual(["kept"], picked.map(\.id))
        XCTAssertTrue(
            TrainModePassages.pick(mode(enabled: false), [kept, left], developerMode: false, random: SeededRandom(seed: Int32(0))).isEmpty)
    }
}
