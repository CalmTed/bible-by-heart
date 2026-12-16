/// A translation bbh-api serves text for, under `id`. `name` is its own short title.
public struct ShippedTranslation: Equatable, Sendable {
    public let id: String
    public let name: String
    public let language: BookNameLanguage
}

/// The translations the app offers with a text source, and which one a person starts with. Every
/// list of translations is offered in `inOrder`.
public enum ShippedTranslations {
    public static let turkoniak = "ukr-turk"
    public static let synodal = "rus-syn"
    public static let kjv = "eng-kjv"

    public static let all: [ShippedTranslation] = [
        ShippedTranslation(id: turkoniak, name: "Турконяк", language: .ukrainian),
        ShippedTranslation(id: "ukr-ogi", name: "Огієнко", language: .ukrainian),
        ShippedTranslation(id: "ukr-hom", name: "Хоменко", language: .ukrainian),
        ShippedTranslation(id: "ukr-kul", name: "Куліш і Пулюй", language: .ukrainian),
        ShippedTranslation(id: kjv, name: "KJV", language: .english),
        ShippedTranslation(id: TranslationText.esv, name: "ESV", language: .english),
        ShippedTranslation(id: synodal, name: "Синодальний", language: .russian),
    ]

    public static func of(_ id: String) -> ShippedTranslation? { all.first { $0.id == id } }

    /// The translation a person whose phone's first language is `phoneLanguage` starts with:
    /// Турконяк on a Ukrainian phone, the Synodal on a Russian one, otherwise the KJV.
    public static func defaultFor(_ phoneLanguage: String?) -> String {
        switch phoneLanguage?.lowercased() {
        case "uk": turkoniak
        case "ru": synodal
        default: kjv
        }
    }

    /// The translation a new passage starts in: `stored` when it is one offered, else the one
    /// `defaultFor` gives for the language the interface speaks: `interfaceChosen` when the person
    /// chose one in settings, else the phone's first language `phoneLanguage`.
    public static func chosen(_ stored: String?, _ interfaceChosen: AppLanguage?, _ phoneLanguage: String?) -> String {
        if let stored, of(stored) != nil { return stored }
        return defaultFor(interfaceChosen?.code ?? phoneLanguage)
    }

    /// All of them, those in `first` ahead of the rest, the Russian ones always at the bottom.
    /// Within each group they keep the order of `all`.
    public static func inOrder(_ first: BookNameLanguage) -> [ShippedTranslation] {
        func group(_ translation: ShippedTranslation) -> Int {
            if translation.language == .russian { return 2 }
            return translation.language == first ? 0 : 1
        }
        // A stable sort: Swift's `sorted` is not promised to be one, so the groups are filtered in turn.
        return (0...2).flatMap { rank in all.filter { group($0) == rank } }
    }
}
