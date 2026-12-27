import Core
import Foundation
import XCTest

final class SuggestionTextsTest: XCTestCase {
    private static let kjvAnswer = """
        {"translationId":"eng-kjv","language":"en","texts":{
        "john-3-16":{"text":"For God so loved the world, that he gave","part":"so loved the world"},
        "romans-3-23":{"text":"For all have sinned","part":null}}}
        """

    private static func answer(_ text: String, _ part: String) -> String {
        "{\"translationId\":\"eng-kjv\",\"language\":\"en\",\"texts\":{\"john-3-16\":{\"text\":\(quoted(text)),\"part\":\(part)}}}"
    }

    private final class Reports: @unchecked Sendable {
        var all: [String] = []
    }

    private let server = FakeServer()
    private let reports = Reports()
    private lazy var source = SuggestionTexts(api: testClient(server)) { [reports] in reports.all.append($0) }

    override func setUp() {
        server.speaks()
    }

    private func serve(_ status: Int, _ body: String) {
        server[.suggestionTexts] = ServerAnswer(status, body)
    }

    /// The ids each request for suggestion texts asked for, in order.
    private func askedIds() -> [[String]] {
        server.sent.filter { $0.url.path == "/" + ApiEndpoint.suggestionTexts.path }.compactMap { request in
            URLComponents(url: request.url, resolvingAgainstBaseURL: false)?.queryItems?
                .first { $0.name == "ids" }?.value?.split(separator: ",").map(String.init)
        }
    }

    private func isUnavailable(_ fetched: SuggestionTexts.Fetched?) -> Bool {
        if case .unavailable = fetched { return true }
        return false
    }

    func testManyPassagesComeInOneRequestWithTheirParts() {
        serve(200, Self.kjvAnswer)

        let fetched = source.fetch("eng-kjv", ["john-3-16", "romans-3-23"])

        XCTAssertEqual([["john-3-16", "romans-3-23"]], askedIds())
        XCTAssertEqual(
            .found(SuggestionText(text: "For God so loved the world, that he gave", part: "so loved the world")), fetched["john-3-16"])
        XCTAssertEqual(.found(SuggestionText(text: "For all have sinned", part: nil)), fetched["romans-3-23"])
    }

    func testAnIdTheAnswerLeavesOutHasNoText() {
        serve(200, Self.kjvAnswer)

        XCTAssertEqual(.notFound, source.fetch("eng-kjv", ["psalm-23"])["psalm-23"])
    }

    func testMoreIdsThanOneRequestTakesGoInSeveral() {
        serve(200, Self.kjvAnswer)
        let ids = (1...(SuggestionTexts.maxIds + 5)).map { "p-\($0)" }

        let fetched = source.fetch("eng-kjv", ids + ids.prefix(3))

        XCTAssertEqual([SuggestionTexts.maxIds, 5], askedIds().map(\.count))
        XCTAssertEqual(Set(ids), Set(fetched.keys))
    }

    func testATranslationWithNoBundleHasNoTextThere() {
        serve(404, "{\"error\":\"Unknown translation\"}")

        XCTAssertEqual(.notFound, source.fetch(TranslationText.esv, ["john-3-16"])["john-3-16"])
    }

    func testAServerThatFailsOrIsUnreachableMeansNoTextForNow() {
        serve(500, "Unable to get suggestion texts")
        XCTAssertTrue(isUnavailable(source.fetch("eng-kjv", ["john-3-16"])["john-3-16"]))

        serve(200, "not json")
        XCTAssertTrue(isUnavailable(source.fetch("eng-kjv", ["john-3-16"])["john-3-16"]))

        server[.suggestionTexts] = ServerAnswer(0, failure: "offline")
        XCTAssertTrue(isUnavailable(source.fetch("eng-kjv", ["john-3-16"])["john-3-16"]))
    }

    func testAnAnswerMissingItsFieldsIsRefused() {
        let bodies = [
            "{\"language\":\"en\",\"texts\":{}}",
            "{\"translationId\":\"eng-kjv\",\"texts\":{}}",
            "{\"translationId\":\"eng-kjv\",\"language\":\"en\"}",
            "{\"translationId\":\"eng-kjv\",\"language\":\"en\",\"texts\":{\"john-3-16\":{\"part\":null}}}",
            "{\"translationId\":\"eng-kjv\",\"language\":\"en\",\"texts\":{\"john-3-16\":{\"text\":\"  \",\"part\":null}}}",
        ]
        for body in bodies {
            XCTAssertThrowsError(try SuggestionTexts.read(body), body) { XCTAssertTrue($0 is StoredDataError, "\(body): \($0)") }
        }
    }

    func testAPartThatIsNotWholeWordsOfItsTextIsLeftOutAndReported() throws {
        for part in ["so love", "od so loved", "loved the world so", "", " so loved", "so loved the world,"] {
            var reported: [String] = []
            let body = Self.answer("For God so loved the world, that he gave", quoted(part))
            XCTAssertNil(try SuggestionTexts.read(body) { reported.append($0) }["john-3-16"]?.part, part)
            XCTAssertEqual(1, reported.count, part)
        }
    }

    func testAnApostropheBelongsToItsWord() throws {
        let text = "It is of the LORD's mercies"
        XCTAssertEqual("the LORD's mercies", try SuggestionTexts.read(Self.answer(text, "\"the LORD's mercies\""))["john-3-16"]?.part)
        XCTAssertNil(try SuggestionTexts.read(Self.answer(text, "\"the LORD\""))["john-3-16"]?.part)
        XCTAssertNil(try SuggestionTexts.read(Self.answer(text, "\"s mercies\""))["john-3-16"]?.part)
    }

    func testAnUntypeableCharacterIsReportedAndTheTextHandedOnAsServed() throws {
        var reported: [String] = []
        let served = try SuggestionTexts.read(Self.answer("For God so loved the world — that he gave", "null")) { reported.append($0) }

        XCTAssertEqual("For God so loved the world — that he gave", served["john-3-16"]?.text)
        XCTAssertEqual(1, reported.count)
        XCTAssertTrue(reported.first?.contains("eng-kjv john-3-16") ?? false, "\(reported)")
    }
}
