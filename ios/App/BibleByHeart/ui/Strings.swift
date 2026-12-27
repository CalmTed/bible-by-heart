import Core
import Foundation

/// The words the app says, in the interface language rather than the phone's: read from that
/// language's `.lproj` (written from the Android app's strings by scripts/iosStrings.mjs), with
/// arguments and plural forms put in by `TextFormat`, so numbers read as on Android. Every
/// screen asks it; no screen spells out its own text.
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
    func format(_ key: String, _ arguments: Any...) -> String {
        TextFormat.fill(self(key), arguments)
    }

    /// The plural `key` in the form `count` takes, with `count` as its first argument and `more`
    /// after it, as Android's `getQuantityString`.
    func plural(_ key: String, _ count: Int, _ more: Any...) -> String {
        let formKey = "\(key).\(TextFormat.pluralForm(count, language))"
        let form = self(formKey)
        return TextFormat.fill(form == formKey ? self("\(key).other") : form, [count] + more)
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
