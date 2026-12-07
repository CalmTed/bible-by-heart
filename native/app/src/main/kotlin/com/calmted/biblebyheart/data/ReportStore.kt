package com.calmted.biblebyheart.data

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import com.calmted.biblebyheart.feedback.Report

/**
 * Reports from the report button that the API has not taken yet, never synced. Disk work: run
 * it on the [TaskExecutor], through [Storage].
 */
class ReportStore internal constructor(private val db: SQLiteDatabase) {
    /** Keeps [report] until it is [remove]d. */
    fun keep(report: Report) {
        val values = ContentValues().apply {
            put("id", report.id)
            put("created_at", report.createdAt)
            put("text", report.text)
            put("screen", report.screen)
            put("app_version", report.appVersion)
            put("android_version", report.androidVersion)
            put("email", report.email)
        }
        db.insertOrThrow("reports", null, values)
    }

    /** The report written first of those waiting, or null when none waits. */
    fun oldest(): Report? =
        db.rawQuery("SELECT * FROM reports ORDER BY created_at, rowid LIMIT 1", null).use { cursor ->
            if (!cursor.moveToFirst()) return null
            Report(
                id = cursor.string("id"),
                createdAt = cursor.long("created_at"),
                text = cursor.string("text"),
                screen = cursor.string("screen"),
                appVersion = cursor.string("app_version"),
                androidVersion = cursor.string("android_version"),
                email = cursor.stringOrNull("email"),
            )
        }

    fun remove(id: String) {
        db.delete("reports", "id = ?", arrayOf(id))
    }
}
