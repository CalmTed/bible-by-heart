import Core

/// How a target levels rise to by themselves is said.
enum LevelTargetText {
    /// `target` as a choice: what it asks and its level, "Word by word · up to level 4".
    @MainActor
    static func choice(_ strings: Strings, _ target: LevelTarget) -> String {
        strings.format("level_target_choice", strings(name(target)), target.level.number)
    }

    private static func name(_ target: LevelTarget) -> String {
        switch target {
        case .address: "level_target_address"
        case .words: "level_target_words"
        case .whole: "level_target_whole"
        }
    }
}
