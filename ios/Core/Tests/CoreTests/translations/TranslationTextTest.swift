import Core
import Foundation
import XCTest

final class TranslationTextTest: XCTestCase {
    private final class Reports: @unchecked Sendable {
        var all: [String] = []
    }

    private let server: FakeServer = {
        let server = FakeServer()
        server.speaks()
        return server
    }()
    private let reports = Reports()
    private lazy var source = TranslationText(api: testClient(server), report: { [reports] in reports.all.append($0) })

    private func john316() throws -> Address { try addr(42, 3, 16) }

    private func serve(_ status: Int, _ body: String) {
        server[.translationPassage] = ServerAnswer(status, body)
    }

    private func askedQuery() -> String? { server.sent.last?.url.query }

    func testAVerseIsAskedCountingFromZeroWithNoEnd() throws {
        serve(200, "{\"language\":\"en\",\"text\":\"For God so loved the world\"}")

        let answer = source.fetch("esv", try john316())

        XCTAssertEqual(.text("For God so loved the world"), answer)
        XCTAssertEqual("translationId=esv&bookIndex=42&startChapterNum=2&startVerseNum=15", askedQuery())
    }

    func testARangeAsksItsEndCountingFromZero() throws {
        serve(200, "{\"language\":\"uk\",\"text\":\"Бо так полюбив Бог світ\"}")

        _ = source.fetch("ukr-turk", try addr(42, 3, 16, 4, 2))

        XCTAssertEqual(
            "translationId=ukr-turk&bookIndex=42&startChapterNum=2&startVerseNum=15&endChapterNum=3&endVerseNum=1",
            askedQuery()
        )
    }

    func testTypeableTextIsNotReported() throws {
        serve(200, "{\"language\":\"uk\",\"text\":\"Бо так полюбив Бог світ, що дав Сина Свого Однородженого!\"}")

        _ = source.fetch("ukr-turk", try john316())

        XCTAssertEqual([], reports.all)
    }

    func testUntypeableCharactersAreReportedWithTheAddressAndTheTextIsKept() throws {
        serve(200, "{\"language\":\"en\",\"text\":\"Light—life—light\"}")

        let answer = source.fetch("esv", try john316())

        XCTAssertEqual(.text("Light—life—light"), answer)
        XCTAssertEqual(["Untypeable characters in esv John 3:16: \"—\" (U+2014)"], reports.all)
    }

    func testTheWhitelistIsTheLanguageTheServerNames() throws {
        // typeable in Russian, not in Ukrainian
        serve(200, "{\"language\":\"ru\",\"text\":\"Ибо так возлюбил Бог мир, что отдал Сына\"}")
        _ = source.fetch("rus-syn", try john316())
        XCTAssertEqual([], reports.all)

        serve(200, "{\"language\":\"uk\",\"text\":\"Ибо так возлюбил Бог мир, что отдал Сына\"}")
        _ = source.fetch("rus-syn", try john316())
        XCTAssertEqual(1, reports.all.count)
    }

    func testTextInALanguageWithNoWhitelistIsKeptAndReportedUnchecked() throws {
        serve(200, "{\"language\":\"de\",\"text\":\"Denn also hat Gott die Welt geliebt\"}")

        let answer = source.fetch("lut", try john316())

        XCTAssertEqual(.text("Denn also hat Gott die Welt geliebt"), answer)
        XCTAssertEqual(1, reports.all.count)
        XCTAssertTrue(reports.all.first?.contains("not checked") == true)
    }

    func testNotFoundIsNotFound() throws {
        serve(404, "{\"error\":\"No such passage in this translation\"}")

        XCTAssertEqual(.notFound, source.fetch("ukr-turk", try addr(26, 13, 1)))
    }

    func testAnotherRefusalIsUnavailable() throws {
        serve(502, "{\"error\":\"Text source is unavailable\"}")

        guard case .unavailable = source.fetch("esv", try john316()) else { return XCTFail("not unavailable") }
    }

    func testBeingOfflineIsUnavailable() throws {
        server[.translationPassage] = ServerAnswer(0, failure: "timed out")

        guard case .unavailable = source.fetch("esv", try john316()) else { return XCTFail("not unavailable") }
    }

    func testAnAnswerThatIsNotTheApisIsUnavailable() throws {
        for body in ["<html>Sign in to the Wi-Fi</html>", "{}", "{\"text\":\"\"}", "{\"text\":\" \"}", "{\"text\":42}"] {
            serve(200, body)

            guard case .unavailable = source.fetch("esv", try john316()) else { return XCTFail(body) }
        }
        XCTAssertEqual([], reports.all)
    }

    private var kept: [String: String] = [:]

    private func key(_ translationId: String, _ address: Address) -> String { "\(translationId) \(address)" }

    private func text(_ translationId: String, _ address: Address) -> TranslationText.Answer {
        source.text(translationId, address, cached: { kept[key($0, $1)] }, keep: { kept[key($0, $1)] = $2 })
    }

    func testFetchedTextIsKeptAndTheNextAskIsAnsweredWithoutTheServer() throws {
        serve(200, "{\"language\":\"uk\",\"text\":\"Бо так полюбив Бог світ\"}")

        let first = text("ukr-turk", try john316())
        let calls = server.calls(.translationPassage)
        let second = text("ukr-turk", try john316())

        XCTAssertEqual(.text("Бо так полюбив Бог світ"), first)
        XCTAssertEqual(first, second)
        XCTAssertEqual(1, calls)
        XCTAssertEqual(calls, server.calls(.translationPassage))
        XCTAssertEqual([key("ukr-turk", try john316()): "Бо так полюбив Бог світ"], kept)
    }

    func testKeptTextIsPerTranslationAndAddress() throws {
        kept[key("ukr-turk", try john316())] = "Бо так полюбив Бог світ"
        serve(200, "{\"language\":\"uk\",\"text\":\"Інший текст\"}")

        XCTAssertEqual(.text("Інший текст"), text("ukr-ogienko", try john316()))
        XCTAssertEqual(.text("Інший текст"), text("ukr-turk", try addr(42, 3, 16, 3, 17)))
        XCTAssertEqual(2, server.calls(.translationPassage))
    }

    func testAnAnswerWithoutTextIsNotKept() throws {
        serve(404, "{\"error\":\"No such passage in this translation\"}")
        _ = text("ukr-turk", try john316())
        serve(502, "{\"error\":\"Text source is unavailable\"}")
        _ = text("ukr-turk", try addr(42, 3, 17))

        XCTAssertEqual([:], kept)
    }
}
