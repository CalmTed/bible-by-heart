package com.calmted.biblebyheart.training

import com.calmted.biblebyheart.data.BookNameLanguage
import com.calmted.biblebyheart.data.MigrationHarness.newFile
import com.calmted.biblebyheart.data.Settings
import com.calmted.biblebyheart.data.Storage
import com.calmted.biblebyheart.data.TaskExecutor
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.concurrent.Executor

/** A planned session carries developer mode as the settings have it, whichever way it is planned. */
class TrainingPlanDeviceTest {
    private val inline = TaskExecutor(Executor { it.run() }) { it.run() }

    private fun planned(developerMode: Boolean, passageIds: List<String>): Boolean {
        val storage = Storage(newFile("plan-developer-$developerMode-${passageIds.size}"), inline) { 1L }
        var result: Result<Boolean>? = null
        storage.run({ parts ->
            parts.settings.save(Settings(developerMode = developerMode))
            TrainingPlan.load(parts, BookNameLanguage.ENGLISH, 1L, java.time.ZoneOffset.UTC, passageIds).developerMode
        }) { result = it }
        return result!!.getOrThrow()
    }

    @Test
    fun aSessionKnowsDeveloperModeFromTheSettings() {
        assertEquals(true, planned(developerMode = true, passageIds = emptyList()))
        assertEquals(true, planned(developerMode = true, passageIds = listOf("p")))
        assertEquals(false, planned(developerMode = false, passageIds = emptyList()))
    }
}
