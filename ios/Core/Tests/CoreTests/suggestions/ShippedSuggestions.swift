import Core
import Foundation

/// The dataset the iPhone app ships (ios/App/BibleByHeart/assets), and Android's beside it.
enum ShippedSuggestions {
    private static let repo: URL = URL(fileURLWithPath: #filePath)
        .deletingLastPathComponent()
        .deletingLastPathComponent()
        .deletingLastPathComponent()
        .deletingLastPathComponent()
        .deletingLastPathComponent()
        .deletingLastPathComponent()

    static let iosFile = repo.appendingPathComponent("ios/App/BibleByHeart/assets/\(Suggestions.fileName)")
    static let androidFile = repo.appendingPathComponent("native/app/src/main/assets/\(Suggestions.fileName)")
    static let androidStrings = repo.appendingPathComponent("native/app/src/main/res/values/strings.xml")

    /// The iPhone app's dataset, read once.
    static func dataset() throws -> Suggestions { try read.get() }

    /// Set once and only read after: no test writes it.
    nonisolated(unsafe) private static let read: Result<Suggestions, any Error> = Result { try Suggestions.load(iosFile) }
}
