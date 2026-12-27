package com.calmted.biblebyheart.sync

import android.content.Context
import com.calmted.biblebyheart.R
import com.calmted.biblebyheart.stats.momentLabel
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** What the settings row and the sync screen say of sync, in plain words. */
internal object SyncText {
    fun line(context: Context, state: SyncState): String = when (state.line) {
        SyncLine.OFF -> context.getString(R.string.settings_sync_off)
        SyncLine.RUNNING -> context.getString(R.string.settings_sync_running)
        SyncLine.HISTORY_LEFT -> context.getString(R.string.settings_sync_history_left, state.historyLeft ?: 0L)
        SyncLine.OFFLINE -> context.getString(R.string.settings_sync_offline)
        SyncLine.REFUSED -> context.getString(R.string.settings_sync_refused)
        SyncLine.NEVER -> context.getString(R.string.settings_sync_never)
        SyncLine.LAST -> last(context, state)
    }

    /** When a sync last went to the end, or that none did yet. */
    fun last(context: Context, state: SyncState): String {
        val at = state.lastAt ?: return context.getString(R.string.settings_sync_never)
        return context.getString(R.string.settings_sync_last, syncedAt(context, at))
    }

    fun advice(advice: SyncAdvice): Int = when (advice) {
        SyncAdvice.OFFLINE -> R.string.sync_advice_offline
        SyncAdvice.SERVER -> R.string.sync_advice_server
        SyncAdvice.BUSY -> R.string.sync_advice_busy
        SyncAdvice.SIGN_IN -> R.string.sync_advice_sign_in
        SyncAdvice.PAUSED -> R.string.sync_advice_paused
        SyncAdvice.REPORT -> R.string.sync_advice_report
    }

    /** What came back, as it was said: technical, for a report. */
    fun detail(context: Context, detail: SyncDetail): String =
        if (detail.status == null) {
            context.getString(R.string.sync_no_answer, detail.text)
        } else {
            context.getString(R.string.sync_server_said, detail.status, detail.text)
        }

    /** The time alone today, else the date with it, in the interface's language. */
    private fun syncedAt(context: Context, at: Long): String {
        val zone = ZoneId.systemDefault()
        val locale = context.resources.configuration.locales[0]
        val time = Instant.ofEpochMilli(at).atZone(zone)
        if (time.toLocalDate() != LocalDate.now(zone)) return momentLabel(at, System.currentTimeMillis(), zone, locale)
        return DateTimeFormatter.ofPattern("HH:mm", locale).format(time)
    }
}
