import Core
import XCTest

final class LevelRiseTest: XCTestCase {
    private let unchosen = LevelRise.of(Settings())
    private let words = LevelRise.of(Settings(levelTarget: .words))

    private func at(_ level: PassageLevel) throws -> Passage {
        try GeneratorFixtures.passage("john", try addr(42, 3, 16), maxLevel: level)
    }

    private func after(_ passage: Passage, _ test: TestLevel, _ rise: LevelRise) -> Passage {
        SessionLevels.afterSession(passage, GeneratorFixtures.perfectRun("john", TestRules.perfectRunToLevelUp, test), rise, now: 9)
    }

    /// The level, the highest one and whether that waits to be taken, as the shared cases write them.
    private func standing(_ passage: Passage) -> JsonValue {
        .array([.integer(Int64(passage.level.number)), .integer(Int64(passage.maxLevel.number)), .boolean(passage.levelUpAvailable)])
    }

    private func passage(_ value: JsonValue?) throws -> Passage {
        guard case .array(let items)? = value, items.count == 3, case .boolean(let waits) = items[2] else {
            throw FixtureError("no passage's standing")
        }
        var passage = try at(try XCTUnwrap(PassageLevel.of(Int(try items[1].integer()))))
        passage.level = try XCTUnwrap(PassageLevel.of(Int(try items[0].integer())))
        passage.levelUpAvailable = waits
        return passage
    }

    func testEveryCaseOfTheAndroidAppGivesTheSame() throws {
        for setting in try Fixtures.cases("level-rise") {
            let code = try setting.optionalString("target")
            let target = try code.map { try XCTUnwrap(LevelTarget.of($0)) }
            let automatic = try setting.bool("automatic")
            let rise = LevelRise.of(Settings(autoLevelUp: automatic, levelTarget: target))
            for expected in try setting.array("passages") {
                let before = try passage(expected["before"])
                let label = "automatic \(automatic), target \(code ?? "none"), \(standing(before))"
                let test = try XCTUnwrap(TestLevel.allCases.first { $0.passageLevel == before.maxLevel })
                XCTAssertEqual(expected["afterPerfectRun"], standing(after(before, test, rise)), label)
                XCTAssertEqual(expected["shown"], standing(rise.shown(before)), label)
                XCTAssertEqual(expected["raised"], standing(rise.raised(before)), label)
            }
        }
    }

    func testUntilChosenLevelsRiseToTheSecondAndStayThere() throws {
        XCTAssertEqual(.two, after(try at(.one), .l10, unchosen).level)
        XCTAssertEqual(.two, after(try at(.two), .l20, unchosen).level)
    }

    func testALevelEarnedPastTheTargetIsNotOfferedButCanBePickedByHand() throws {
        let held = after(try at(.two), .l20, unchosen)
        let shown = unchosen.shown(held)
        XCTAssertNil(SavedPassageEdit.ready(shown, shown.level))
        XCTAssertEqual(.three, SavedPassageEdit.leveled(held, .three).level)
    }

    func testAPassageRaisedByHandPastTheTargetStaysThere() throws {
        let raised = SavedPassageEdit.leveled(after(try at(.two), .l20, unchosen), .three)
        let next = after(raised, .l30, unchosen)
        XCTAssertEqual(.three, next.level)
        XCTAssertEqual(.three, unchosen.raised(next).level)
    }

    func testAHigherTargetRaisesWhatWaitedAndNothingElse() throws {
        let held = after(try at(.two), .l20, unchosen)
        XCTAssertEqual(.three, words.raised(held).level)
        var lowered = try at(.three)
        lowered.level = .one
        XCTAssertEqual(lowered, words.raised(lowered), "picked lower by hand")
    }

    func testWithLevelsNotRisingByThemselvesEachOneIsOffered() throws {
        let byHand = LevelRise.of(Settings(autoLevelUp: false))
        let offered = after(try at(.four), .l40, byHand)
        XCTAssertEqual(.four, offered.level)
        XCTAssertEqual(.five, SavedPassageEdit.ready(byHand.shown(offered), offered.level))
    }
}
