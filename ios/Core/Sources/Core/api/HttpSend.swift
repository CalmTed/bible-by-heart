import Foundation

#if canImport(FoundationNetworking)
    import FoundationNetworking
#endif

/// One request as `ApiClient` sends it.
public struct HttpRequest: Sendable {
    public let url: URL
    public let method: String
    public let headers: [String: String]
    public let body: Data?
}

/// What came back: a status and the body (a refused redirect is its own 3xx), or no HTTP answer at all.
public enum HttpAnswer: Sendable {
    case answered(status: Int, body: Data)
    case failed(reason: String)
}

/// Sends a request and blocks until its answer; replaced by a fake server in tests.
public typealias HttpSend = @Sendable (HttpRequest) -> HttpAnswer

/// Sends over HTTPS with the system's URLSession: no cache, no cookies, no redirects.
public enum HttpsSend {
    /// The longest wait for the next bytes, as Android's read timeout; URLSession has no connect timeout of its own.
    private static let readTimeoutSeconds: TimeInterval = 20

    private static let session: URLSession = {
        let configuration = URLSessionConfiguration.ephemeral
        configuration.urlCache = nil
        configuration.requestCachePolicy = .reloadIgnoringLocalCacheData
        configuration.httpShouldSetCookies = false
        configuration.timeoutIntervalForRequest = readTimeoutSeconds
        return URLSession(configuration: configuration, delegate: NoRedirects(), delegateQueue: nil)
    }()

    public static let send: HttpSend = { request in
        guard request.url.scheme == "https" else { return .failed(reason: "not an https URL: \(request.url)") }
        var urlRequest = URLRequest(url: request.url)
        urlRequest.httpMethod = request.method
        urlRequest.httpBody = request.body
        for (name, value) in request.headers { urlRequest.setValue(value, forHTTPHeaderField: name) }
        let box = AnswerBox()
        let done = DispatchSemaphore(value: 0)
        let task = session.dataTask(with: urlRequest) { data, response, error in
            if let response = response as? HTTPURLResponse, error == nil {
                box.answer = .answered(status: response.statusCode, body: data ?? Data())
            } else {
                box.answer = .failed(reason: error.map { "\($0)" } ?? "not an HTTP answer")
            }
            done.signal()
        }
        task.resume()
        done.wait()
        return box.answer ?? .failed(reason: "no answer")
    }

    /// A redirect could lead away from the API's host; the API never sends one.
    private final class NoRedirects: NSObject, URLSessionTaskDelegate, @unchecked Sendable {
        func urlSession(
            _ session: URLSession,
            task: URLSessionTask,
            willPerformHTTPRedirection response: HTTPURLResponse,
            newRequest request: URLRequest,
            completionHandler: @escaping @Sendable (URLRequest?) -> Void
        ) {
            completionHandler(nil)
        }
    }

    /// Written once by the session's queue before the semaphore is signalled, read after the wait.
    private final class AnswerBox: @unchecked Sendable {
        var answer: HttpAnswer?
    }
}
