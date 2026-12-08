package com.calmted.biblebyheart.share

/**
 * The text a share puts into the passage editor as the person's own: the shared verse, or null when
 * the share carried no verse. In ESV the verse is kept as the person's own text, flagged, within the
 * ESV limit (see [com.calmted.biblebyheart.translations.PassageTextCache.keepOwnText]).
 */
fun sharedOwnText(translationId: String, passageText: String): String? =
    passageText.takeIf { it.isNotBlank() }
