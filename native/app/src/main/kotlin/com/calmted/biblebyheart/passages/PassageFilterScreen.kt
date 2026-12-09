package com.calmted.biblebyheart.passages

import android.content.Context
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.View
import android.view.WindowInsets
import android.widget.LinearLayout
import android.widget.ScrollView
import com.calmted.biblebyheart.R
import com.calmted.biblebyheart.data.LevelRange
import com.calmted.biblebyheart.data.PassageFilter
import com.calmted.biblebyheart.data.PassageLevel
import com.calmted.biblebyheart.feedback.ReportButton
import com.calmted.biblebyheart.ui.kit.Chip
import com.calmted.biblebyheart.ui.kit.ChipFlow
import com.calmted.biblebyheart.ui.kit.Label
import com.calmted.biblebyheart.ui.kit.ListRow
import com.calmted.biblebyheart.ui.kit.RowGroup
import com.calmted.biblebyheart.ui.kit.Toggle
import com.calmted.biblebyheart.ui.kit.RangeSwitch
import com.calmted.biblebyheart.ui.kit.ScrollPosition
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.nav.Screen
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.TextStyle
import com.calmted.biblebyheart.ui.theme.Theme

/**
 * What the passage list hides: the run of levels it shows, and a chip for each tag and
 * translation the saved passages, which [loadPassages] hands over with the stored filter, have. A
 * filled chip is shown, a plain one hidden; a tap switches it. Each change goes to [changed] at
 * once and to [chooseFilter], which stores it and calls back on the main thread once it is stored. The
 * screen starts from the filter [shown] gives, when it gives one, rather than the stored one,
 * which may still be on its way to the store.
 * The bug runs [report].
 */
class PassageFilterScreen(
    override val kind: String,
    private val theme: () -> Theme,
    private val clock: FrameClock,
    private val loadPassages: (onLoaded: (Result<SavedPassages>) -> Unit) -> Unit,
    private val chooseFilter: (filter: PassageFilter, onStored: () -> Unit) -> Unit,
    val changed: (filter: PassageFilter) -> Unit,
    private val shown: () -> PassageFilter?,
    val report: () -> Unit,
    restoredScrollY: Int = 0,
) : Screen() {
    private val scrollPosition = ScrollPosition(restoredScrollY)

    private var parts: List<View> = emptyList()

    /** The shown filter; null until it is loaded. */
    var filter: PassageFilter? = null
        private set

    /** The filter being stored, while a write is under way; one write at a time, so they land in order. */
    private var storing: PassageFilter? = null

    /** Each chip with whether [filter] shows what it stands for, to paint it again after a change. */
    private val chips = mutableListOf<Pair<Chip, (PassageFilter) -> Boolean>>()
    private val toggles = mutableListOf<Pair<Toggle, (PassageFilter) -> Boolean>>()

    /** The run of levels [filter] shows; null until the filter is loaded. */
    private var levels: RangeSwitch? = null

    override fun createView(context: Context): View {
        val theme = theme()
        val edge = theme.dp(Metrics.SCREEN_EDGE)
        val scroll = ScrollView(context).apply {
            id = SCROLL
            setBackgroundColor(theme.palette.background)
            clipToPadding = false
        }
        val column = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(edge, theme.dp(TOP), edge, theme.dp(Metrics.SPACE_XXXL))
        }
        scrollPosition.attach(scroll)
        scroll.addView(column)
        val title = Label(context, theme, TextStyle.TITLE).apply { setText(R.string.passage_filters_title) }
        column.addView(ReportButton.titleRow(context, theme, clock, title, report, emptyList()))
        column.addView(
            Label(context, theme, TextStyle.BODY, theme.palette.textSecond).apply { setText(R.string.passage_filters_intro) },
            spaced(theme, Metrics.SPACE_S),
        )
        parts = listOf(column.getChildAt(0), column.getChildAt(1))

        // The window reaches under the navigation bar from Android 15 on: the last chips scroll clear of it.
        scroll.setOnApplyWindowInsetsListener { view, insets ->
            val bar = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                insets.getInsets(WindowInsets.Type.navigationBars()).bottom
            } else {
                0
            }
            view.setPadding(0, 0, 0, bar)
            insets
        }
        // The navigator adds the screen after the window handed out its insets: ask for them again.
        scroll.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(view: View) = view.requestApplyInsets()
            override fun onViewDetachedFromWindow(view: View) {}
        })

        loadPassages { loaded ->
            loaded.fold(
                onSuccess = { saved ->
                    filter = shown() ?: saved.filter
                    showChoices(column, saved.choices)
                    scrollPosition.restoreAfterRows()
                },
                onFailure = { error ->
                    Log.e(LOG_TAG, "Filter not loaded", error)
                    column.addView(
                        Label(context, theme, TextStyle.BODY, theme.palette.attention).apply {
                            setText(R.string.passage_filters_not_loaded)
                        },
                        spaced(theme, Metrics.SPACE_XL),
                    )
                },
            )
        }
        return scroll
    }

    /** Keeps the scroll position for the screen built again, such as after a change of language or theme. */
    override fun save(out: Bundle) = scrollPosition.save(out)

    /**
     * Adds the sections of the filter: the level run, the tags as chips, the archive and the passages
     * without a tag as rows of their own, then the translations.
     */
    private fun showChoices(column: LinearLayout, choices: FilterChoices) {
        levelSection(column)
        val context = column.context
        val tags = choices.tags.map { tag ->
            Option(tag.name, { tag.id !in it.hiddenTagIds }) { it.copy(hiddenTagIds = it.hiddenTagIds.switched(tag.id)) }
        }
        val other = buildList {
            if (choices.archived) {
                add(Option(context.getString(R.string.passage_filters_archived), { !it.hideArchived }) {
                    it.copy(hideArchived = !it.hideArchived)
                })
            }
            if (choices.untagged) {
                add(Option(context.getString(R.string.passage_filters_untagged), { !it.hideUntagged }) {
                    it.copy(hideUntagged = !it.hideUntagged)
                })
            }
        }
        if (tags.isEmpty()) {
            val theme = theme()
            column.addView(Label(context, theme, TextStyle.OVERLINE, theme.palette.textSecond).apply {
                setText(R.string.passage_filters_tags)
            }, spaced(theme, Metrics.SPACE_XXL))
            column.addView(Label(context, theme, TextStyle.BODY, theme.palette.textSecond).apply {
                setText(R.string.passage_filters_no_tags)
            }, spaced(theme, Metrics.SPACE_S))
        } else {
            section(column, R.string.passage_filters_tags, tags)
        }
        if (other.isNotEmpty()) rowSection(column, R.string.passage_filters_other, other)
        if (choices.translations.size > 1 || choices.translations.any { it.id in filter?.hiddenTranslationIds.orEmpty() }) {
            section(column, R.string.passage_filters_translations, choices.translations.map { translation ->
                Option(translation.name, { translation.id !in it.hiddenTranslationIds }) {
                    it.copy(hiddenTranslationIds = it.hiddenTranslationIds.switched(translation.id))
                }
            })
        }
        parts = (0 until column.childCount).map(column::getChildAt)
    }

    /** A chip's [name], whether a filter [shows] what it stands for, and the filter a tap makes of one. */
    private class Option(val name: String, val shows: (PassageFilter) -> Boolean, val switch: (PassageFilter) -> PassageFilter)

    /** A section of rows, each with a switch that shows or hides its kind of passage. */
    private fun rowSection(column: LinearLayout, heading: Int, options: List<Option>) {
        val context = column.context
        val theme = theme()
        val rows = options.map { option ->
            val toggle = Toggle(context, theme, clock, filter?.let(option.shows) ?: true)
            toggles += toggle to option.shows
            ListRow(context, theme).apply {
                title = option.name
                setTrailing(toggle)
                setOnClickListener { change(option.switch) }
            }
        }
        RowGroup.addTo(column, theme, context.getString(heading), rows)
    }

    private fun section(column: LinearLayout, heading: Int, options: List<Option>) {
        val context = column.context
        val theme = theme()
        column.addView(
            Label(context, theme, TextStyle.OVERLINE, theme.palette.textSecond).apply { setText(heading) },
            spaced(theme, Metrics.SPACE_XXL),
        )
        val flow = ChipFlow(context, theme.dp(Metrics.SPACE_S))
        options.forEach { option ->
            val chip = Chip(context, theme, clock).apply {
                text = option.name
                isSelected = filter?.let(option.shows) ?: true
                setOnClickListener { change(option.switch) }
            }
            chips += chip to option.shows
            flow.addView(chip)
        }
        column.addView(flow, spaced(theme, Metrics.SPACE_M))
    }

    /** A section with a switch over the five levels showing the filter's run, which a tap or a drag changes. */
    private fun levelSection(column: LinearLayout) {
        val context = column.context
        val theme = theme()
        column.addView(
            Label(context, theme, TextStyle.OVERLINE, theme.palette.textSecond).apply { setText(R.string.passage_list_sort_level) },
            spaced(theme, Metrics.SPACE_XXL),
        )
        val all = PassageLevel.entries
        val switch = RangeSwitch(
            context, theme, clock, all.map { it.number.toString() },
            onTap = { i -> change { it.copy(levels = it.levels.tapped(all[i])) } },
            onDrag = { from, to -> change { it.copy(levels = LevelRange(all[from], all[to])) } },
        )
        filter?.levels?.let { switch.show(it.from.ordinal, it.to.ordinal) }
        levels = switch
        column.addView(switch, spaced(theme, Metrics.SPACE_M))
    }

    /** Shows the filter [switch] makes of the shown one, hands it on and stores it. */
    private fun change(switch: (PassageFilter) -> PassageFilter) {
        val current = filter ?: return
        val next = switch(current)
        if (next == current) return
        filter = next
        chips.forEach { (chip, shows) -> chip.isSelected = shows(next) }
        toggles.forEach { (toggle, shows) -> toggle.isOn = shows(next) }
        levels?.show(next.levels.from.ordinal, next.levels.to.ordinal)
        changed(next)
        store()
    }

    /** Stores the shown filter, and again if it changed while being stored. */
    private fun store() {
        if (storing != null) return
        val current = filter ?: return
        storing = current
        chooseFilter(current) {
            storing = null
            if (filter != current) store()
        }
    }

    override fun parts(): List<View> = parts

    private fun spaced(theme: Theme, topDp: Int) = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT,
    ).apply { topMargin = theme.dp(topDp) }

    private companion object {
        /** Below the status bar, as on the other screens. */
        const val TOP = 48
        const val SCROLL = 1
        const val LOG_TAG = "PassageFilter"

        fun <T> Set<T>.switched(item: T): Set<T> = if (item in this) this - item else this + item
    }
}
