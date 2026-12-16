import Foundation

/// The order of a bank of missing words: alphabetical as a reader of the passage's language
/// orders them (a shipped translation's language; own text's, the phone's), so one passage gives
/// the same bank on every phone and on both platforms. Equal ones keep their order.
public enum BankOrder {
    public static func sorted<T>(_ items: [T], _ passage: Passage, by text: (T) -> String) -> [T] {
        let language = passage.translationId.flatMap { ShippedTranslations.of($0)?.language }
        let locale = language.map { Locale(identifier: $0.code) } ?? Locale.current
        return PassageList.stable(items) { text($0).compare(text($1), locale: locale) == .orderedAscending }
    }
}
