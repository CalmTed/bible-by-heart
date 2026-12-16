/// A passage repeated every so many days: due again that many days after its last training, from
/// the start of that day. Training's order and the passage editor both ask here.
public enum RepeatEvery {
    /// The most days the editor offers between repeats.
    public static let most = 99

    private static let dayMs: Int64 = 24 * 60 * 60 * 1000

    /// How many days `passage` is repeated every; nil when it is not repeated.
    public static func days(_ passage: Passage) -> Int? { passage.repeatReminderOn ? passage.repeatEveryDays : nil }

    /// `passage` repeated every `days` days, or not repeated when nil.
    public static func set(_ passage: Passage, _ days: Int?) -> Passage {
        var repeated = passage
        repeated.repeatEveryDays = days
        repeated.repeatReminderOn = days != nil
        return repeated
    }

    /// Whether `passage`, last trained at `lastTrainedAt` (nil for never), is due at `now`: it is
    /// repeated every so many days, and the day it is due on has begun.
    public static func due(_ passage: Passage, _ lastTrainedAt: Int64?, _ now: Int64) -> Bool {
        guard let days = days(passage) else { return false }
        return now > dueDay(days, lastTrainedAt) * dayMs
    }

    /// The day a passage repeated every `days` days and last trained at `lastTrainedAt` (nil for
    /// never) is due on, as shown: `today` when that day has come already.
    public static func nextDay(_ days: Int, _ lastTrainedAt: Int64?, _ today: LocalDate) -> LocalDate {
        max(LocalDate(epochDay: dueDay(days, lastTrainedAt)), today)
    }

    /// One day more than `days`, from not repeated to every day; at most `most`.
    public static func more(_ days: Int?) -> Int { min((days ?? 0) + 1, most) }

    /// One day fewer than `days`; below every day it is no longer repeated.
    public static func fewer(_ days: Int?) -> Int? {
        guard let days, days > 1 else { return nil }
        return min(days, most + 1) - 1
    }

    /// The day, counted from the epoch, a passage repeated every `days` days is due on.
    private static func dueDay(_ days: Int, _ lastTrainedAt: Int64?) -> Int64 {
        ((lastTrainedAt ?? 0) + Int64(days) * dayMs) / dayMs
    }
}
