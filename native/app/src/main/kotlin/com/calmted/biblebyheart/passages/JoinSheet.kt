package com.calmted.biblebyheart.passages

import android.content.Context
import android.widget.LinearLayout
import com.calmted.biblebyheart.R
import com.calmted.biblebyheart.ui.kit.Button
import com.calmted.biblebyheart.ui.kit.CappedScrollView
import com.calmted.biblebyheart.ui.kit.Label
import com.calmted.biblebyheart.ui.kit.ListRow
import com.calmted.biblebyheart.ui.kit.Sheet
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.TextStyle
import com.calmted.biblebyheart.ui.theme.Theme

/**
 * Joins another passage into the passage [firstTitle] names, as [PassageJoin] does: the [choices]
 * as rows, then, for the one picked, what stays and one question; Join closes the sheet and hands
 * its id to [onJoin]. Back from the question goes back to the rows.
 */
class JoinSheet(
    context: Context,
    private val theme: Theme,
    private val clock: FrameClock,
    private val firstTitle: String,
    private val choices: List<Choice>,
    private val onJoin: (otherId: String) -> Unit,
) : Sheet(context, theme, clock) {
    /** A passage to join with: its [title], the start of its text as [preview], and the [newTags] the first passage takes from it. */
    data class Choice(val id: String, val title: String, val preview: String, val newTags: List<String>)

    /** The choice asked about, null while the rows show. */
    var asked: Choice? = null
        private set

    init {
        showRows()
    }

    override fun stepBack() {
        if (asked != null) showRows() else close()
    }

    private fun below(gap: Int) = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT,
    ).apply { topMargin = theme.dp(gap) }

    private fun showRows() {
        asked = null
        card.removeAllViews()
        card.addView(Label(context, theme, TextStyle.HEADING).apply {
            text = context.getString(R.string.passage_join_title, firstTitle)
        })
        val rows = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        // The rows reach to the card's edges, as in a list, while the heading keeps the card's padding.
        val edge = theme.dp(Metrics.SCREEN_EDGE)
        for (choice in choices) {
            rows.addView(ListRow(context, theme).apply {
                title = choice.title
                subtitle = choice.preview.ifEmpty { null }
                setOnClickListener { ask(choice) }
            }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        }
        val scroll = CappedScrollView(context).apply { addView(rows) }
        card.addView(scroll, below(Metrics.SPACE_M).apply {
            marginStart = -edge
            marginEnd = -edge
        })
    }

    /** What stays when [choice] is joined in, and the question. */
    fun ask(choice: Choice) {
        if (isClosing) return
        asked = choice
        card.removeAllViews()
        card.addView(Label(context, theme, TextStyle.HEADING).apply {
            text = context.getString(R.string.passage_join_question, choice.title)
        })
        val lines = listOfNotNull(
            context.getString(R.string.passage_join_keeps, firstTitle),
            choice.newTags.takeIf { it.isNotEmpty() }?.let { context.getString(R.string.passage_join_tags, it.joinToString(", ")) },
            context.getString(R.string.passage_join_archived, choice.title),
        )
        for (line in lines) {
            card.addView(Label(context, theme, TextStyle.BODY, theme.palette.textSecond).apply { text = line }, below(Metrics.SPACE_S))
        }
        card.addView(Button(context, theme, clock).apply {
            setText(R.string.passage_join_confirm)
            setOnClickListener { join(choice) }
        }, below(Metrics.SPACE_XL))
        card.addView(Button(context, theme, clock, Button.Kind.SECONDARY).apply {
            setText(R.string.dialog_cancel)
            setOnClickListener { close() }
        }, below(Metrics.SPACE_S))
    }

    private fun join(choice: Choice) {
        if (isClosing) return
        close()
        onJoin(choice.id)
    }

    companion object {
        /** The longest start of a passage's text a row shows. */
        private const val PREVIEW = 60

        /** The start of [text] a row shows: whole words up to [PREVIEW] characters, then "…". */
        fun preview(text: String): String {
            val line = text.trim().replace(Regex("\\s+"), " ")
            if (line.length <= PREVIEW) return line
            val cut = line.lastIndexOf(' ', PREVIEW).takeIf { it > 0 } ?: PREVIEW
            return line.take(cut).trimEnd(',', ';', ':', '.', ' ') + "…"
        }
    }
}
