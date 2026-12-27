/// The rules the sign-in forms check as each field is typed and again before they send anything;
/// the API checks them again. Each field has one function that names the rule its text breaks, or
/// nil when the text holds it.
public enum AccountForm {
    /// How many digits a sign-in code has.
    public static let codeLength = 6

    private static let unauthorized = 401
    private static let tooManyRequests = 429
    private static let badGateway = 502

    /// An email the API accepts.
    public static func emailBreaks(_ text: String) -> AccountRule? { Report.isEmail(text) ? nil : .email }

    /// The digits of a sign-in code, read from what was typed or pasted: spaces and dashes between them are dropped.
    public static func code(_ typed: String) -> String { String(typed.filter(isDigit)) }

    /// A sign-in code: six digits, nothing else but spaces and dashes between them.
    public static func codeBreaks(_ text: String) -> AccountRule? {
        text.allSatisfy { isDigit($0) || $0 == " " || $0 == "-" } && code(text).count == codeLength ? nil : .code
    }

    /// What a refused request for a code is told: wait, when one was sent less than a minute ago
    /// or the server limits the requests; the email could not be sent; or a check of what was typed.
    public static func codeRequestRefusal(_ status: Int) -> CodeRefusal {
        if limited(status) { return .wait }
        return status == badGateway ? .notSent : .checkInput
    }

    /// What a refused sign-in with a code is told: the code is wrong or has run out; a wait, once
    /// the server has limited the tries; or a check of what was typed.
    public static func codeSignInRefusal(_ status: Int) -> CodeRefusal {
        if status == unauthorized { return .wrong }
        return limited(status) ? .wait : .checkInput
    }

    /// The server has limited the tries of this phone or this email for a while.
    public static func limited(_ status: Int) -> Bool { status == tooManyRequests }

    /// Only the ASCII digits: another script's digits are no code the server sends.
    private static func isDigit(_ c: Character) -> Bool { ("0"..."9").contains(c) }
}
