import Core
import Foundation

/// What `FakeServer` answers one path with: a status and a body, or no answer at all.
struct ServerAnswer {
    let status: Int
    let body: String
    let failure: String?

    init(_ status: Int, _ body: String = "", failure: String? = nil) {
        self.status = status
        self.body = body
        self.failure = failure
    }
}

/// Stands in for the network in tests: answers by path (the query is ignored) and keeps every
/// request it was sent. Hand `send` to an `ApiClient`.
final class FakeServer: @unchecked Sendable {
    private let lock = NSLock()
    private var answers: [String: ServerAnswer] = [:]
    private var sentRequests: [HttpRequest] = []

    subscript(endpoint: ApiEndpoint) -> ServerAnswer? {
        get { locked { answers[endpoint.path] } }
        set { locked { answers[endpoint.path] = newValue } }
    }

    var sent: [HttpRequest] { locked { sentRequests } }

    var send: HttpSend {
        { [self] request in
            locked {
                sentRequests.append(request)
                let path = String(request.url.path.dropFirst())
                let answer = answers[path] ?? ServerAnswer(404, "Not found")
                if let failure = answer.failure { return .failed(reason: failure) }
                return .answered(status: answer.status, body: Data(answer.body.utf8))
            }
        }
    }

    func calls(_ endpoint: ApiEndpoint) -> Int { sent.filter { $0.url.path == "/" + endpoint.path }.count }

    /// Answers the version check with `version`.
    func speaks(_ version: String = ApiVersion.current) {
        self[.apiVersion] = ServerAnswer(200, "{\"version\":\"\(version)\"}")
    }

    private func locked<T>(_ work: () -> T) -> T {
        lock.lock()
        defer { lock.unlock() }
        return work()
    }
}

/// A clock that stands still unless a test moves `now`.
final class TestClock: @unchecked Sendable {
    var now: Int64 = 1_000
}

/// A client of `server` at a test host, on `clock`.
func testClient(_ server: FakeServer, clock: TestClock = TestClock()) -> ApiClient {
    guard let client = ApiClient(host: "https://api.test/", send: server.send, nowMillis: { clock.now }) else {
        preconditionFailure("the test host is an https root")
    }
    return client
}
