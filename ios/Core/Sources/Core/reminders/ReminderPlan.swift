import Foundation

/// When the next reminders are due: none while reminders are off; otherwise the coming moments at
/// the usual time, or at the time the person set by hand when the usual time is off.
public enum ReminderPlan {
    /// How many reminders are set ahead. The system shows them without the app running, so the
    /// days after them get theirs once the app is opened or a session ends.
    public static let ahead = 14

    /// The coming reminders as of `now` in `zone`, from the settings and the history stored in
    /// `parts`: its days trained and its last month. Disk work: run it through `Storage`.
    public static func load(_ parts: Storage.Parts, now: Int64, zone: TimeZone) throws -> [Int64] {
        let settings = try parts.settings.read()
        guard settings.reminders else { return [] }
        let recent = try parts.history.since(ReminderTimes.lookbackStart(now))
        let trained = TrainedDays.of(try parts.history.days(zone, testsFrom: nil), zone)
        return upcoming(settings, trained, recent, now: now, zone: zone, count: ahead)
    }

    /// The time a reminder at the usual time comes at as of `now` in `zone`. Disk work: run it through `Storage`.
    public static func usualTime(_ parts: Storage.Parts, now: Int64, zone: TimeZone) throws -> LocalTime {
        ReminderTimes.usualTime(try parts.history.since(ReminderTimes.lookbackStart(now)), now: now, zone: zone)
    }

    /// Whether the day of `now` in `zone` is trained already, so nothing reminds of it. Disk work: run it through `Storage`.
    public static func trainedToday(_ parts: Storage.Parts, now: Int64, zone: TimeZone) throws -> Bool {
        TrainedDays.of(try parts.history.days(zone, testsFrom: nil), zone).contains(LocalDate.of(now, in: zone))
    }

    /// The next reminder as of `now` in `zone`; `trained` are the days trained, `recent` the
    /// history of at least the last month (see `ReminderTimes.usualTime`).
    public static func next(_ settings: Settings, _ trained: TrainedDays, _ recent: [HistoryEntry], now: Int64, zone: TimeZone) -> Int64? {
        upcoming(settings, trained, recent, now: now, zone: zone, count: 1).first
    }

    /// The next `count` reminders as of `now` in `zone`, one a day on the days not trained.
    public static func upcoming(
        _ settings: Settings, _ trained: TrainedDays, _ recent: [HistoryEntry], now: Int64, zone: TimeZone, count: Int
    ) -> [Int64] {
        guard settings.reminders else { return [] }
        let at = settings.smartReminderTime ? ReminderTimes.usualTime(recent, now: now, zone: zone) : settings.reminderTime
        var moments: [Int64] = []
        var after = now
        while moments.count < count, let moment = ReminderTimes.next(after, zone: zone, trained: trained, at: at) {
            moments.append(moment)
            // The next one comes on a later day.
            after = LocalDate.of(moment, in: zone).plusDays(1).start(in: zone) - 1
        }
        return moments
    }
}
