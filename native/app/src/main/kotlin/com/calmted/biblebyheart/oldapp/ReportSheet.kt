package com.calmted.biblebyheart.oldapp

import android.content.Context
import android.content.Intent
import com.calmted.biblebyheart.feedback.AppVersion

/** The share sheet with a report about moving the old app's data, which the person reads before sending. */
object ReportSheet {
    /** Opens it with [subject], and a text of [intro], [reason] and the app and Android versions. */
    fun open(context: Context, subject: String, intro: String, reason: String) {
        val text = MoveReport.text(
            intro = intro,
            reason = reason,
            appVersion = AppVersion.build(context),
            androidVersion = AppVersion.android(),
        )
        val send = Intent(Intent.ACTION_SEND)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_EMAIL, arrayOf(MoveReport.ADDRESS))
            .putExtra(Intent.EXTRA_SUBJECT, subject)
            .putExtra(Intent.EXTRA_TEXT, text)
        context.startActivity(Intent.createChooser(send, null))
    }
}
