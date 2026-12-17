/// How a sign-in with Google or Apple ended, and the notice the form then shows; nil when there is
/// nothing to say. None is a failure of the app: learning goes on without an account.
public enum ProviderOutcome: Equatable, Sendable {
    case signedIn

    /// The person closed the provider's sheet.
    case cancelled

    /// The phone cannot show the provider's sheet.
    case notOnPhone

    /// The provider's sheet gave no token.
    case noToken

    /// The server did not take the provider's token.
    case refused

    /// The server has limited the tries.
    case limited

    /// The server did not answer.
    case noAnswer

    /// The key of the notice for a sign-in with `provider` that ended so.
    public func notice(_ provider: OauthProvider) -> String? {
        switch self {
        case .signedIn, .cancelled: nil
        case .notOnPhone: "\(provider.rawValue)_not_on_phone"
        case .noToken: "\(provider.rawValue)_failed"
        case .refused: "\(provider.rawValue)_refused"
        case .limited: "sign_in_wait"
        case .noAnswer: "account_no_answer"
        }
    }

    /// How the server's part ended, once the provider gave its token.
    public static func of(_ result: AccountResult<Void>) -> ProviderOutcome {
        switch result {
        case .done: .signedIn
        case .refused(let status, _): AccountForm.limited(status) ? .limited : .refused
        case .unavailable: .noAnswer
        }
    }
}
