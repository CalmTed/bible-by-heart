import Core
import XCTest

final class HomeMessagesTest: XCTestCase {
    private func message(_ id: String, _ start: Int64, _ end: Int64, en: String? = nil, uk: String? = nil) -> HomeMessage {
        HomeMessage(id: id, kind: .news, start: start, end: end, en: en ?? "Hello \(id)", uk: uk ?? "Привіт \(id)")
    }

    private func shownIds(_ messages: [HomeMessage], _ now: Int64, closed: Set<String> = []) -> [String] {
        HomeMessages.shown(messages, closed: closed, now: now, language: .english).map(\.id)
    }

    func testShowsAMessageFromItsStartUntilItsEndOnly() {
        let messages = [message("a", 100, 200)]
        XCTAssertEqual([], shownIds(messages, 99))
        XCTAssertEqual(["a"], shownIds(messages, 100))
        XCTAssertEqual(["a"], shownIds(messages, 199))
        XCTAssertEqual([], shownIds(messages, 200))
    }

    func testAClosedMessageStaysClosed() {
        XCTAssertEqual(["b"], shownIds([message("a", 0, 1000), message("b", 0, 1000)], 10, closed: ["a"]))
    }

    func testAMessageMissingInTheInterfaceLanguageShowsTheOther() {
        let onlyUkrainian = [message("a", 0, 10, en: "", uk: "Лише українською")]
        XCTAssertEqual("Лише українською", HomeMessages.shown(onlyUkrainian, closed: [], now: 5, language: .english).first?.text)
        let onlyEnglish = [message("b", 0, 10, en: "Only English", uk: " ")]
        XCTAssertEqual("Only English", HomeMessages.shown(onlyEnglish, closed: [], now: 5, language: .ukrainian).first?.text)
    }

    func testClosingKeepsTheOthers() {
        let kept = KeptMessages(messages: [message("a", 0, 10), message("b", 0, 10)], closed: [])
        XCTAssertEqual(["b"], kept.closing("a").shown(now: 5, language: .english).map(\.id))
    }

    func testClosedIdsGoThereAndBack() throws {
        XCTAssertEqual(["a", "b"], try HomeMessages.readIds(HomeMessages.writeIds(["b", "a"])))
    }

    /// The same messages, moments and closed ones as Android.
    func testEveryCaseIsAsOnAndroid() throws {
        let cases = try Fixtures.cases("home-messages")
        let last = try XCTUnwrap(cases.last)
        let messages = try HomeMessages.read(try last.string("served"))
        XCTAssertEqual(
            Set(try last.strings("stillClosed")),
            HomeMessages.stillClosed(["a", "gone", "e"], served: messages)
        )
        for testCase in cases.dropLast() {
            let now = try testCase.int64("now")
            let language = try XCTUnwrap(AppLanguage.of(try testCase.string("language")))
            let kept = KeptMessages(messages: messages, closed: Set(try testCase.strings("closed")))
            let shown = try testCase.array("shown").map { item in
                [try item.string("id"), try item.string("kind"), try item.string("text")]
            }
            let label = "\(now) \(language) \(kept.closed.sorted())"
            XCTAssertEqual(shown, kept.shown(now: now, language: language).map { [$0.id, $0.kind.code, $0.text] }, label)
            let next: Int64? = if case .null = testCase["nextChange"] { nil } else { try testCase.int64("nextChange") }
            XCTAssertEqual(next, kept.nextChange(now: now), label)
        }
        XCTAssertEqual(67, cases.count)
    }
}
