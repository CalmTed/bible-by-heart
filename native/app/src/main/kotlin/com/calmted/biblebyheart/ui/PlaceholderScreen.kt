package com.calmted.biblebyheart.ui

import android.content.Context
import android.view.View
import com.calmted.biblebyheart.R
import com.calmted.biblebyheart.feedback.ReportButton
import com.calmted.biblebyheart.ui.kit.ActionColumn
import com.calmted.biblebyheart.ui.kit.Button
import com.calmted.biblebyheart.ui.kit.Label
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.nav.Screen
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.TextStyle
import com.calmted.biblebyheart.ui.theme.Theme

/**
 * A screen whose content is not built yet: its title, a line saying so, and a button for each
 * way on from it, so the flow between screens can be walked before the screens exist. The first
 * action is the likely next one and gets the filled button. With [report], the bug beside the
 * title opens the report form.
 */
class PlaceholderScreen(
    override val kind: String,
    val title: Int,
    val actions: List<Action>,
    private val theme: () -> Theme,
    private val clock: FrameClock,
    val report: (() -> Unit)? = null,
) : Screen() {

    /** A way on from the screen: the button's label and what it does. */
    class Action(val label: Int, val run: () -> Unit)

    private var parts: List<View> = emptyList()

    override fun createView(context: Context): View {
        val theme = theme()
        val column = ActionColumn(context, theme)
        val heading = Label(context, theme, TextStyle.TITLE).apply { setText(title) }
        column.addContent(report?.let { ReportButton.titleRow(context, theme, clock, heading, it) } ?: heading)
        column.addContent(
            Label(context, theme, TextStyle.BODY, theme.palette.textSecond).apply {
                setText(R.string.placeholder_being_built)
            },
            Metrics.SPACE_XS,
        )
        actions.forEachIndexed { i, action ->
            val kind = if (i == 0) Button.Kind.PRIMARY else Button.Kind.SECONDARY
            column.addAction(
                Button(context, theme, clock, kind).apply {
                    setText(action.label)
                    setOnClickListener { action.run() }
                },
                if (i == 0) ActionColumn.FIRST_ACTION_SPACE else Metrics.SPACE_M,
            )
        }
        parts = column.parts()
        return column
    }

    override fun parts(): List<View> = parts
}
