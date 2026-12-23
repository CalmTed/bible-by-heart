import Core
import UIKit
import UserNotifications

/// Keeps the phone's pending reminders in step with the settings and the history: the coming
/// reminders `ReminderPlan` gives, each a notification the system shows at its moment with a
/// title and a line picked together from the same place in the two lists, among the texts that
/// fit the time it shows (`ReminderTexts`). Tapping one brings the app back where it was left.
@MainActor
enum Reminders {
    /// Sets the coming reminders again in place of those set before; none while reminders are off.
    /// Once today is trained the shown ones go too. Called on each start and return, after the first
    /// test of a day, each finished session and each change of settings.
    static func arm(_ data: AppData, strings: Strings) {
        let texts = OnMain(strings)
        data.planReminders { planned in
            guard case .success(let plan) = planned else { return }
            MainActor.assumeIsolated {
                if plan.trainedToday { UNUserNotificationCenter.current().removeAllDeliveredNotifications() }
                schedule(plan.moments, strings: texts.value)
            }
        }
    }

    /// Shows a reminder now, or tells `off` that notifications are off for the app.
    static func tryNow(strings: Strings, off: @escaping () -> Void) {
        let onOff = OnMain(off)
        let texts = OnMain(strings)
        UNUserNotificationCenter.current().getNotificationSettings { granted in
            let allowed = granted.authorizationStatus == .authorized || granted.authorizationStatus == .provisional
            DispatchQueue.main.async {
                MainActor.assumeIsolated {
                    guard allowed else { return onOff.value() }
                    let content = notice(at: Storage.systemClock(), strings: texts.value)
                    let trigger = UNTimeIntervalNotificationTrigger(timeInterval: 1, repeats: false)
                    UNUserNotificationCenter.current().add(UNNotificationRequest(identifier: tryId, content: content, trigger: trigger))
                }
            }
        }
    }

    private static func schedule(_ moments: [Int64], strings: Strings) {
        let center = UNUserNotificationCenter.current()
        center.removePendingNotificationRequests(withIdentifiers: (0..<ReminderPlan.ahead).map(id))
        var calendar = Calendar(identifier: .gregorian)
        calendar.timeZone = .current
        for (i, moment) in moments.enumerated() {
            let date = Date(timeIntervalSince1970: Double(moment) / 1000)
            let parts = calendar.dateComponents([.year, .month, .day, .hour, .minute], from: date)
            let trigger = UNCalendarNotificationTrigger(dateMatching: parts, repeats: false)
            center.add(UNNotificationRequest(identifier: id(i), content: notice(at: moment, strings: strings), trigger: trigger))
        }
    }

    /// The reminder that shows at `moment`, its text fitting the time it shows.
    private static func notice(at moment: Int64, strings: Strings) -> UNMutableNotificationContent {
        let titles = strings.array("reminder_titles")
        let bodies = strings.array("reminder_bodies")
        var random = SystemRandomNumberGenerator()
        let index = ReminderTexts.pick(min(titles.count, bodies.count), showingAt: moment, in: .current, using: &random)
        let content = UNMutableNotificationContent()
        if index < titles.count, index < bodies.count {
            content.title = titles[index]
            content.body = bodies[index]
        }
        content.sound = .default
        return content
    }

    private static func id(_ i: Int) -> String { "reminder-\(i)" }

    private static let tryId = "reminder-try"
}
