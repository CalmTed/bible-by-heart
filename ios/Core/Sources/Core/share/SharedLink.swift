import Foundation

/// The link the share extension opens the app with, carrying the shared text: the iPhone's way
/// for text shared from another app to reach the app, as Android's share intent does.
public enum SharedLink {
    public static let scheme = "bbh"
    private static let host = "share"
    private static let textKey = "text"

    /// What a query value may hold unescaped: the query's own characters less those that split it
    /// into items or read as a space.
    private static let valueCharacters = CharacterSet.urlQueryAllowed.subtracting(CharacterSet(charactersIn: "&=+;"))

    /// The link carrying `text`; nil when there is no text to carry.
    public static func url(_ text: String) -> URL? {
        guard !text.allSatisfy(\.isWhitespace), let value = text.addingPercentEncoding(withAllowedCharacters: valueCharacters)
        else { return nil }
        var parts = URLComponents()
        parts.scheme = scheme
        parts.host = host
        parts.percentEncodedQuery = "\(textKey)=\(value)"
        return parts.url
    }

    /// The text `url` carries; nil when it is not a share link or carries no text.
    public static func text(_ url: URL) -> String? {
        guard let parts = URLComponents(url: url, resolvingAgainstBaseURL: false),
            parts.scheme?.lowercased() == scheme, parts.host?.lowercased() == host,
            let text = parts.queryItems?.first(where: { $0.name == textKey })?.value,
            !text.allSatisfy(\.isWhitespace)
        else { return nil }
        return text
    }
}
