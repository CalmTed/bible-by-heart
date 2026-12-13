package com.calmted.biblebyheart.suggestions

import android.content.Context
import com.calmted.biblebyheart.R
import com.calmted.biblebyheart.data.BookNameLanguage
import com.calmted.biblebyheart.ui.AppLanguage

/**
 * The topic a suggested passage belongs to, so a picker can group passages and lean towards the
 * topics a person keeps choosing. Topics name a situation or a goal someone brings to scripture
 * (suffering, purity, who I am in Christ), never a bare subject. [code] is how the bundled
 * dataset names it; [title] is its name in the interface strings.
 */
enum class SuggestionTheme(val code: String, val title: Int) {
    SHARING("sharing", R.string.suggestion_theme_sharing),
    FORGIVENESS("forgiveness", R.string.suggestion_theme_forgiveness),
    IDENTITY("identity", R.string.suggestion_theme_identity),
    FEAR("fear", R.string.suggestion_theme_fear),
    SUFFERING("suffering", R.string.suggestion_theme_suffering),
    PURITY("purity", R.string.suggestion_theme_purity),
    DEVOTION("devotion", R.string.suggestion_theme_devotion),
    PRAYER("prayer", R.string.suggestion_theme_prayer),
    PRAISE("praise", R.string.suggestion_theme_praise),
    WORD("word", R.string.suggestion_theme_word),
    OTHERS("others", R.string.suggestion_theme_others),
    WISDOM("wisdom", R.string.suggestion_theme_wisdom),
    WORK("work", R.string.suggestion_theme_work),
    FEASTS("feasts", R.string.suggestion_theme_feasts),
    HEAVEN("heaven", R.string.suggestion_theme_heaven);

    /** This topic's name in [titleLanguage], the language a translation's books are named in. */
    fun titleIn(context: Context, titleLanguage: BookNameLanguage): String =
        AppLanguage.wrap(context, nameLanguage(titleLanguage)).getString(title)

    companion object {
        fun of(code: String): SuggestionTheme? = entries.firstOrNull { it.code == code }

        /**
         * The interface language topic names are written in for books named in [language]: English
         * for English books, otherwise Ukrainian, since there is no Russian interface.
         */
        fun nameLanguage(language: BookNameLanguage): AppLanguage =
            if (language == BookNameLanguage.ENGLISH) AppLanguage.ENGLISH else AppLanguage.UKRAINIAN
    }
}
