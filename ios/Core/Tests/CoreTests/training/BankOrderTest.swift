import Core
import XCTest

final class BankOrderTest: XCTestCase {
    private func sortedIn(_ translationId: String?, _ words: [String]) throws -> [String] {
        BankOrder.sorted(words, try GeneratorFixtures.passage("p", try addr(19, 23, 1), translationId: translationId)) { $0 }
    }

    func testAUkrainianPassagesBankIsInTheUkrainianAlphabetOnAnyPhone() throws {
        let bank = try sortedIn(ShippedTranslations.turkoniak, ["На", "їжа", "зелених", "Ісус", "Він", "єдиний"])
        XCTAssertEqual(["Він", "єдиний", "зелених", "Ісус", "їжа", "На"], bank)
    }

    func testAnEnglishPassagesBankIsAlphabetical() throws {
        XCTAssertEqual(["For", "God", "so", "the", "world"], try sortedIn(ShippedTranslations.kjv, ["world", "For", "the", "God", "so"]))
    }
}
