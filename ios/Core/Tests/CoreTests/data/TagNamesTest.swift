import Core
import XCTest

final class TagNamesTest: XCTestCase {
    private let madeInUkrainian = Tag(id: "s", updatedAt: 0, name: "Обрані")
    private let madeInEnglish = Tag(id: "s", updatedAt: 0, name: "Selected")
    private let own = Tag(id: "o", updatedAt: 0, name: "Hope")

    func testTheBuiltInTagShowsInTheInterfaceLanguageWhicheverLanguageMadeIt() {
        XCTAssertEqual("Selected", TagNames.shown(madeInUkrainian, selectedName: "Selected").name)
        XCTAssertEqual("Обрані", TagNames.shown(madeInEnglish, selectedName: "Обрані").name)
        XCTAssertEqual("Обрані", TagNames.shown(madeInUkrainian, selectedName: "Обрані").name)
    }

    func testATagThePersonNamedKeepsItsName() {
        XCTAssertEqual(["Hope", "Selected"], TagNames.shown([own, madeInUkrainian], selectedName: "Selected").map(\.name))
    }

    func testTheBuiltInNameTypedInEitherLanguageIsTheBuiltInTag() {
        XCTAssertEqual("Обрані", TagNames.typed("selected", selectedName: "Обрані"))
        XCTAssertEqual("Selected", TagNames.typed("Обрані", selectedName: "Selected"))
        XCTAssertEqual("Selected", TagNames.typed("обрані", selectedName: "Selected"))
        XCTAssertEqual("Hope", TagNames.typed("Hope", selectedName: "Selected"))
    }
}
