import Core
import XCTest

final class TextRequestsTest: XCTestCase {
    private struct Fetch {
        let translationId: String
        let address: Address
        let answer: (TranslationText.Answer) -> Void
    }

    /// Fetches started and not answered yet, oldest first.
    private var fetches: [Fetch] = []
    private var fetchCount = 0

    private lazy var requests = TextRequests { [unowned self] translationId, address, onAnswer in
        fetchCount += 1
        fetches.append(Fetch(translationId: translationId, address: address, answer: onAnswer))
    }

    private func john() throws -> Address { try addr(42, 3, 16) }

    private func answerNext(_ answer: TranslationText.Answer) {
        fetches.removeFirst().answer(answer)
    }

    func testTextArrivesForEveryoneWaitingAndIsRememberedAfter() throws {
        var first: [String] = []
        var second: [String] = []
        requests.ask(TranslationText.esv, try john()) { first.append($0) }
        requests.ask(TranslationText.esv, try john()) { second.append($0) }
        XCTAssertEqual(1, fetchCount, "one fetch however many wait")
        XCTAssertNil(requests.text(TranslationText.esv, try john()))

        answerNext(.text("For God so loved"))

        XCTAssertEqual(["For God so loved"], first)
        XCTAssertEqual(["For God so loved"], second)
        XCTAssertEqual("For God so loved", requests.text(TranslationText.esv, try john()))
        var later: [String] = []
        requests.ask(TranslationText.esv, try john()) { later.append($0) }
        XCTAssertEqual(["For God so loved"], later)
        XCTAssertEqual(1, fetchCount, "arrived text is not fetched again")
    }

    func testEachTranslationAndAddressIsFetchedOnItsOwn() throws {
        let psalm = try addr(18, 23, 1)
        requests.ask(TranslationText.esv, try john()) { _ in }
        requests.ask("ukr-ogi", try john()) { _ in }
        requests.ask(TranslationText.esv, psalm) { _ in }
        XCTAssertEqual([TranslationText.esv, "ukr-ogi", TranslationText.esv], fetches.map(\.translationId))
        XCTAssertEqual([try john(), try john(), psalm], fetches.map(\.address))
    }

    func testTextThatCouldNotComeIsFetchedAgainOnRetry() throws {
        var got: [String] = []
        requests.ask("ukr-ogi", try john()) { got.append($0) }
        answerNext(.unavailable("offline"))
        XCTAssertTrue(got.isEmpty)

        requests.retry()
        XCTAssertEqual(2, fetchCount)
        answerNext(.text("Так бо Бог полюбив світ"))
        XCTAssertEqual(["Так бо Бог полюбив світ"], got)
    }

    func testRetryLeavesAFetchStillUnderWayAlone() throws {
        requests.ask("ukr-ogi", try john()) { _ in }
        requests.retry()
        XCTAssertEqual(1, fetchCount)
    }

    func testARetryAskedWhileAFetchFailsFetchesAgainAfterIt() throws {
        var got: [String] = []
        requests.ask("ukr-ogi", try john()) { got.append($0) }
        requests.retry()
        answerNext(.unavailable("offline"))
        XCTAssertEqual(2, fetchCount)
        answerNext(.text("Так бо Бог"))
        XCTAssertEqual(["Так бо Бог"], got)
    }

    func testRetryFetchesNothingThatNobodyWaitsFor() throws {
        requests.ask("ukr-ogi", try john()) { _ in }?.cancel()
        answerNext(.unavailable("offline"))
        requests.retry()
        XCTAssertEqual(1, fetchCount)
    }

    func testACancelledWaitGetsNoTextButOthersStillDo() throws {
        var cancelled: [String] = []
        var kept: [String] = []
        requests.ask("ukr-ogi", try john()) { cancelled.append($0) }?.cancel()
        requests.ask("ukr-ogi", try john()) { kept.append($0) }
        answerNext(.text("Так бо Бог"))
        XCTAssertTrue(cancelled.isEmpty)
        XCTAssertEqual(["Так бо Бог"], kept)
    }

    func testAPassageTheTranslationDoesNotHaveIsNeverAskedForAgain() throws {
        var got: [String] = []
        var missing = 0
        requests.ask("ukr-kul", try john(), onMissing: { missing += 1 }) { got.append($0) }
        answerNext(.notFound)
        XCTAssertEqual(1, missing, "the one waiting hears no text will come")
        requests.retry()
        XCTAssertNil(requests.ask("ukr-kul", try john()) { _ in })
        XCTAssertEqual(1, fetchCount)
        XCTAssertTrue(got.isEmpty)
    }
}
