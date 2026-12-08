package com.calmted.biblebyheart.share

import com.calmted.biblebyheart.translations.TranslationText

/**
 * The text a share puts into the passage editor as the person's own: the shared verse, unless the
 * translation is ESV, which keeps no text of its own (its text comes from the server), or the share
 * carried no verse.
 */
fun sharedOwnText(translationId: String, passageText: String): String? =
    passageText.takeIf { translationId != TranslationText.ESV && it.isNotBlank() }
