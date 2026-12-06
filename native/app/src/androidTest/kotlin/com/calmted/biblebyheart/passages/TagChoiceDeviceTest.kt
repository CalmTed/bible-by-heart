package com.calmted.biblebyheart.passages

import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.data.AppSchema
import com.calmted.biblebyheart.data.Database
import com.calmted.biblebyheart.data.MigrationHarness.newFile
import com.calmted.biblebyheart.data.Storage
import com.calmted.biblebyheart.data.Tag
import com.calmted.biblebyheart.onboarding.ChosenPassage
import com.calmted.biblebyheart.onboarding.OnboardingStart
import org.junit.Assert.assertEquals
import org.junit.Test

/** The passage editor's tags, saved with its passage on the phone's own sqlite. */
class TagChoiceDeviceTest {
    @Test
    fun aNewPassageCarriesItsChosenTagsAndItsNewTagsAreMadeWithIt() {
        Database.open(newFile("tag-choice"), AppSchema.schema).use { db ->
            val parts = Storage.Parts(db) { 5L }
            val love = parts.tags.save(Tag("l", 0, name = "Love"))
            parts.tags.save(Tag("h", 0, name = "Hope"))
            val choice = TagChoice(chosenIds = listOf("l", "missing"), newNames = listOf("hope", "Prayer"))

            val added = parts.inTransaction {
                OnboardingStart.save(parts, "eng-kjv", listOf(ChosenPassage(Address(42, 3, 16), "For God so loved")), 5L, choice.save(parts))
            }

            val prayer = parts.tags.all().single { it.name == "Prayer" }
            assertEquals(listOf(love.id, "h", prayer.id), added.single().tagIds)
            assertEquals(listOf("Love", "Hope", "Prayer"), parts.tags.all().map { it.name })
        }
    }
}
