package com.calmted.biblebyheart.settings

import android.content.Context
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import com.calmted.biblebyheart.R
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
 * The tags, one row each with how many passages carry it. A tap on a row opens that tag's screen
 * through [openTag]. The page is read by [loadPage], on the main thread.
 */
class TagsScreen(
    override val kind: String,
    private val theme: () -> Theme,
    private val clock: FrameClock,
    private val loadPage: (onLoaded: (Result<TagsPage>) -> Unit) -> Unit,
    private val openTag: (id: String) -> Unit,
    restoredScrollY: Int = 0,
) : Screen() {
    private var parts: List<View> = emptyList()
    private val scrollPosition = ScrollPosition(restoredScrollY)

    /** Holds the group of tags; it is built again on each load. */
    private var body: LinearLayout? = null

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
        column.addView(Label(context, theme, TextStyle.TITLE).apply { setText(R.string.settings_tags) })
        val group = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        column.addView(group)
        body = group
        parts = (0 until column.childCount).map(column::getChildAt)

        // The window reaches under the navigation bar from Android 15 on: the last rows scroll clear of it.
        scroll.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(view: View) = view.requestApplyInsets()
            override fun onViewDetachedFromWindow(view: View) {}
        })

        // Read each time the page comes back into view, the first time too, so a tag changed on
        // its own screen shows its new count, or is gone once no passage carries it.
        root.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(view: View) = reload()
            override fun onViewDetachedFromWindow(view: View) {}
        })
        return root
    }

    override fun parts(): List<View> = parts

    /** Loads the tags and shows them; a page that does not load keeps the rows it had. */
    fun reload() {
        loadPage { loaded ->
            loaded.fold(
                onSuccess = ::render,
                onFailure = { Log.e(LOG_TAG, "Tags not loaded", it) },
            )
        }
    }

    /** Builds the group of [shown]: one row a tag, or a line saying there are none yet. */
    private fun render(shown: TagsPage) {
        val group = body ?: return
        val context = group.context
        val theme = theme()
        group.removeAllViews()
        if (shown.tags.isEmpty()) {
            group.addView(Label(context, theme, TextStyle.CAPTION).apply { setText(R.string.settings_tags_empty) })
        } else {
            val rows = shown.tags.map { line ->
                ListRow(context, theme).apply {
                    title = line.name
                    subtitle = context.resources.getQuantityString(R.plurals.tag_passages_count, line.passages, line.passages)
                    setOnClickListener { openTag(line.id) }
                }
            }
            RowGroup.addTo(group, theme, context.getString(R.string.settings_tags_heading), rows)
        }
        scrollPosition.restoreAfterRows()
    }

    /** Keeps the scroll position for the screen built again, such as after a change of language or theme. */
    override fun save(out: Bundle) = scrollPosition.save(out)

    private companion object {
        /** Below the status bar, as on the other screens. */
        const val TOP = 48
        const val LOG_TAG = "TagsScreen"
    }
}
