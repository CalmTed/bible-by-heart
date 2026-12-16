import Core
import Foundation

/// The words the app says, in the interface language rather than the phone's: read from that
/// language's `.lproj` (written from the Android app's strings by scripts/iosStrings.mjs), with
/// numbers and plurals formatted by that language's rules. Every screen asks it; no screen
/// spells out its own text.
struct Strings {
    let language: AppLanguage
    let locale: Locale
    private let bundle: Bundle

    init(language: AppLanguage) {
        self.language = language
        locale = Locale(identifier: language.code)
        bundle = Bundle.main.path(forResource: language.code, ofType: "lproj").flatMap(Bundle.init(path:)) ?? .main
    }

    /// The strings of the interface language: the one `chosen` in settings, else the phone's.
    static func current(chosen: AppLanguage?) -> Strings {
        Strings(language: AppLanguage.current(chosen: chosen, phoneLanguage: phoneLanguage))
    }

    /// The code of the phone's first language, which may be one the interface is not in; nil
    /// when it names none.
    static var phoneLanguage: String? {
        Locale.preferredLanguages.first.flatMap { Locale(identifier: $0).language.languageCode?.identifier }
    }

    /// The string `key`.
    func callAsFunction(_ key: String) -> String {
        bundle.localizedString(forKey: key, value: nil, table: nil)
    }

    /// The string `key` with `arguments` put in, as Android's `getString(id, args)`.
    func format(_ key: String, _ arguments: any CVarArg...) -> String {
        String(format: self(key), locale: locale, arguments: arguments)
    }

    /// The plural `key` for `count`, which is its first argument, with `more` after it.
    func plural(_ key: String, _ count: Int, _ more: any CVarArg...) -> String {
        String(format: self(key), locale: locale, arguments: [count as any CVarArg] + more)
    }

    /// The items of the array `name`, in order.
    func array(_ name: String) -> [String] {
        var items: [String] = []
        while true {
            let key = "\(name).\(items.count)"
            let item = self(key)
            if item == key { return items }
            items.append(item)
        }
    }
}
