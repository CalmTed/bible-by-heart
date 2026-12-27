package com.calmted.biblebyheart.fixtures

import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.data.BookNameLanguage
import com.calmted.biblebyheart.json.JsonArray
import com.calmted.biblebyheart.json.JsonValue
import com.calmted.biblebyheart.translations.EsvAllowance
import com.calmted.biblebyheart.translations.OwnText
import com.calmted.biblebyheart.translations.ShippedTranslations
import com.calmted.biblebyheart.translations.TranslationText
import com.calmted.biblebyheart.ui.AppLanguage

/** The shipped translations, which one a person starts with, their order, and the ESV limit. */
internal object TranslationFixtures {
    private val phoneLanguages = listOf(null, "uk", "UK", "ru", "en", "de", "pl")
    private val stored = listOf(null, ShippedTranslations.KJV, ShippedTranslations.SYNODAL, TranslationText.ESV, OwnText.ID, "gone")

    fun cases(): List<JsonValue> {
        val shipped = ShippedTranslations.ALL.map {
            obj("kind" to str("shipped"), "id" to str(it.id), "name" to str(it.name), "language" to str(it.language.code))
        }
        val defaults = phoneLanguages.map {
            obj("kind" to str("default"), "phone" to str(it), "translation" to str(ShippedTranslations.defaultFor(it)))
        }
        val chosen = stored.flatMap { storedId ->
            (listOf<AppLanguage?>(null) + AppLanguage.entries).flatMap { chosenLanguage ->
                phoneLanguages.map { phone ->
                    obj(
                        "kind" to str("chosen"),
                        "stored" to str(storedId),
                        "interface" to str(chosenLanguage?.code),
                        "phone" to str(phone),
                        "translation" to str(ShippedTranslations.chosen(storedId, chosenLanguage, phone)),
                    )
                }
            }
        }
        val orders = BookNameLanguage.entries.map { language ->
            obj("kind" to str("order"), "language" to str(language.code), "ids" to strings(ShippedTranslations.inOrder(language).map { it.id }))
        }
        return shipped + defaults + chosen + orders
    }

    private val matthew1to13 = Address(39, 1, 1, 13, 58)
    private val john3 = Address(42, 3, 1, 3, 36)
    private val luke2to11 = Address(41, 2, 1, 2, 11)
    private val jude1to12 = Address(64, 1, 1, 1, 12)
    private val full = listOf(matthew1to13, john3, luke2to11)

    /** Kept addresses, droppable ones and the address asked for: kept with what is dropped, or skipped. */
    private val esvAsks: List<Triple<List<Address>, List<Address>, Address>> = listOf(
        Triple(emptyList(), emptyList(), Address(42, 3, 16)),
        Triple(listOf(matthew1to13, john3), emptyList(), luke2to11),
        Triple(listOf(matthew1to13, john3), emptyList(), Address(41, 2, 1, 2, 12)),
        Triple(full, emptyList(), Address(44, 8, 28)),
        Triple(full, emptyList(), Address(42, 3, 16, 3, 17)),
        Triple(full, emptyList(), luke2to11),
        Triple(emptyList(), emptyList(), jude1to12),
        Triple(emptyList(), emptyList(), Address(64, 1, 1, 1, 13)),
        Triple(listOf(Address(64, 1, 1, 1, 6)), emptyList(), Address(64, 1, 7, 1, 13)),
        Triple(emptyList(), emptyList(), Address(39, 1, 1, 28, 20)),
        Triple(full, listOf(luke2to11, john3), Address(44, 8, 28)),
        Triple(full, listOf(luke2to11, john3), Address(44, 8, 1, 8, 30)),
        Triple(listOf(john3, jude1to12), listOf(john3, jude1to12), Address(64, 1, 13)),
        Triple(full, listOf(luke2to11), Address(44, 8, 1, 8, 39)),
        Triple(full, listOf(Address(44, 8, 28)), Address(44, 8, 29)),
    )

    fun esvCases(): List<JsonValue> = esvAsks.map { (kept, droppable, address) ->
        val plan = EsvAllowance.plan(kept, droppable, address)
        obj(
            "kept" to addresses(kept),
            "droppable" to addresses(droppable),
            "address" to ints(address.numbers().toList()),
            "keep" to bool(plan is EsvAllowance.Plan.Keep),
            "drop" to addresses((plan as? EsvAllowance.Plan.Keep)?.drop.orEmpty()),
        )
    }

    private fun addresses(list: List<Address>) = JsonArray(list.map { ints(it.numbers().toList()) })
}
