import XCTest

@testable import Core

final class EsvCreditTest: XCTestCase {
    func testIsDueWhereSomeTextShownIsTheEsvs() {
        XCTAssertTrue(EsvCredit.due([ShippedTranslations.kjv, TranslationText.esv, nil]))
        XCTAssertFalse(EsvCredit.due(ShippedTranslations.all.map(\.id).filter { $0 != TranslationText.esv } + [nil]))
        XCTAssertFalse(EsvCredit.due([]))
    }

    func testOnlyAnEsvPassageIsNamedBesideItsText() {
        XCTAssertEqual(EsvCredit.named("John 3:16", TranslationText.esv), "John 3:16 · ESV")
        XCTAssertEqual(EsvCredit.named("John 3:16", ShippedTranslations.kjv), "John 3:16")
        XCTAssertEqual(EsvCredit.named("John 3:16", nil), "John 3:16")
    }
}
