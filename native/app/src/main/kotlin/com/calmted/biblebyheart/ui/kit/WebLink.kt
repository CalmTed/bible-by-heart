package com.calmted.biblebyheart.ui.kit

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import com.calmted.biblebyheart.R

/** Opens [url] in the person's browser; a phone with no browser says so in the log and nothing else. */
fun openWebLink(context: Context, url: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    } catch (e: ActivityNotFoundException) {
        Log.w(LOG_TAG, "No app opens $url", e)
    }
}

/** The pages of the app's privacy policy and terms of use, as the store and the settings link them. */
object LegalLinks {
    /** The privacy policy's page in the interface language. */
    fun privacy(context: Context): String = context.getString(R.string.settings_privacy_url)

    const val TERMS = "https://biblebyheart.app/static/bible-by-heart-terms-of-service.html"
}

private const val LOG_TAG = "BibleByHeart"
