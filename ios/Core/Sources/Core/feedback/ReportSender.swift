/// Hands one `Report` to the API. The call blocks: run it on the task executor.
public struct ReportSender: Sendable {
    public enum Outcome: Equatable, Sendable {
        /// The API has the report, now or from an earlier try.
        case taken
        /// The API will never take this report as it is, so trying again cannot help.
        case refused
        /// Not now: offline, the server is busy or limits how many reports it takes.
        case later
    }

    private let api: ApiClient

    public init(api: ApiClient) { self.api = api }

    public func send(_ report: Report) -> Outcome {
        switch api.call(.post, .feedbackReport, body: .object(Self.body(report))) {
        case .ok: .taken
        // The API answers a report it cannot read with 400; every other refusal (too many
        // reports, a server error, a server without this endpoint yet) can pass.
        case .refused(let status, _): status == 400 ? .refused : .later
        case .noAnswer, .incompatible: .later
        }
    }

    /// The report's fields; the email only when the person gave one.
    static func body(_ report: Report) -> JsonObject {
        var body = JsonObject()
        body["id"] = .string(report.id)
        body["text"] = .string(report.text)
        body["screen"] = .string(report.screen)
        body["appVersion"] = .string(report.appVersion)
        body["androidVersion"] = .string(report.systemVersion)
        if let email = report.email { body["email"] = .string(email) }
        return body
    }
}
