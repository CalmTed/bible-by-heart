#if canImport(SQLite3) || canImport(WinSQLite3)
    import Core
    import Foundation
    import XCTest

    /// A planned training asks the text to learn, whether the passage holds its text or the phone keeps it.
    final class TextsToLearnSqliteTest: XCTestCase {
        private func asked(_ translationId: String, text: String, kept: String?) throws -> String {
            let db = try newAppDatabase("to-learn-\(translationId)")
            defer { db.close() }
            let parts = Storage.Parts(db, clock: { 1 })
            let john = try addr(42, 3, 16)
            try parts.passages.save(
                try Passage(
                    id: "p", updatedAt: 1, createdAt: 1, translationId: translationId, address: john, text: text, level: .five,
                    maxLevel: .five)
            )
            if let kept { try parts.passageTexts.keep(translationId, john, kept) }
            let session = try TrainingPlan.load(
                parts, interfaceLanguage: .english, now: 1, zone: TimeZone(identifier: "UTC") ?? .current, passageIds: ["p"])
            return session.tests.first?.typing?.text ?? ""
        }

        func testAQuoteMarkWithNoPairIsNotAsked() throws {
            XCTAssertEqual(
                "For God so loved the world.", try asked(ShippedTranslations.kjv, text: "\"For God so loved the world.", kept: nil))
            XCTAssertEqual("For God so loved the world.", try asked(TranslationText.esv, text: "", kept: "\"For God so loved the world."))
        }
    }
#endif
