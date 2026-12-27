/// The topic a suggested passage belongs to, so a picker can group passages and lean towards the
/// topics a person keeps choosing. Topics name a situation or a goal someone brings to scripture
/// (suffering, purity, who I am in Christ), never a bare subject. They come with the dataset, in
/// the order they are shown: `code` is how its passages name one, `english` and `ukrainian` how it
/// reads.
public struct SuggestionTheme: Hashable, Sendable {
    public let code: String
    private let english: String
    private let ukrainian: String

    public init(code: String, english: String, ukrainian: String) {
        self.code = code
        self.english = english
        self.ukrainian = ukrainian
    }

    /// Its name in the language of the interface, whatever the translation.
    public func name(_ interfaceLanguage: BookNameLanguage) -> String {
        interfaceLanguage == .english ? english : ukrainian
    }
}
