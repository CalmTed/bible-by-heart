/// One screen of a saved stack: its kind, what it wrote to be built again, and the state of its
/// views that have restoration ids, such as a scroll position or typed text.
public struct SavedScreen: Equatable, Sendable {
    public let kind: String
    public let state: JsonObject
    public let views: JsonObject

    public init(kind: String, state: JsonObject = JsonObject(), views: JsonObject = JsonObject()) {
        self.kind = kind
        self.state = state
        self.views = views
    }
}

/// The navigator's stack as text the system keeps while the app is away and ended, and the stack
/// built again from it.
///
/// The system keeps it with the scene's restoration activity, so screens save ids and positions,
/// never data they can load again.
public enum SavedStack {
    private static let kindKey = "kind"
    private static let stateKey = "state"
    private static let viewsKey = "views"

    /// The screens, bottom first, as text.
    public static func save(_ screens: [SavedScreen]) -> String {
        let entries: [JsonValue] = screens.map { screen in
            .object(
                JsonObject([
                    (kindKey, .string(screen.kind)),
                    (stateKey, .object(screen.state)),
                    (viewsKey, .object(screen.views)),
                ]))
        }
        // Strings and objects only: nothing in them can fail to encode.
        return (try? Json.encode(.array(entries))) ?? "[]"
    }

    /// The saved screens, bottom first, each built by `create`, which gives nil for a kind this
    /// app does not know. Nil when nothing usable is saved, so the app starts at its first
    /// screen rather than on part of a stack.
    public static func restore<S>(_ saved: String, create: (SavedScreen) -> S?) -> [S]? {
        guard case .array(let entries)? = try? Json.decode(saved), !entries.isEmpty else { return nil }
        var screens: [S] = []
        for entry in entries {
            guard case .string(let kind)? = entry[kindKey] else { return nil }
            let found = SavedScreen(kind: kind, state: object(entry[stateKey]), views: object(entry[viewsKey]))
            guard let screen = create(found) else { return nil }
            screens.append(screen)
        }
        return screens
    }

    private static func object(_ value: JsonValue?) -> JsonObject {
        if case .object(let object)? = value { return object }
        return JsonObject()
    }
}
