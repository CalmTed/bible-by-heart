package com.calmted.biblebyheart.settings

import android.content.Context
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import com.calmted.biblebyheart.R
import com.calmted.biblebyheart.data.Settings
import com.calmted.biblebyheart.translations.ShippedTranslation
import com.calmted.biblebyheart.ui.art.ArtworkView
import com.calmted.biblebyheart.ui.art.CheckIcon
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
 * The translation new passages start in: "Automatic" (by the phone's language) first, then the
 * translations offered, the one chosen marked. A tap stores the choice at once and calls
 * [chosen] on the main thread once it is stored; the page stays open.
 *
 * It shows what [loadSettings] hands over, on the main thread, and stores through [changeSettings].
 */
class TranslationDefaultScreen(
    override val kind: String,
    private val theme: () -> Theme,
    private val clock: FrameClock,
    private val translations: List<ShippedTranslation>,
    private val loadSettings: (onLoaded: (Result<SettingsPage>) -> Unit) -> Unit,
    private val changeSettings: (change: (Settings) -> Settings, onStored: (Result<Settings>) -> Unit) -> Unit,
    private val chosen: (String?) -> Unit,
    restoredScrollY: Int = 0,
) : Screen() {
    private var parts: List<View> = emptyList()

    private val scrollPosition = ScrollPosition(restoredScrollY)

    /** The chosen translation's id; null for automatic. */
    private var current: String? = null

    /** Each choice with its row and check, to mark the chosen one. */
    private class Option(val id: String?, val row: ListRow, val check: View)

    private val options = mutableListOf<Option>()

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
        val title = Label(context, theme, TextStyle.TITLE).apply { setText(R.string.settings_translation_default) }
        column.addView(title)

        val rows = mutableListOf<View>()
        rows += option(context, null, context.getString(R.string.settings_translation_automatic), R.string.settings_translation_automatic_line)
        translations.forEach { rows += option(context, it.id, it.name, null) }
        RowGroup.addTo(column, theme, context.getString(R.string.settings_translation_heading), rows)
        parts = (0 until column.childCount).map(column::getChildAt)
        scrollPosition.restoreAfterRows()

        // The window reaches under the navigation bar from Android 15 on: the last rows scroll clear of it.
        scroll.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(view: View) = view.requestApplyInsets()
            override fun onViewDetachedFromWindow(view: View) {}
        })

        loadSettings { loaded ->
            loaded.fold(
                onSuccess = { current = it.settings.defaultTranslationId; mark() },
                onFailure = { Log.e(LOG_TAG, "Settings not loaded", it) },
            )
        }
        return root
    }

    override fun parts(): List<View> = parts

    /** Keeps the scroll position for the screen built again, such as after a change of language or theme. */
    override fun save(out: Bundle) = scrollPosition.save(out)

    /** A row for [id] (null for automatic), with a check at its end when it is the chosen one. */
    private fun option(context: Context, id: String?, name: String, line: Int?): ListRow {
        val theme = theme()
        val check = ArtworkView(context, CheckIcon.of(theme.palette.accent), theme.dp(CHECK))
        val row = ListRow(context, theme).apply {
            title = name
            line?.let { subtitle = context.getString(it) }
            setTrailing(check)
            setOnClickListener { choose(id) }
        }
        options += Option(id, row, check)
        return row
    }

    /** Stores [id] as the translation new passages start in; the check moves when it is stored. */
    private fun choose(id: String?) {
        if (id == current) return
        val previous = current
        current = id
        mark()
        changeSettings({ it.copy(defaultTranslationId = id) }) { stored ->
            stored.fold(
                onSuccess = { chosen(id) },
                onFailure = {
                    Log.w(LOG_TAG, "Translation not stored", it)
                    if (current == id) current = previous
                    mark()
                },
            )
        }
    }

    /** Marks the chosen row, for the eye and for a screen reader. */
    private fun mark() {
        options.forEach { option ->
            val chosen = option.id == current
            option.row.isSelected = chosen
            option.check.visibility = if (chosen) View.VISIBLE else View.INVISIBLE
        }
    }

    private companion object {
        /** Below the status bar, as on the other screens. */
        const val TOP = 48
        const val CHECK = 20
        const val LOG_TAG = "TranslationDefault"
    }
}
