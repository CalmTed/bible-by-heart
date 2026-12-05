package com.calmted.biblebyheart.address

import com.calmted.biblebyheart.data.BookNameLanguage

/**
 * An address read out of text: the [address], the [language] its book was named in, and the
 * [reference] exactly as it stood in the text ("Jn. 3:16"), so it can be cut out of a shared verse.
 */
data class ParsedAddress(
    val address: Address,
    val language: BookNameLanguage,
    val reference: String,
)
