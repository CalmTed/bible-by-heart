#if canImport(SQLite3) || canImport(WinSQLite3)
    import Core
    import XCTest

    /// Passages chosen in onboarding, saved on real sqlite.
    final class OnboardingStartSqliteTest: XCTestCase {
        private func john316() throws -> Address { try addr(42, 3, 16) }
        private func romans828() throws -> Address { try addr(44, 8, 28) }

        private func open(_ name: String) throws -> Storage.Parts {
            Storage.Parts(try newAppDatabase(name), clock: { 5 })
        }

        func testChosenPassagesAreSavedInOrderAndATapAgainAddsNothing() throws {
            let parts = try open("onboarding-start")
            let chosen = [ChosenPassage(try romans828(), "And we know"), ChosenPassage(try john316(), "For God so loved")]

            let added = try OnboardingStart.save(parts, "eng-kjv", chosen, now: 5)
            let again = try OnboardingStart.save(parts, "eng-kjv", chosen, now: 6)

            XCTAssertEqual(added, try parts.passages.all())
            XCTAssertEqual(["And we know", "For God so loved"], try parts.passages.all().map(\.text))
            XCTAssertEqual([], again)
        }

        func testPassagesAddedByHandAreSavedWithTheChosenOnesAndKeepTheirOwnTextAndTags() throws {
            let parts = try open("onboarding-start-added")
            let added = [
                AddedPassage("eng-kjv", ChosenPassage(try john316(), "Changed by hand"), TagChoice(newNames: ["Family"])),
                AddedPassage(OwnText.id, ChosenPassage(try romans828(), "My words"), TagChoice()),
                AddedPassage(OwnText.id, ChosenPassage(try romans828(), "Let go"), TagChoice(), chosen: false),
            ]
            let chosen = [ChosenPassage(try john316(), "For God so loved"), ChosenPassage(try romans828(), "And we know")]

            try OnboardingStart.saveAll(parts, "eng-kjv", chosen, added, now: 5, selectedName: "Selected")

            let saved = try parts.passages.all().map { "\($0.translationId ?? "-") \($0.address) \($0.text)" }
            XCTAssertEqual(
                Set(["eng-kjv \(try john316()) Changed by hand", "- \(try romans828()) My words", "eng-kjv \(try romans828()) And we know"]
                ),
                Set(saved)
            )
            XCTAssertEqual(3, saved.count)
            let family = try XCTUnwrap(try parts.tags.all().first { $0.name == "Family" })
            XCTAssertEqual([family.id], try parts.passages.all().first { $0.text == "Changed by hand" }?.tagIds)
        }

        func testATypedEsvPassageKeepsItsOwnTextWithinTheLimit() throws {
            let parts = try open("onboarding-start-typed-esv")

            try OnboardingStart.saveAdded(
                parts, AddedPassage(TranslationText.esv, ChosenPassage(try john316(), "For God so loved"), TagChoice()), now: 5,
                selectedName: "Selected"
            )

            let saved = try XCTUnwrap(try parts.passages.all().first)
            XCTAssertEqual("For God so loved", saved.text)
            XCTAssertTrue(saved.ownText)
        }

        func testEsvTextThePickerFetchedIsKeptForTheSavedPassages() throws {
            let parts = try open("onboarding-start-esv")

            try OnboardingStart.save(
                parts, TranslationText.esv, [ChosenPassage(try john316(), "For God so loved"), ChosenPassage(try romans828(), nil)], now: 5
            )

            XCTAssertEqual(["", ""], try parts.passages.all().map(\.text))
            XCTAssertEqual("For God so loved", try PassageTextCache(parts).get(TranslationText.esv, try john316()))
            XCTAssertEqual([try john316()], try parts.passageTexts.kept(TranslationText.esv))
        }
    }
#endif
