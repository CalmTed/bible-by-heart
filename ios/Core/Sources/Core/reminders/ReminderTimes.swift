/// The time of day reminders come at.
public enum ReminderTimes {
    /// The time a reminder comes at when nothing else sets one.
    public static let fallback = LocalTime(checked: 8, 0)
}
