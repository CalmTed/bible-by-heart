package com.calmted.biblebyheart.ui

import android.content.Context
import android.content.res.Configuration
import java.util.Locale

/**
 * The two interface languages. Their strings live in `values` (English, also the fallback) and
 * `values-uk`. There is no Russian interface: a Russian phone is better served by Ukrainian than
 * by English, so it opens in Ukrainian. [code] is what is stored.
 */
enum class AppLanguage(val code: String) {
    ENGLISH("en"),
    UKRAINIAN("uk");

    companion object {
        fun of(code: String): AppLanguage? = entries.firstOrNull { it.code == code }

        /** The language for a phone whose first language is [languageCode]; null when it names none. */
        fun forPhone(languageCode: String?): AppLanguage = when (languageCode?.lowercase(Locale.ROOT)) {
            "uk", "ru" -> UKRAINIAN
            else -> ENGLISH
        }

        /**
         * [base] with its locale set to [chosen], or when null to the interface language of the
         * phone's first language, keeping the phone's region, so resources resolve to that
         * language's strings even where the phone's own language has none (Russian).
         */
        fun wrap(base: Context, chosen: AppLanguage? = null): Context {
            val config = Configuration(base.resources.configuration)
            val phone: Locale? = if (config.locales.isEmpty) null else config.locales[0]
            val language = chosen ?: forPhone(phone?.language)
            config.setLocale(
                Locale.Builder().setLanguage(language.code).setRegion(phone?.country.orEmpty()).build(),
            )
            return base.createConfigurationContext(config)
        }
    }
}
