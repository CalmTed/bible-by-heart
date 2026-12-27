/// How one call to the API ended. None of these is an error for the app: it works offline.
public enum ApiResult: Equatable, Sendable {
    /// The server answered with a 2xx status; `body` is its text, usually JSON.
    case ok(body: String)

    /// The server answered with another status; `message` is the text it sent with it.
    case refused(status: Int, message: String)

    /// No usable answer: offline, a timeout, or an answer that is not the API's (a Wi-Fi sign-in
    /// page, a body too large to be ours). `reason` is for the log.
    case noAnswer(reason: String)

    /// The server speaks a contract this app does not know, so it was not called.
    case incompatible(serverVersion: String)
}
