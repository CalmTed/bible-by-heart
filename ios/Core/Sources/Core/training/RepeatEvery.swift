/// A passage repeated every so many days: due again that many days after the day its last training
/// counts for, from the start of that day. Training's order and the passage editor both ask here.
public enum RepeatEvery {
    /// The most days the editor offers between repeats.
    public static let most = 99

    /// How many days `passage` is repeated every; nil when it is not repeated.
    public static func days(_ passage: Passage) -> Int? { passage.repeatReminderOn ? passage.repeatEveryDays : nil }

    /// `passage` repeated every `days` days, or not repeated when nil.
    public static func set(_ passage: Passage, _ days: Int?) -> Passage {
        var repeated = passage
        repeated.repeatEveryDays = days
        repeated.repeatReminderOn = days != nil
        return repeated
    }

    /// Whether `passage`, last trained on `lastDay` (nil for never), is due on `today`: it is
    /// repeated every so many days, and the day it is due on has come.
    public static func due(_ passage: Passage, _ lastDay: LocalDate?, _ today: LocalDate) -> Bool {
        guard let days = days(passage) else { return false }
        return nextDay(days, lastDay, today) == today
    }

    /// The day a passage repeated every `days` days and last trained on `lastDay` (nil for never)
    /// is due on, as shown: `today` when that day has come already.
    public static func nextDay(_ days: Int, _ lastDay: LocalDate?, _ today: LocalDate) -> LocalDate {
        guard let lastDay else { return today }
        return max(lastDay.plusDays(Int64(days)), today)
    }

    /// One day more than `days`, from not repeated to every day; at most `most`.
    public static func more(_ days: Int?) -> Int { min((days ?? 0) + 1, most) }

    /// One day fewer than `days`; below every day it is no longer repeated.
    public static func fewer(_ days: Int?) -> Int? {
        guard let days, days > 1 else { return nil }
        return min(days, most + 1) - 1
    }
}
