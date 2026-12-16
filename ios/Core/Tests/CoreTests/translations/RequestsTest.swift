import Core
import XCTest

final class RequestsTest: XCTestCase {
    /// Each call of fetch: the keys it was handed and how to answer them.
    private var calls: [(keys: [String], answer: (String, Fetched<String>) -> Void)] = []

    /// Blocks `Requests` put off to the next turn, run by `nextTurn`.
    private var later: [() -> Void] = []

    private lazy var requests = Requests<String, String>(
        fetch: { [unowned self] keys, onAnswer in calls.append((keys, onAnswer)) },
        later: { [unowned self] in later.append($0) }
    )

    private func nextTurn() {
        while !later.isEmpty { later.removeFirst()() }
    }

    func testKeysAskedInOneTurnAreFetchedInOneCall() {
        requests.ask("john-3-16") { _ in }
        requests.ask("psalm-23") { _ in }
        requests.ask("john-3-16") { _ in }
        XCTAssertTrue(calls.isEmpty, "nothing is fetched before the turn ends")

        nextTurn()

        XCTAssertEqual([["john-3-16", "psalm-23"]], calls.map(\.keys))
    }

    func testKeysAskedInALaterTurnGoInTheirOwnCall() {
        requests.ask("john-3-16") { _ in }
        nextTurn()
        requests.ask("john-3-16") { _ in }
        requests.ask("psalm-23") { _ in }
        nextTurn()

        XCTAssertEqual([["john-3-16"], ["psalm-23"]], calls.map(\.keys))
    }

    func testEachKeyOfACallIsAnsweredOnItsOwn() throws {
        var got: [String] = []
        var missing = 0
        requests.ask("john-3-16") { got.append($0) }
        requests.ask("psalm-23", onMissing: { missing += 1 }) { got.append($0) }
        requests.ask("romans-8-28") { got.append($0) }
        nextTurn()
        let answer = try XCTUnwrap(calls.first).answer
        XCTAssertEqual(1, calls.count)

        answer("john-3-16", .found("For God so loved"))
        answer("psalm-23", .notFound)
        answer("romans-8-28", .unavailable("offline"))

        XCTAssertEqual(["For God so loved"], got)
        XCTAssertEqual(1, missing)
        requests.retry()
        nextTurn()
        XCTAssertEqual(["romans-8-28"], calls.last?.keys, "only the key with no answer yet is fetched again")
    }
}
