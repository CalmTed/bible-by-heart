package com.calmted.biblebyheart.stats

import com.calmted.biblebyheart.StringFiles
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** A milestone is named by its goal alone, never "Next: …"; in Ukrainian milestones are «віхи». */
class MilestoneWordingTest {
    private fun texts(folder: String) = StringFiles.texts(File("src/main/res/$folder/strings.xml").readText()).toMap()

    @Test
    fun theStatsHeadingSaysMilestonesInEachLanguage() {
        assertEquals("Milestones", texts("values")["stats_milestones"])
        assertEquals("Віхи", texts("values-uk")["stats_milestones"])
    }

    @Test
    fun noMilestoneTextStartsWithNext() {
        val prefixed = StringFiles.all().filter { (name, text) ->
            name.contains("milestone") && (text.startsWith("Next") || text.startsWith("Далі"))
        }
        assertEquals(emptyList<Pair<String, String>>(), prefixed)
        assertTrue("the milestone strings were not found", StringFiles.all().count { it.first.contains("milestone") } > 10)
    }
}
