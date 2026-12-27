/// The number puzzle that turns developer mode on: the screen shows a number, and only someone
/// who works out its answer gets the developer rows.
public enum DeveloperPassword {
    /// The number a puzzle shows is drawn from 0 to this, both ends included.
    public static let largestNumber = 10000

    /// The answer to `number`: 17 times it, modulo 9999.
    public static func answerFor(_ number: Int) -> Int { (number * 17) % 9999 }

    /// A number for the next puzzle.
    public static func newNumber<R: RandomNumberGenerator>(_ random: inout R) -> Int {
        Int.random(in: 0...largestNumber, using: &random)
    }

    /// Whether `typed` is the answer to `number`; the text is compared as typed, without spaces around it.
    public static func isAnswer(_ number: Int, _ typed: String) -> Bool {
        typed.trimmingCharacters(in: .whitespaces) == String(answerFor(number))
    }
}
