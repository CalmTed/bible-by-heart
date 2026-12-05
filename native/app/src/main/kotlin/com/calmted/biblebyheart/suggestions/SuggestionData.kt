package com.calmted.biblebyheart.suggestions

import android.content.res.AssetManager

/** The bundled suggestions with the text of each passage, as a picker of passages reads them. */
class SuggestionData(val suggestions: Suggestions, val texts: SuggestionTexts) {
    companion object {
        /** Both bundled files. It reads files: run it on the task executor. */
        fun load(assets: AssetManager): SuggestionData =
            SuggestionData(Suggestions.load(assets), SuggestionTexts.load(assets))
    }
}
