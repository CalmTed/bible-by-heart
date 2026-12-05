package com.calmted.biblebyheart.oldapp

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build

/** The share sheet with a report about moving the old app's data, which the person reads before sending. */
object ReportSheet {
    /** Opens it with [subject], and a text of [intro], [reason] and the app and Android versions. */
    fun open(context: Context, subject: String, intro: String, reason: String) {
        val text = MoveReport.text(
            intro = intro,
            reason = reason,
            appVersion = appVersion(context),
            androidVersion = "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
        )
        val send = Intent(Intent.ACTION_SEND)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_EMAIL, arrayOf(MoveReport.ADDRESS))
            .putExtra(Intent.EXTRA_SUBJECT, subject)
            .putExtra(Intent.EXTRA_TEXT, text)
        context.startActivity(Intent.createChooser(send, null))
    }

    private fun appVersion(context: Context): String = try {
        val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(context.packageName, 0)
        }
        info.versionName ?: "?"
    } catch (e: PackageManager.NameNotFoundException) {
        "?"
    }
}
