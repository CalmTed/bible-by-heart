import Core
import XCTest

final class SuggestionListTest: XCTestCase {
    private struct Offline: Error {}

    private static func list(_ id: String) throws -> Suggestions {
        try Suggestions.read(
            "{\"version\": 3, \"topics\": [{\"code\": \"word\", \"en\": \"The Word\", \"uk\": \"Слово\"}],"
                + " \"passages\": [{\"id\": \"\(id)\", \"theme\": \"word\", \"address\": \"John 3:16\"}], \"popular\": {\"en\": [\"\(id)\"]}}"
        )
    }

    private var answers: [SuggestionList.Answer] = []
    private var waits: [() -> Void] = []
    private var shown: [String] = []
    private var reads: Result<Suggestions, any Error> = .failure(Offline())

    private lazy var source = SuggestionList(
        serve: { [unowned self] in self.answers.append($0) },
        ship: { [unowned self] in $0(self.reads) },
        later: { [unowned self] _, work in self.waits.append(work) },
        report: { _, _ in }
    )

    override func setUpWithError() throws {
        reads = .success(try Self.list("shipped"))
    }

    private func open() {
        source.load { [unowned self] loaded in
            switch loaded {
            case .success(let list): self.shown.append(list.passages.first?.id ?? "empty")
            case .failure: self.shown.append("failed")
            }
        }
    }

    func testTheServedListIsShownAtOnceNextTimeWhileANewerOneIsAskedFor() throws {
        open()
        XCTAssertTrue(shown.isEmpty)
        XCTAssertEqual(1, answers.count)
        XCTAssertEqual(1, waits.count)
        answers[0](.success(try Self.list("served")))
        waits[0]()
        XCTAssertEqual(["served"], shown)

        open()
        XCTAssertEqual(["served", "served"], shown)
        answers[answers.count - 1](.success(try Self.list("newer")))
        XCTAssertEqual(["served", "served"], shown)
        XCTAssertEqual(1, waits.count, "a kept list needs no wait")

        open()
        answers[answers.count - 1](.failure(Offline()))
        XCTAssertEqual(["served", "served", "newer"], shown)
    }

    func testWithNoConnectionTheShippedListIsShownAndTheServerAskedAgainNextTime() throws {
        open()
        answers[0](.failure(Offline()))
        waits[0]()
        XCTAssertEqual(["shipped"], shown)

        open()
        answers[answers.count - 1](.success(try Self.list("served")))
        XCTAssertEqual(["shipped", "served"], shown)
    }

    func testALateAnswerDoesNotChangeTheListInSightButIsShownNextTime() throws {
        open()
        waits[0]()
        answers[0](.success(try Self.list("served")))
        XCTAssertEqual(["shipped"], shown)

        open()
        XCTAssertEqual(["shipped", "served"], shown)
    }

    func testALateFailureChangesNothing() {
        open()
        waits[0]()
        answers[0](.failure(Offline()))
        XCTAssertEqual(["shipped"], shown)
    }

    func testAShippedListThatCannotBeReadIsAFailure() {
        reads = .failure(Offline())
        open()
        answers[0](.failure(Offline()))
        XCTAssertEqual(["failed"], shown)
    }
}
