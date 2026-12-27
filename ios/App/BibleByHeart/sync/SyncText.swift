import Core
import Foundation

/// What the settings row and the sync screen say of sync, in plain words.
@MainActor
enum SyncText {
    static func line(_ strings: Strings, _ state: SyncState) -> String {
        switch state.line {
        case .off: strings("settings_sync_off")
        case .running: strings("settings_sync_running")
        case .historyLeft: strings.format("settings_sync_history_left", Int(state.historyLeft ?? 0))
        case .offline: strings("settings_sync_offline")
        case .refused: strings("settings_sync_refused")
        case .never: strings("settings_sync_never")
        case .last: last(strings, state)
        }
    }

    /// When a sync last went to the end, or that none did yet.
    static func last(_ strings: Strings, _ state: SyncState) -> String {
        guard let at = state.lastAt else { return strings("settings_sync_never") }
        return strings.format("settings_sync_last", syncedAt(strings, at))
    }

    static func advice(_ advice: SyncAdvice) -> String {
        switch advice {
        case .offline: "sync_advice_offline"
        case .server: "sync_advice_server"
        case .busy: "sync_advice_busy"
        case .signIn: "sync_advice_sign_in"
        case .paused: "sync_advice_paused"
        case .report: "sync_advice_report"
        }
    }

    /// What came back, as it was said: technical, for a report.
    static func detail(_ strings: Strings, _ detail: SyncDetail) -> String {
        guard let status = detail.status else { return strings.format("sync_no_answer", detail.text) }
        return strings.format("sync_server_said", status, detail.text)
    }

    /// The time alone today, else the date with it, in the interface's language.
    private static func syncedAt(_ strings: Strings, _ at: Int64) -> String {
        let date = Date(timeIntervalSince1970: TimeInterval(at) / 1000)
        guard Calendar.current.isDateInToday(date) else { return momentLabel(at, now: Date(), locale: strings.locale) }
        let format = DateFormatter()
        format.locale = strings.locale
        format.dateFormat = "HH:mm"
        return format.string(from: date)
    }
}
