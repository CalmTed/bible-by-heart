import Core
import XCTest

final class OnboardingStartTest: XCTestCase {
    private var ids = 0

    private func newId() -> String {
        ids += 1
        return "id\(ids)"
    }

    private func john316() throws -> Address { try addr(42, 3, 16) }
    private func psalm23() throws -> Address { try addr(18, 23, 1, 23, 6) }
    private func romans828() throws -> Address { try addr(44, 8, 28) }

    private func passages(_ translationId: String?, _ chosen: [ChosenPassage], _ saved: [Passage] = []) throws -> [Passage] {
        try OnboardingStart.passages(translationId, chosen, saved: saved, now: 77, newId: newId)
    }

    func testChosenPassagesBecomeNewPassagesWithTheirTextInTheOrderChosen() throws {
        let made = try passages(
            ShippedTranslations.kjv,
            [ChosenPassage(try psalm23(), "The LORD is my shepherd"), ChosenPassage(try john316(), "For God so loved")]
        )
        XCTAssertEqual(
            [
                try Passage(
                    id: "id1", updatedAt: 77, createdAt: 76, translationId: ShippedTranslations.kjv, address: try psalm23(),
                    text: "The LORD is my shepherd"),
                try Passage(
                    id: "id2", updatedAt: 77, createdAt: 77, translationId: ShippedTranslations.kjv, address: try john316(),
                    text: "For God so loved"),
            ],
            made
        )
        XCTAssertEqual([.one, .one], made.map(\.level))
    }

    func testPassagesChosenTogetherAreCreatedInTheOrderChosenTheLastAtNow() throws {
        let saved = try passages(ShippedTranslations.kjv, [ChosenPassage(try john316(), "For God so loved")])
        let made = try passages(
            ShippedTranslations.kjv,
            [
                ChosenPassage(try romans828(), "And we know"), ChosenPassage(try john316(), "For God so loved"),
                ChosenPassage(try psalm23(), "The LORD"),
            ],
            saved
        )
        XCTAssertEqual([try romans828(), try psalm23()], made.map(\.address))
        XCTAssertEqual([76, 77], made.map(\.createdAt))
    }

    func testOwnTextIsSavedWithNoTranslationAndItsTextEvenWhereThatAddressIsSavedAlready() throws {
        let saved = try passages(ShippedTranslations.kjv, [ChosenPassage(try john316(), "For God so loved")])
        let made = try passages(nil, [ChosenPassage(try john316(), "God loved the world")], saved)
        XCTAssertEqual([nil], made.map(\.translationId))
        XCTAssertEqual(["God loved the world"], made.map(\.text))
        let again = try passages(nil, [ChosenPassage(try john316(), "God so loved the world")], saved + made)
        XCTAssertEqual(["God so loved the world"], again.map(\.text))
    }

    func testAnEsvPassageKeepsNoTextOfItsOwnEvenWhenThePickerHadIt() throws {
        let made = try passages(
            TranslationText.esv, [ChosenPassage(try john316(), "For God so loved"), ChosenPassage(try romans828(), nil)])
        XCTAssertEqual(["", ""], made.map(\.text))
        XCTAssertEqual([try john316(), try romans828()], made.map(\.address))
    }

    func testAPassageAlreadySavedInTheSameTranslationAndAddressIsNotAddedAgain() throws {
        let saved = try passages(ShippedTranslations.kjv, [ChosenPassage(try john316(), "For God so loved")])
        let again = try passages(
            ShippedTranslations.kjv,
            [ChosenPassage(try john316(), "For God so loved"), ChosenPassage(try romans828(), "And we know")],
            saved
        )
        XCTAssertEqual([try romans828()], again.map(\.address))
    }

    func testTheSameAddressInAnotherTranslationIsADifferentPassage() throws {
        let saved = try passages(ShippedTranslations.kjv, [ChosenPassage(try john316(), "For God so loved")])
        let made = try passages(ShippedTranslations.turkoniak, [ChosenPassage(try john316(), "Бо так полюбив Бог світ")], saved)
        XCTAssertEqual([ShippedTranslations.turkoniak], made.map(\.translationId))
    }

    func testAPassageChosenTwiceIsAddedOnce() throws {
        let made = try passages(ShippedTranslations.kjv, [ChosenPassage(try john316(), "a"), ChosenPassage(try john316(), "a")])
        XCTAssertEqual(1, made.count)
    }

    func testEveryChosenPassageCarriesTheGivenTags() throws {
        let made = try OnboardingStart.passages(
            ShippedTranslations.kjv, [ChosenPassage(try john316(), "For God so loved")], saved: [], now: 77,
            tagIds: ["t1", "t2"], newId: newId
        )
        XCTAssertEqual([["t1", "t2"]], made.map(\.tagIds))
    }
}
