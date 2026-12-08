package com.calmted.biblebyheart.backup

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri

/** The share sheet with the backup file. */
object BackupShare {
    /**
     * The share intent for the backup at [uri]. The read grant travels with the intent and with
     * its chooser, so the app the person picks can read the file.
     */
    fun intent(uri: Uri): Intent {
        val send = Intent(Intent.ACTION_SEND)
            .setType(BackupFile.MIME_TYPE)
            .putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        send.clipData = ClipData.newRawUri("", uri)
        return send
    }

    /** Opens the share sheet with the backup at [uri]. */
    fun open(context: Context, uri: Uri) {
        val chooser = Intent.createChooser(intent(uri), null)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        context.startActivity(chooser)
    }
}
