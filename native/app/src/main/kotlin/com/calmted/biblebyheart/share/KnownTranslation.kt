package com.calmted.biblebyheart.share

import com.calmted.biblebyheart.data.BookNameLanguage

/**
 * A translation a share can be read against: its [id], the [name] it is known by and the
 * [language] its book names are in. Shipped translations and the ones the person named both
 * come in this shape.
 */
data class KnownTranslation(val id: String, val name: String, val language: BookNameLanguage)
