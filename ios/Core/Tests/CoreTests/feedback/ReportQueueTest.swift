import Core
import XCTest

final class ReportQueueTest: XCTestCase {
    /// The phone's waiting reports, oldest first, and what the queue did with them.
    private final class Phone: @unchecked Sendable {
        var waiting: [Report] = []
        var sent: [String] = []
        var logged: [String] = []
        var outcome: (Report) -> ReportSender.Outcome = { _ in .taken }
    }

    private let phone = Phone()
    private lazy var queue = ReportQueue(
        send: { [phone] report in
            phone.sent.append(report.id)
            return phone.outcome(report)
        },
        log: { [phone] in phone.logged.append($0) }
    )

    private func report(_ id: String) -> Report {
        Report(id: id, createdAt: 0, text: "text", screen: "home", appVersion: "0.3.19", systemVersion: "26.3")
    }

    private func sendWaiting() throws -> Int {
        try queue.sendWaiting(oldest: { phone.waiting.first }, remove: { id in phone.waiting.removeAll { $0.id == id } })
    }

    func testEveryWaitingReportIsSentOldestFirstAndLeavesThePhone() throws {
        phone.waiting = [report("a"), report("b"), report("c")]
        XCTAssertEqual(3, try sendWaiting())
        XCTAssertEqual(["a", "b", "c"], phone.sent)
        XCTAssertEqual([], phone.waiting)
    }

    func testTheFirstReportThatHasToWaitStopsTheRoundAndStaysWithTheOnesAfterIt() throws {
        phone.waiting = [report("a"), report("b"), report("c")]
        phone.outcome = { $0.id == "b" ? .later : .taken }
        XCTAssertEqual(1, try sendWaiting())
        XCTAssertEqual(["a", "b"], phone.sent)
        XCTAssertEqual(["b", "c"], phone.waiting.map(\.id))
    }

    func testARefusedReportLeavesThePhoneWithoutCountingAsTakenAndIsLoggedWithoutItsText() throws {
        phone.waiting = [report("a"), report("b")]
        phone.outcome = { $0.id == "a" ? .refused : .taken }
        XCTAssertEqual(1, try sendWaiting())
        XCTAssertEqual([], phone.waiting)
        XCTAssertEqual(["Report a from home refused by the API, dropped"], phone.logged)
    }

    func testAReportWrittenDuringTheRoundIsSentInIt() throws {
        phone.waiting = [report("a")]
        phone.outcome = { [unowned self] in
            if $0.id == "a" { phone.waiting.append(report("b")) }
            return .taken
        }
        XCTAssertEqual(2, try sendWaiting())
        XCTAssertEqual(["a", "b"], phone.sent)
    }

    func testARoundAskedForWhileOneRunsIsSkipped() throws {
        phone.waiting = [report("a"), report("b")]
        var inner = -1
        phone.outcome = { [unowned self] _ in
            if inner < 0 { inner = (try? sendWaiting()) ?? -2 }
            return .taken
        }
        XCTAssertEqual(2, try sendWaiting())
        XCTAssertEqual(0, inner)
        phone.waiting = [report("c")]
        XCTAssertEqual(1, try sendWaiting())
    }

    func testAReportThatCannotBeRemovedIsNotSentAgainAndAgain() {
        phone.waiting = [report("a")]
        XCTAssertThrowsError(try queue.sendWaiting(oldest: { phone.waiting.first }, remove: { _ in }))
        XCTAssertEqual(["a"], phone.sent)
    }

    func testTheSenderTellsTakenRefusedAndLaterApart() {
        let server = FakeServer()
        server.speaks()
        let sender = ReportSender(api: testClient(server))
        server[.feedbackReport] = ServerAnswer(201, "{}")
        XCTAssertEqual(.taken, sender.send(report("a")))
        server[.feedbackReport] = ServerAnswer(400, "bad")
        XCTAssertEqual(.refused, sender.send(report("a")))
        server[.feedbackReport] = ServerAnswer(429, "too many")
        XCTAssertEqual(.later, sender.send(report("a")))
        server[.feedbackReport] = ServerAnswer(0, failure: "offline")
        XCTAssertEqual(.later, sender.send(report("a")))
    }
}
