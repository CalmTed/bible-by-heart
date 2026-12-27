import Foundation

/// Calls bbh-api over HTTPS. Every call blocks, so it runs on the task executor, never on the
/// main thread; calls from several workers at once are safe.
///
/// Before a call it makes sure the server speaks a contract this app knows (`ApiVersion`). The
/// server's version is remembered for `versionCheckIntervalMs`, so a burst of calls asks once,
/// and a server updated meanwhile is noticed soon after. An incompatible server is not called.
///
/// `host` is the API's root, `https://` and ending in `/`. `send` and `nowMillis` are replaced
/// only by tests; `nowMillis` has to be a clock that never goes back.
public final class ApiClient: @unchecked Sendable {
    public enum Method: String, Sendable {
        case get = "GET"
        case post = "POST"
        case delete = "DELETE"
    }

    public static let versionCheckIntervalMs: Int64 = 60_000

    /// The server's refusals are one short sentence; a proxy's error page is cut to this.
    static let maxMessageChars = 500

    /// How the app names itself, so the server counts requests by app and version; nothing about the person.
    static let userAgent =
        "BibleByHeart/\(Bundle.main.object(forInfoDictionaryKey: "CFBundleShortVersionString") as? String ?? "unknown") (iOS)"

    /// Far above the largest answer (a long passage's text); stops a runaway body.
    static let maxBodyBytes = 4 * 1024 * 1024

    private let host: String
    private let send: HttpSend
    private let nowMillis: @Sendable () -> Int64

    /// Held while the version is asked, so calls made meanwhile wait for its answer instead of asking too.
    private let versionLock = NSLock()
    private var knownServerVersion: String?
    private var knownAtMillis: Int64 = 0

    public init?(
        host: String,
        send: @escaping HttpSend = HttpsSend.send,
        nowMillis: @escaping @Sendable () -> Int64 = { Int64(ProcessInfo.processInfo.systemUptime * 1000) }
    ) {
        guard host.hasPrefix("https://"), host.hasSuffix("/") else { return nil }
        self.host = host
        self.send = send
        self.nowMillis = nowMillis
    }

    /// Calls `endpoint` with `query` added to its path, sending `body` as JSON when given.
    public func call(
        _ method: Method,
        _ endpoint: ApiEndpoint,
        body: JsonValue? = nil,
        query: [(String, String)] = [],
        accessToken: String? = nil
    ) -> ApiResult {
        if let refusal = checkVersion() { return refusal }
        return exchange(method, endpoint.path + Self.queryString(query), body, accessToken)
    }

    static func queryString(_ query: [(String, String)]) -> String {
        guard !query.isEmpty else { return "" }
        return "?" + query.map { "\(formEncode($0.0))=\(formEncode($0.1))" }.joined(separator: "&")
    }

    /// `application/x-www-form-urlencoded` over UTF-8, as Java's `URLEncoder` writes it: letters,
    /// digits and `.-*_` stay, a space is `+`, every other byte `%XX`.
    static func formEncode(_ text: String) -> String {
        var out = ""
        for byte in text.utf8 {
            switch byte {
            case UInt8(ascii: "a")...UInt8(ascii: "z"), UInt8(ascii: "A")...UInt8(ascii: "Z"),
                UInt8(ascii: "0")...UInt8(ascii: "9"), UInt8(ascii: "."), UInt8(ascii: "-"),
                UInt8(ascii: "*"), UInt8(ascii: "_"):
                out.unicodeScalars.append(Unicode.Scalar(byte))
            case UInt8(ascii: " "):
                out += "+"
            default:
                out += "%" + String(byte, radix: 16, uppercase: true).leftPadded(to: 2)
            }
        }
        return out
    }

    /// Nil when the server is compatible; otherwise why the call cannot go ahead.
    private func checkVersion() -> ApiResult? {
        versionLock.lock()
        defer { versionLock.unlock() }
        let version: String
        if let known = knownServerVersion, (0..<Self.versionCheckIntervalMs).contains(nowMillis() - knownAtMillis) {
            version = known
        } else {
            let answer = exchange(.get, ApiEndpoint.apiVersion.path, nil, nil)
            guard case .ok(let body) = answer else { return answer }
            guard let read = Self.readVersion(body) else { return .noAnswer(reason: "the version answer is not the API's") }
            knownServerVersion = read
            knownAtMillis = nowMillis()
            version = read
        }
        return ApiVersion.isCompatible(version) ? nil : .incompatible(serverVersion: version)
    }

    private static func readVersion(_ body: String) -> String? {
        guard let answer = try? Json.decode(body), case .string(let version) = answer["version"] else { return nil }
        return version
    }

    private func exchange(_ method: Method, _ path: String, _ body: JsonValue?, _ accessToken: String?) -> ApiResult {
        guard let url = URL(string: host + path) else { return .noAnswer(reason: "not a URL: \(path)") }
        var headers = ["Accept": "application/json", "User-Agent": Self.userAgent]
        if let accessToken { headers["Authorization"] = "Bearer \(accessToken)" }
        var bytes: Data?
        if let body {
            guard let text = try? Json.encode(body) else { return .noAnswer(reason: "the body is not JSON") }
            bytes = Data(text.utf8)
            headers["Content-Type"] = "application/json; charset=utf-8"
        }
        switch send(HttpRequest(url: url, method: method.rawValue, headers: headers, body: bytes)) {
        case .failed(let reason):
            return .noAnswer(reason: reason)
        case .answered(let status, let data):
            if data.count > Self.maxBodyBytes { return .noAnswer(reason: "answer larger than \(Self.maxBodyBytes) bytes") }
            let text = String(decoding: data, as: UTF8.self)
            switch status {
            case 200...299: return .ok(body: text)
            case 100...599: return .refused(status: status, message: String(text.prefix(Self.maxMessageChars)))
            default: return .noAnswer(reason: "not an HTTP answer")
            }
        }
    }
}

extension String {
    fileprivate func leftPadded(to length: Int) -> String { String(repeating: "0", count: max(0, length - count)) + self }
}
