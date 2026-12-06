package com.calmted.biblebyheart.training

import android.content.Context
import android.view.View
import android.widget.LinearLayout
import com.calmted.biblebyheart.R
import com.calmted.biblebyheart.data.PassageLevel
import com.calmted.biblebyheart.passages.LevelSteps
import com.calmted.biblebyheart.ui.kit.Label
import com.calmted.biblebyheart.ui.kit.Sheet
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.TextStyle
import com.calmted.biblebyheart.ui.theme.Theme

/**
 * The levels of the passage [test] asks, as five round steps: the test's own level filled, the one
 * ready to take ringed, the levels past [pickable] faded. Under them one plain sentence on what
 * opens the next level, and a note that another level changes the test. A pick closes the sheet
 * and runs [onPick] with the level, when it is not the test's own.
 */
class LevelSheet(
    context: Context,
    theme: Theme,
    clock: FrameClock,
    test: AskedTest,
    pickable: PassageLevel,
    onPick: (PassageLevel) -> Unit,
) : Sheet(context, theme, clock) {
    init {
        fun below(gap: Int, width: Int = LinearLayout.LayoutParams.MATCH_PARENT) = LinearLayout.LayoutParams(
            width, LinearLayout.LayoutParams.WRAP_CONTENT,
        ).apply { topMargin = theme.dp(gap) }
        card.addView(Label(context, theme, TextStyle.OVERLINE, theme.palette.accent).apply { setText(R.string.training_level_heading) })
        val steps = LevelSteps(context, theme, clock, plate = theme.palette.background) { level ->
            close()
            if (level != test.level) onPick(level)
        }
        steps.show(test.level, pickable, ready(test))
        card.addView(steps, below(Metrics.SPACE_M, LinearLayout.LayoutParams.WRAP_CONTENT))
        val sentence = sentence(context, test)
        card.addView(Label(context, theme, TextStyle.BODY, theme.palette.textSecond).apply {
            text = sentence
            visibility = if (sentence == null) View.GONE else View.VISIBLE
        }, below(Metrics.SPACE_L))
        card.addView(Label(context, theme, TextStyle.CAPTION, theme.palette.textSecond).apply {
            setText(R.string.training_level_note)
        }, below(Metrics.SPACE_S))
    }

    companion object {
        /**
         * The highest level the person can pick for [test]: the highest earned that a session can
         * ask at, or, in a build for debugging, every level a session can ask at.
         */
        fun pickable(test: AskedTest, debugging: Boolean): PassageLevel =
            if (debugging) TrainingPlan.HIGHEST_ASKED else minOf(test.standing.reached, TrainingPlan.HIGHEST_ASKED)

        /** The level ready to take for [test], offered only once the session can ask at it. */
        private fun ready(test: AskedTest): PassageLevel? = test.standing.ready(test.level)?.takeIf { it <= TrainingPlan.HIGHEST_ASKED }

        /** What opens the next level for [test], in plain words; null at the last level. */
        private fun sentence(context: Context, test: AskedTest): String? {
            val standing = test.standing
            ready(test)?.let { return context.getString(R.string.training_level_open, it.number) }
            val left = standing.runsLeft(test.level) ?: return null
            val next = test.level.number + 1
            return context.resources.getQuantityString(R.plurals.training_level_runs_left, left, left, next)
        }
    }
}
