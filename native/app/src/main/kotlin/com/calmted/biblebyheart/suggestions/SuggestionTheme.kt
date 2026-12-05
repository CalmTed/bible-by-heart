package com.calmted.biblebyheart.suggestions

import com.calmted.biblebyheart.R

/**
 * What a suggested passage speaks about, so a picker can group passages and lean towards the
 * themes a person keeps choosing. [code] is how the bundled dataset names it; [title] is its
 * name in the interface.
 */
enum class SuggestionTheme(val code: String, val title: Int) {
    GOSPEL("gospel", R.string.suggestion_theme_gospel),
    CHRIST("christ", R.string.suggestion_theme_christ),
    LOVE("love", R.string.suggestion_theme_love),
    TRUST("trust", R.string.suggestion_theme_trust),
    STRENGTH("strength", R.string.suggestion_theme_strength),
    PRAYER("prayer", R.string.suggestion_theme_prayer),
    WORD("word", R.string.suggestion_theme_word),
    WISDOM("wisdom", R.string.suggestion_theme_wisdom),
    LIFE("life", R.string.suggestion_theme_life),
    PRAISE("praise", R.string.suggestion_theme_praise),
    HOPE("hope", R.string.suggestion_theme_hope);

    companion object {
        fun of(code: String): SuggestionTheme? = entries.firstOrNull { it.code == code }
    }
}
