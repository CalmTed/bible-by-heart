package com.calmted.biblebyheart.settings

import android.content.Context
import android.os.Bundle
import android.util.Log
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import com.calmted.biblebyheart.R
import com.calmted.biblebyheart.data.DataNews
import com.calmted.biblebyheart.ui.art.ArtworkView
import com.calmted.biblebyheart.ui.art.CheckIcon
import com.calmted.biblebyheart.ui.kit.BottomInset
import com.calmted.biblebyheart.ui.kit.FoldingRows
import com.calmted.biblebyheart.ui.kit.Label
import com.calmted.biblebyheart.ui.kit.ListRow
import com.calmted.biblebyheart.ui.kit.RowGroup
import com.calmted.biblebyheart.ui.kit.ScreenScroll
import com.calmted.biblebyheart.ui.kit.ScrollPosition
import com.calmted.biblebyheart.ui.kit.TextLink
import com.calmted.biblebyheart.ui.kit.TopInset
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.nav.Screen
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.TextStyle
import com.calmted.biblebyheart.ui.theme.Theme

/**
 * The train modes: one row per mode with how many passages a session of it takes, the one a
 * session starts with marked. A tap on a row makes it the one a session starts with, at once; a
 * disabled mode cannot be chosen. "Add a mode" adds one more while the page holds fewer than
 * [TrainModesPage.MAX_MODES].
 *
 * It shows what [loadPage] hands over, on the main thread, and calls [chooseActive] and [addMode]
 * for what the person chooses; each stores on a worker and calls back on the main thread.
 */
class TrainModesScreen(
    override val kind: String,
    private val theme: () -> Theme,
    private val clock: FrameClock,
    private val loadPage: (onLoaded: (Result<TrainModesPage>) -> Unit) -> Unit,
    private val chooseActive: (id: String, onStored: () -> Unit) -> Unit,
    private val addMode: (name: String, onStored: () -> Unit) -> Unit,
    private val openEditor: (id: String) -> Unit,
    restoredScrollY: Int = 0,
) : Screen() {
    private var parts: List<View> = emptyList()

    private val scrollPosition = ScrollPosition(restoredScrollY)

    /** Holds the group of modes. */
    private var body: LinearLayout? = null

    /** The card of modes; null until they are loaded. */
    private var card: FoldingRows? = null

    /** The page as last loaded; null until it is loaded. */
    private var page: TrainModesPage? = null

    /** The mode a session starts with as shown; a tap changes it before it is stored. */
    private var starting: String? = null

    override fun createView(context: Context): View {
        val theme = theme()
        val edge = theme.dp(Metrics.SCREEN_EDGE)
        val root = FrameLayout(context).apply { setBackgroundColor(theme.palette.background) }
        val scroll = ScreenScroll(context).apply {
            isVerticalScrollBarEnabled = false
        }
        val column = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(edge, theme.dp(TopInset.GAP), edge, theme.dp(BottomInset.GAP))
        }
        scrollPosition.attach(scroll)
        scroll.addView(column)
        root.addView(scroll, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        column.addView(Label(context, theme, TextStyle.TITLE).apply { setText(R.string.settings_train_modes) })
        val group = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        column.addView(group)
        body = group
        card = null
        parts = (0 until column.childCount).map(column::getChildAt)

        // The window reaches under the navigation bar from Android 15 on: the last rows scroll clear of it.
        BottomInset.scrollClear(scroll)

        DataNews.follow(root, ::reload)
        return root
    }

    override fun parts(): List<View> = parts

    /** Loads the page and shows it; a page that does not load keeps the rows it had. */
    fun reload() {
        loadPage { loaded ->
            loaded.fold(
                onSuccess = { page = it; starting = it.startingId; render(it) },
                onFailure = { Log.e(LOG_TAG, "Train modes not loaded", it) },
            )
        }
    }

    /** Shows [shown]: its modes, a deleted one folding out, then the add row while there is room for one. */
    private fun render(shown: TrainModesPage) {
        val group = body ?: return
        val context = group.context
        val theme = theme()
        val card = card ?: FoldingRows(context, theme, clock).also {
            RowGroup.addTo(group, theme, context.getString(R.string.settings_train_modes_heading), it)
            card = it
        }
        val rows = shown.modes.map { it.id to modeRow(context, theme, it) }.toMutableList()
        if (shown.canAdd) rows += ADD_ROW to addRow(context, theme)
        card.show(rows)
        scrollPosition.restoreAfterRows()
    }

    /** Keeps the scroll position for the screen built again, such as after a change of language or theme. */
    override fun save(out: Bundle) = scrollPosition.save(out)

    /** A row for [line]: its name or a placeholder, how many passages it takes, a check when a session starts with it, and Edit at the end. */
    private fun modeRow(context: Context, theme: Theme, line: TrainModesPage.Line): ListRow {
        val chosen = line.id == starting
        return ListRow(context, theme).apply {
            title = line.name.ifEmpty { context.getString(R.string.settings_train_mode_unnamed) }
            subtitle = if (line.enabled) {
                context.resources.getQuantityString(R.plurals.home_train_mode_passages, line.passages, line.passages)
            } else {
                context.getString(R.string.settings_train_mode_off)
            }
            isSelected = chosen
            setTrailing(endOf(context, theme, line.id, chosen))
            isEnabled = line.enabled
            setOnClickListener { choose(line.id) }
        }
    }

    /** The end of a mode's row: the check when it is the one a session starts with, then the Edit link, which opens the mode. */
    private fun endOf(context: Context, theme: Theme, id: String, chosen: Boolean): View = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        if (chosen) {
            addView(ArtworkView(context, CheckIcon.of(theme.palette.accent), theme.dp(CHECK)))
        }
        val edit = TextLink(context, theme, clock).apply {
            setText(R.string.settings_train_mode_edit_link)
            setOnClickListener { openEditor(id) }
        }
        addView(edit, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            marginStart = theme.dp(Metrics.SPACE_S)
        })
    }

    /** "Add a mode" at the foot of the group; a tap adds a mode named "New mode" and shows the page again. */
    private fun addRow(context: Context, theme: Theme): ListRow = ListRow(context, theme).apply {
        title = context.getString(R.string.settings_train_mode_add)
        setOnClickListener {
            // Disabled until the page is shown again, so a second tap cannot add a second mode.
            isEnabled = false
            addMode(context.getString(R.string.settings_train_mode_new)) { reload() }
        }
    }

    /** Makes [id] the mode a session starts with: the check moves at once and is stored. */
    private fun choose(id: String) {
        if (id == starting) return
        starting = id
        page?.let(::render)
        chooseActive(id) {}
    }

    private companion object {
        const val CHECK = 20

        /** The add row's id among the modes'. */
        const val ADD_ROW = "add"
        const val LOG_TAG = "TrainModesScreen"
    }
}
