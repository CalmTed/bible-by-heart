import Core
import XCTest

/// The shipped translations, the one a person starts with, their order and the ESV limit, against
/// the cases the Android app wrote.
final class TranslationFixturesTest: XCTestCase {
    private func cases(_ kind: String) throws -> [JsonValue] {
        let cases = try Fixtures.cases("translations").filter { (try? $0.string("kind")) == kind }
        XCTAssertFalse(cases.isEmpty, kind)
        return cases
    }

    func testShipsTheTranslationsAndroidShips() throws {
        let expected = try cases("shipped").map { testCase in
            [try testCase.string("id"), try testCase.string("name"), try testCase.string("language")]
        }
        XCTAssertEqual(expected, ShippedTranslations.all.map { [$0.id, $0.name, $0.language.code] })
    }

    func testStartsEveryPhoneInTheTranslationAndroidDoes() throws {
        for testCase in try cases("default") {
            let phone = try testCase.optionalString("phone")
            XCTAssertEqual(try testCase.string("translation"), ShippedTranslations.defaultFor(phone), phone ?? "no language")
        }
    }

    func testChoosesTheTranslationAndroidChooses() throws {
        for testCase in try cases("chosen") {
            let stored = try testCase.optionalString("stored")
            let chosen = try testCase.optionalString("interface").map { code -> AppLanguage in
                guard let language = AppLanguage.of(code) else { throw FixtureError("no interface language \(code)") }
                return language
            }
            let phone = try testCase.optionalString("phone")
            XCTAssertEqual(
                try testCase.string("translation"),
                ShippedTranslations.chosen(stored, chosen, phone),
                "\(stored ?? "-") \(chosen?.code ?? "-") \(phone ?? "-")"
            )
        }
    }

    func testOrdersTheTranslationsAsAndroidDoes() throws {
        for testCase in try cases("order") {
            let language = try XCTUnwrap(BookNameLanguage.of(try testCase.string("language")))
            XCTAssertEqual(try testCase.strings("ids"), ShippedTranslations.inOrder(language).map(\.id), language.code)
        }
    }

    func testPlansEsvTextAsAndroidDoes() throws {
        func addresses(_ testCase: JsonValue, _ key: String) throws -> [Address] {
            try testCase.array(key).map { item in
                guard case .array(let numbers) = item, let address = Address.of(numbers: try numbers.map { Int(try $0.integer()) }) else {
                    throw FixtureError("\(item) is no address")
                }
                return address
            }
        }
        for testCase in try Fixtures.cases("esv-allowance") {
            let address = try XCTUnwrap(Address.of(numbers: try testCase.ints("address")))
            let expected: EsvAllowance.Plan = try testCase.bool("keep") ? .keep(drop: try addresses(testCase, "drop")) : .skip
            let plan = EsvAllowance.plan(
                kept: try addresses(testCase, "kept"), droppable: try addresses(testCase, "droppable"), address: address)
            XCTAssertEqual(expected, plan, "\(address)")
        }
    }
}
