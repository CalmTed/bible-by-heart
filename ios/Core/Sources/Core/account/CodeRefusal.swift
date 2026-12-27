/// How a code request or a sign-in with a code was refused, and the key of the `notice` the form
/// shows; see `AccountForm`.
public enum CodeRefusal: Sendable {
    /// The code is wrong, used or has run out.
    case wrong
    /// A code went out a moment ago, or the server has limited the tries.
    case wait
    /// The server could not send the email.
    case notSent
    /// The server did not take what was typed.
    case checkInput

    public var notice: String {
        switch self {
        case .wrong: "sign_in_code_wrong"
        case .wait: "sign_in_wait"
        case .notSent: "sign_in_not_sent"
        case .checkInput: "account_check_input"
        }
    }
}
