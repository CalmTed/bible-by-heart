package com.calmted.biblebyheart.settings

import android.content.Context
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import com.calmted.biblebyheart.R
import com.calmted.biblebyheart.data.BookNameLanguage
import com.calmted.biblebyheart.translations.TranslationNames
import com.calmted.biblebyheart.ui.art.MinusIcon
import com.calmted.biblebyheart.ui.art.PlusIcon
import com.calmted.biblebyheart.ui.kit.IconButton
import com.calmted.biblebyheart.ui.kit.Label
import com.calmted.biblebyheart.ui.kit.ListRow
import com.calmted.biblebyheart.ui.kit.RowGroup
import com.calmted.biblebyheart.ui.kit.ScrollPosition
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.nav.Screen
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.TextStyle
import com.calmted.biblebyheart.ui.theme.Theme

/**
 * One tag: its name, the train modes that include or leave it out (a tap opens that mode through
 * [openMode]), and its passages, each with a round + to put the tag on or − to take it off. Each
 * change is stored through [setTagged], then the screen is read again by [loadTag].
 */
class TagScreen(
    override val kind: String,
    private val theme: () -> Theme,
    private val clock: FrameClock,
    private val tagId: String,
    private val interfaceLanguage: BookNameLanguage,
    private val loadTag: (id: String, onLoaded: (Result<TagDetail?>) -> Unit) -> Unit,
    private val setTagged: (tagId: String, passageId: String, on: Boolean, onStored: () -> Unit) -> Unit,
    private val openMode: (id: String) -> Unit,
    restoredScrollY: Int = 0,
) : Screen() {
    private var parts: List<View> = emptyList()
    private val scrollPosition = ScrollPosition(restoredScrollY)

    /** Holds the sections; it is built again on each load. */
    private var body: LinearLayout? = null

    override fun save(out: Bundle) {
        out.putString(TAG_ID, tagId)
        scrollPosition.save(out)
    }

    override fun createView(context: Context): View {
        val theme = theme()
        val edge = theme.dp(Metrics.SCREEN_EDGE)
        val root = FrameLayout(context).apply { setBackgroundColor(theme.palette.background) }
        val scroll = ScrollView(context).apply {
            clipToPadding = false
            isVerticalScrollBarEnabled = false
        }
        val column = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(edge, theme.dp(TOP), edge, theme.dp(Metrics.SPACE_XXXL))
        }
        scrollPosition.attach(scroll)
        scroll.addView(column)
        root.addView(scroll, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        val group = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        column.addView(group)
        body = group
        parts = (0 until column.childCount).map(column::getChildAt)

        // The window reaches under the navigation bar from Android 15 on: the last rows scroll clear of it.
        scroll.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(view: View) = view.requestApplyInsets()
            override fun onViewDetachedFromWindow(view: View) {}
        })

        // Read each time the screen comes back into view, the first time too, so a train mode
        // changed in its editor shows whether it still uses the tag.
        root.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(view: View) = reload()
            override fun onViewDetachedFromWindow(view: View) {}
        })
        return root
    }

    override fun parts(): List<View> = parts

    /** Reads the tag and shows it; a tag that is gone or does not load keeps the rows it had. */
    fun reload() {
        loadTag(tagId) { loaded ->
            loaded.fold(
                onSuccess = { detail -> detail?.let(::render) },
                onFailure = { Log.e(LOG_TAG, "Tag not loaded", it) },
            )
        }
    }

    /** Builds the sections of [shown]: the train modes that use the tag, then the passages. */
    private fun render(shown: TagDetail) {
        val group = body ?: return
        val context = group.context
        val theme = theme()
        group.removeAllViews()
        group.addView(Label(context, theme, TextStyle.TITLE).apply { text = shown.tag.name })
        if (shown.modes.isNotEmpty()) {
            val rows = shown.modes.map { use ->
                ListRow(context, theme).apply {
                    title = use.name.ifEmpty { context.getString(R.string.settings_train_mode_unnamed) }
                    subtitle = context.getString(if (use.include) R.string.tag_mode_includes else R.string.tag_mode_leaves_out)
                    setOnClickListener { openMode(use.id) }
                }
            }
            RowGroup.addTo(group, theme, context.getString(R.string.tag_modes_heading), rows)
        }
        if (shown.passages.isEmpty()) {
            group.addView(Label(context, theme, TextStyle.CAPTION).apply { setText(R.string.tag_passages_empty) })
        } else {
            val rows = shown.passages.map { line -> passageRow(context, theme, line) }
            RowGroup.addTo(group, theme, context.getString(R.string.tag_passages_heading), rows)
        }
        scrollPosition.restoreAfterRows()
    }

    /** A passage's row: its address, and the round button that puts the tag on it or takes it off. */
    private fun passageRow(context: Context, theme: Theme, line: TagDetail.Line): ListRow = ListRow(context, theme).apply {
        title = TranslationNames.title(line.address, line.translationId, interfaceLanguage)
        val button = if (line.tagged) {
            IconButton(context, theme, clock, MinusIcon.of(theme.palette.accent), R.string.tag_passage_remove) { change(line) }
        } else {
            IconButton(context, theme, clock, PlusIcon.of(theme.palette.accent), R.string.tag_passage_add) { change(line) }
        }
        setTrailing(button)
    }

    /** Puts the tag on [line] or takes it off, then reads the screen again. */
    private fun change(line: TagDetail.Line) {
        setTagged(tagId, line.id, !line.tagged) { reload() }
    }

    companion object {
        /** Below the status bar, as on the other screens. */
        private const val TOP = 48
        private const val TAG_ID = "tagId"
        private const val LOG_TAG = "TagScreen"

        /** The id of the tag a saved screen was open on. */
        fun tagIdOf(state: Bundle): String? = state.getString(TAG_ID)
    }
}
