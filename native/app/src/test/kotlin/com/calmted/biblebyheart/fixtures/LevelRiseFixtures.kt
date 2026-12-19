package com.calmted.biblebyheart.fixtures

import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.data.LevelTarget
import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.data.PassageLevel
import com.calmted.biblebyheart.data.Settings
import com.calmted.biblebyheart.data.TestLevel
import com.calmted.biblebyheart.json.JsonArray
import com.calmted.biblebyheart.json.JsonValue
import com.calmted.biblebyheart.training.GeneratorFixtures
import com.calmted.biblebyheart.training.LevelRise
import com.calmted.biblebyheart.training.SessionLevels
import com.calmted.biblebyheart.training.TestRules

/**
 * How far levels rise by themselves: for each setting and each place a passage can stand, where a
 * session that earns the next level leaves it, whether a level is offered on screen, and where a
 * change to that setting raises it. A passage is its level, its highest one, and whether the
 * highest one waits to be taken.
 */
internal object LevelRiseFixtures {
    fun cases(): List<JsonValue> = listOf(true, false).flatMap { automatic ->
        (listOf(null) + LevelTarget.entries).map { target ->
            val rise = LevelRise.of(Settings(autoLevelUp = automatic, levelTarget = target))
            obj(
                "automatic" to bool(automatic),
                "target" to str(target?.code),
                "passages" to JsonArray(passages().map { passage ->
                    obj(
                        "before" to standing(passage),
                        "afterPerfectRun" to standing(SessionLevels.afterSession(passage, run(passage), rise, now = 9L)),
                        "shown" to standing(rise.shown(passage)),
                        "raised" to standing(rise.raised(passage)),
                    )
                }),
            )
        }
    }

    private fun passages(): List<Passage> = PassageLevel.entries.flatMap { highest ->
        PassageLevel.entries.filter { it <= highest }.flatMap { level ->
            listOf(false, true).filter { waits -> !waits || level < highest }.map { waits ->
                GeneratorFixtures.passage("p", Address(42, 3, 16), maxLevel = highest).copy(level = level, levelUpAvailable = waits)
            }
        }
    }

    /** Enough perfect tests of [passage] at its highest level to earn the next. */
    private fun run(passage: Passage) = GeneratorFixtures.perfectRun(
        passage.id, TestRules.PERFECT_RUN_TO_LEVEL_UP, TestLevel.entries.first { it.passageLevel == passage.maxLevel },
    )

    private fun standing(passage: Passage) =
        JsonArray(listOf(int(passage.level.number), int(passage.maxLevel.number), bool(passage.levelUpAvailable)))
}
