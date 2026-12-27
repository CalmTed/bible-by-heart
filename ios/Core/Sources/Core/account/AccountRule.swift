/// A rule a field of a sign-in form can break; the field shows it under it.
public enum AccountRule: Sendable {
    case email
    case code

    /// The key of the line the field shows under it.
    public var key: String {
        switch self {
        case .email: "account_rule_email"
        case .code: "account_rule_code"
        }
    }
}
