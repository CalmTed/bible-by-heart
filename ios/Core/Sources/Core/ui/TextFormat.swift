/// How the app's strings take their arguments, as Android's `getString` and
/// `getQuantityString` do: a number is written in plain digits, never grouped ("2026",
/// "1000"), and a plural's form is chosen by the interface language's rule. `Strings` asks it
/// for every string with arguments; no screen formats a number into text by itself.
public enum TextFormat {
    /// `template` with its arguments put in: `%1$@`, `%1$ld` (and `%@`, `%ld`, `%d` in order)
    /// take the argument's text, `%%` is a percent sign.
    public static func fill(_ template: String, _ arguments: [Any]) -> String {
        var result = ""
        var next = 0
        var rest = Substring(template)
        while let percent = rest.firstIndex(of: "%") {
            result += rest[..<percent]
            rest = rest[rest.index(after: percent)...]
            if rest.first == "%" {
                result += "%"
                rest = rest.dropFirst()
                continue
            }
            var position: Int?
            let digits = rest.prefix { $0.isASCII && $0.isNumber }
            if !digits.isEmpty, rest.dropFirst(digits.count).first == "$" {
                position = Int(digits)
                rest = rest.dropFirst(digits.count + 1)
            }
            let conversion = ["@", "ld", "d"].first { rest.hasPrefix($0) }
            guard let conversion else {
                result += "%"
                continue
            }
            rest = rest.dropFirst(conversion.count)
            let index = position.map { $0 - 1 } ?? next
            next = index + 1
            result += arguments.indices.contains(index) ? text(arguments[index]) : ""
        }
        return result + rest
    }

    /// An argument's text: an integer in plain digits with no grouping, anything else as it reads.
    public static func text(_ argument: Any) -> String {
        if let number = argument as? any BinaryInteger { return "\(number)" }
        return "\(argument)"
    }

    /// The plural form `count` takes in `language`, as Android's (CLDR's) rule for whole numbers:
    /// "one" or "other" in English; "one", "few" or "many" in Ukrainian.
    public static func pluralForm(_ count: Int, _ language: AppLanguage) -> String {
        let n = count.magnitude
        switch language {
        case .english:
            return n == 1 ? "one" : "other"
        case .ukrainian:
            let last = n % 10
            let lastTwo = n % 100
            if last == 1, lastTwo != 11 { return "one" }
            if (2...4).contains(last), !(12...14).contains(lastTwo) { return "few" }
            return "many"
        }
    }
}
