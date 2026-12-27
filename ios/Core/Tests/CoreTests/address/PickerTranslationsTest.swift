import Core
import XCTest

final class PickerTranslationsTest: XCTestCase {
    private let shipped = ShippedTranslations.all

    func testTheShippedTranslationsAreOfferedInTheirOrder() {
        let offered = PickerTranslations.offered(shipped)
        XCTAssertEqual(shipped.map(\.id), offered.map(\.id))
        XCTAssertEqual(shipped.map(\.name), offered.map(\.name))
    }

    func testAPickerCanBeAtOwnTextAndAShippedTranslation() {
        XCTAssertTrue(PickerTranslations.offers(OwnText.id, shipped))
        XCTAssertTrue(PickerTranslations.offers(ShippedTranslations.kjv, shipped))
    }

    func testAnIdNotShippedIsNotOffered() {
        XCTAssertFalse(PickerTranslations.offers("unknown", shipped))
    }
}
