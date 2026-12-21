package com.calmted.biblebyheart.sync

import android.content.Context
import android.view.View
import com.calmted.biblebyheart.R
import com.calmted.biblebyheart.ui.kit.ActionColumn
import com.calmted.biblebyheart.ui.kit.Button
import com.calmted.biblebyheart.ui.kit.Label
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.nav.Screen
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.TextStyle
import com.calmted.biblebyheart.ui.theme.Theme

/**
 * Asked once before anything leaves the phone for the account: what is kept there, and that the
 * server can read it. [choose] hears "Keep them in my account" ([SyncChoice.ON]) or "Not now".
 */
class SyncQuestionScreen(
    override val kind: String,
    private val theme: () -> Theme,
    private val clock: FrameClock,
    private val choose: (SyncChoice) -> Unit,
) : Screen() {
    private var parts: List<View> = emptyList()

    override fun createView(context: Context): View {
        val theme = theme()
        val column = ActionColumn(context, theme)
        column.addContent(Label(context, theme, TextStyle.TITLE).apply { setText(R.string.sync_question_title) })
        listOf(R.string.sync_question_what, R.string.sync_question_read, R.string.sync_question_delete).forEach { text ->
            column.addContent(Label(context, theme, TextStyle.BODY, theme.palette.textSecond).apply { setText(text) }, Metrics.SPACE_M)
        }
        listOf(SyncChoice.ON to R.string.sync_question_keep, SyncChoice.NOT_NOW to R.string.sync_question_not_now).forEachIndexed { i, (choice, label) ->
            val kind = if (i == 0) Button.Kind.PRIMARY else Button.Kind.SECONDARY
            Button(context, theme, clock, kind).apply {
                setText(label)
                setOnClickListener { choose(choice) }
            }.also { column.addAction(it, if (i == 0) ActionColumn.FIRST_ACTION_SPACE else Metrics.SPACE_M) }
        }
        parts = column.parts()
        return column
    }

    override fun parts(): List<View> = parts
}
