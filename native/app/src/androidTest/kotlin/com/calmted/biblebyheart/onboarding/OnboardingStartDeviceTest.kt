package com.calmted.biblebyheart.onboarding

import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.data.AppSchema
import com.calmted.biblebyheart.data.Database
import com.calmted.biblebyheart.data.MigrationHarness.newFile
import com.calmted.biblebyheart.data.Storage
import com.calmted.biblebyheart.passages.TagChoice
import com.calmted.biblebyheart.translations.OwnText
import com.calmted.biblebyheart.translations.PassageTextCache
import org.junit.Assert.assertEquals
import org.junit.Test

/** Passages chosen in onboarding, saved on the phone's own sqlite. */
class OnboardingStartDeviceTest {
    private val john316 = Address(42, 3, 16)
    private val romans828 = Address(44, 8, 28)

    @Test
    fun chosenPassagesAreSavedInOrderAndATapAgainAddsNothing() {
        Database.open(newFile("onboarding-start"), AppSchema.schema).use { db ->
            val parts = Storage.Parts(db) { 5L }
            val chosen = listOf(ChosenPassage(romans828, "And we know"), ChosenPassage(john316, "For God so loved"))

            val added = OnboardingStart.save(parts, "eng-kjv", chosen, now = 5L)
            val again = OnboardingStart.save(parts, "eng-kjv", chosen, now = 6L)

            assertEquals(added, parts.passages.all())
            assertEquals(listOf("And we know", "For God so loved"), parts.passages.all().map { it.text })
            assertEquals(emptyList<Any>(), again)
        }
    }

    @Test
    fun passagesAddedByHandAreSavedWithTheChosenOnesAndKeepTheirOwnTextAndTags() {
        Database.open(newFile("onboarding-start-added"), AppSchema.schema).use { db ->
            val parts = Storage.Parts(db) { 5L }
            val added = listOf(
                AddedPassage("eng-kjv", ChosenPassage(john316, "Changed by hand"), TagChoice(newNames = listOf("Family"))),
                AddedPassage(OwnText.ID, ChosenPassage(romans828, "My words"), TagChoice()),
                AddedPassage(OwnText.ID, ChosenPassage(romans828, "Let go"), TagChoice(), chosen = false),
            )
            val chosen = listOf(ChosenPassage(john316, "For God so loved"), ChosenPassage(romans828, "And we know"))

            OnboardingStart.saveAll(parts, "eng-kjv", chosen, added, now = 5L, selectedName = "Selected")

            val saved = parts.passages.all().map { Triple(it.translationId, it.address, it.text) }
            assertEquals(
                setOf(Triple("eng-kjv", john316, "Changed by hand"), Triple(null, romans828, "My words"), Triple("eng-kjv", romans828, "And we know")),
                saved.toSet(),
            )
            assertEquals(3, saved.size)
            val family = parts.tags.all().single { it.name == "Family" }
            assertEquals(listOf(family.id), parts.passages.all().single { it.text == "Changed by hand" }.tagIds)
        }
    }

    @Test
    fun esvTextThePickerFetchedIsKeptForTheSavedPassages() {
        Database.open(newFile("onboarding-start-esv"), AppSchema.schema).use { db ->
            val parts = Storage.Parts(db) { 5L }

            OnboardingStart.save(parts, "esv", listOf(ChosenPassage(john316, "For God so loved"), ChosenPassage(romans828, null)), now = 5L)

            assertEquals(listOf("", ""), parts.passages.all().map { it.text })
            assertEquals("For God so loved", PassageTextCache(parts).get("esv", john316))
            assertEquals(listOf(john316), parts.passageTexts.kept("esv"))
        }
    }
}
