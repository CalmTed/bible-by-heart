package com.calmted.biblebyheart.sync

import android.content.Context
import android.view.View
import com.calmted.biblebyheart.R
import com.calmted.biblebyheart.ui.art.ArtworkView
import com.calmted.biblebyheart.ui.art.Sword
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
 * server can read it. [choose] hears "Keep them in my account" ([SyncChoice.ON]) or "Not now". With
 * another account in [asked], the phone holds another account's records, and it asks whose they are first: the same
 * person's join this account ([OtherRecords.ADD]), someone else's leave the phone ([OtherRecords.REMOVE]).
 * A history removed from this phone is said to come back.
 * The sword stands in the room above the words, as on the welcome.
 */
class SyncQuestionScreen(
    override val kind: String,
    private val theme: () -> Theme,
    private val clock: FrameClock,
    private val asked: SyncQuestion,
    private val choose: (SyncChoice, OtherRecords?) -> Unit,
) : Screen() {
    private val other = asked.other
    private var parts: List<View> = emptyList()

    override fun createView(context: Context): View {
        val theme = theme()
        val p = theme.palette
        val column = ActionColumn(context, theme)
        val pictureHeight = (context.resources.displayMetrics.heightPixels * PICTURE_SHARE).toInt()
        column.addContent(
            ArtworkView(context, Sword.of(true, p.accent), pictureHeight).apply { importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO },
        )
        val body = { text: CharSequence -> Label(context, theme, TextStyle.BODY, p.textSecond).apply { this.text = text } }
        if (other == null) {
            column.addContent(Label(context, theme, TextStyle.TITLE).apply { setText(R.string.sync_question_title) }, Metrics.SPACE_XXL)
            if (asked.historyReturns) {
                column.addContent(Label(context, theme, TextStyle.BODY, p.text).apply { setText(R.string.sync_question_history) }, Metrics.SPACE_M)
            }
            listOf(R.string.sync_question_what, R.string.sync_question_read, R.string.sync_question_delete).forEach { text ->
                column.addContent(body(context.getString(text)), Metrics.SPACE_M)
            }
        } else {
            column.addContent(Label(context, theme, TextStyle.TITLE).apply { setText(R.string.sync_question_other_title) }, Metrics.SPACE_XXL)
            val kept = context.getString(R.string.sync_question_other_kept)
            val unsynced = if (other.unsynced == 0) "" else " " + context.resources.getQuantityString(R.plurals.sync_question_other_unsynced, other.unsynced, other.unsynced)
            column.addContent(Label(context, theme, TextStyle.BODY, p.text).apply { text = kept + unsynced }, Metrics.SPACE_M)
            listOf(R.string.sync_question_other_someone, R.string.sync_question_what, R.string.sync_question_read).forEach { text ->
                column.addContent(body(context.getString(text)), Metrics.SPACE_M)
            }
        }
        answers().forEachIndexed { i, answer ->
            val kind = if (i == 0) Button.Kind.PRIMARY else Button.Kind.SECONDARY
            Button(context, theme, clock, kind).apply {
                setText(answer.label)
                setOnClickListener { choose(answer.choice, answer.records) }
            }.also { column.addAction(it, if (i == 0) ActionColumn.FIRST_ACTION_SPACE else Metrics.SPACE_M) }
        }
        parts = column.parts()
        return column
    }

    private class Answer(val label: Int, val choice: SyncChoice, val records: OtherRecords? = null)

    private fun answers(): List<Answer> = if (other == null) {
        listOf(Answer(R.string.sync_question_keep, SyncChoice.ON), Answer(R.string.sync_question_not_now, SyncChoice.NOT_NOW))
    } else {
        listOf(
            Answer(R.string.sync_question_other_mine, SyncChoice.ON, OtherRecords.ADD),
            Answer(R.string.sync_question_other_not_mine, SyncChoice.ON, OtherRecords.REMOVE),
            Answer(R.string.sync_question_not_now, SyncChoice.NOT_NOW),
        )
    }

    override fun parts(): List<View> = parts

    private companion object {
        /** The sword's share of the screen's height. */
        const val PICTURE_SHARE = 0.16f
    }
}
