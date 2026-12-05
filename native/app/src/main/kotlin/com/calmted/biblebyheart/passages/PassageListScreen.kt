package com.calmted.biblebyheart.passages

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.text.Editable
import android.text.TextWatcher
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.widget.BaseAdapter
import android.widget.LinearLayout
import android.widget.ListView
import com.calmted.biblebyheart.R
import com.calmted.biblebyheart.feedback.ReportButton
import com.calmted.biblebyheart.ui.art.PlusIcon
import com.calmted.biblebyheart.ui.kit.IconButton
import com.calmted.biblebyheart.ui.kit.Input
import com.calmted.biblebyheart.ui.kit.Label
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.nav.Screen
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.TextStyle
import com.calmted.biblebyheart.ui.theme.Theme

/**
 * The person's saved passages, which [loadPassages] hands over, as cards (see [PassageList]),
 * with a search field above them. A tap on a card runs [open] with its passage's id; a long
 * press shows its whole text, or only its first line again, and [showWholeText] stores that and
 * calls back on the main thread once it is stored.
 * The plus beside the title runs [add], the bug runs [report].
 */
class PassageListScreen(
    override val kind: String,
    private val theme: () -> Theme,
    private val clock: FrameClock,
    private val loadPassages: (onLoaded: (Result<List<ListedPassage>>) -> Unit) -> Unit,
    private val showWholeText: (id: String, whole: Boolean, onStored: () -> Unit) -> Unit,
    val open: (id: String) -> Unit,
    val add: () -> Unit,
    val report: () -> Unit,
) : Screen() {
    private var parts: List<View> = emptyList()

    /** Every saved passage, in the list's order; null until they are loaded. */
    private var all: List<ListedPassage>? = null

    private var search: Input? = null
    private var empty: Label? = null
    private var adapter: CardAdapter? = null

    /** Passages whose whole-text choice is being stored; one write each at a time, so they land in order. */
    private val storing = mutableSetOf<String>()

    override fun createView(context: Context): View {
        val theme = theme()
        val p = theme.palette
        val edge = theme.dp(Metrics.SCREEN_EDGE)
        val column = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(p.background)
            setPadding(0, theme.dp(TOP), 0, 0)
        }
        val title = Label(context, theme, TextStyle.TITLE).apply { setText(R.string.passage_list_title) }
        val plus = IconButton(context, theme, clock, PlusIcon.of(p.text), R.string.passage_list_add, add)
        val titleRow = ReportButton.titleRow(context, theme, clock, title, report, listOf(plus))
        column.addView(titleRow, edged(edge, 0))

        val search = Input(context, theme).apply {
            // An id lets the platform keep the typed search when the screen is built again.
            id = SEARCH
            setHint(R.string.passage_list_search)
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
                override fun afterTextChanged(s: Editable?) = showFound()
            })
        }
        this.search = search
        column.addView(search, edged(edge, theme.dp(Metrics.SPACE_L)))

        val empty = Label(context, theme, TextStyle.BODY, p.textSecond).apply { visibility = View.GONE }
        this.empty = empty
        column.addView(empty, edged(edge, theme.dp(Metrics.SPACE_L)))

        val adapter = CardAdapter(theme)
        this.adapter = adapter
        val bottom = theme.dp(Metrics.SPACE_XXXL)
        val list = ListView(context).apply {
            id = LIST
            this.adapter = adapter
            divider = ColorDrawable(Color.TRANSPARENT)
            dividerHeight = theme.dp(Metrics.SPACE_M)
            selector = ColorDrawable(Color.TRANSPARENT)
            isVerticalScrollBarEnabled = false
            clipToPadding = false
            setPadding(edge, theme.dp(Metrics.SPACE_L), edge, bottom)
        }
        column.addView(list, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
        parts = listOf(titleRow, search, list)

        // The window reaches under the navigation bar from Android 15 on: the last card scrolls clear of it.
        column.setOnApplyWindowInsetsListener { _, insets ->
            val bar = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                insets.getInsets(WindowInsets.Type.navigationBars()).bottom
            } else {
                0
            }
            list.setPadding(edge, theme.dp(Metrics.SPACE_L), edge, bottom + bar)
            insets
        }
        // The navigator adds the screen after the window handed out its insets: ask for them again.
        column.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(view: View) = view.requestApplyInsets()
            override fun onViewDetachedFromWindow(view: View) {}
        })

        loadPassages { loaded ->
            loaded.fold(
                onSuccess = { all = it },
                onFailure = { error ->
                    Log.e(LOG_TAG, "Passages not loaded", error)
                    all = emptyList()
                },
            )
            showFound()
        }
        return column
    }

    /** Shows the passages the search finds, or a line saying why there is none. */
    private fun showFound() {
        val all = all ?: return
        val found = PassageList.search(all, search?.text?.toString().orEmpty())
        adapter?.show(found)
        empty?.apply {
            visibility = if (found.isEmpty()) View.VISIBLE else View.GONE
            setText(if (all.isEmpty()) R.string.passage_list_empty else R.string.passage_list_nothing_found)
        }
    }

    /** Shows the whole text of the passage [id], or only its first line again, and stores it. */
    private fun toggleWholeText(id: String) {
        val all = all ?: return
        val passage = all.firstOrNull { it.id == id } ?: return
        val whole = !passage.wholeText
        this.all = all.map { if (it.id == id) it.copy(wholeText = whole) else it }
        showFound()
        store(id)
    }

    /** Stores the shown whole-text choice of the passage [id], and again if it changed while being stored. */
    private fun store(id: String) {
        if (id in storing) return
        val whole = all?.firstOrNull { it.id == id }?.wholeText ?: return
        storing += id
        showWholeText(id, whole) {
            storing -= id
            val shown = all?.firstOrNull { it.id == id }?.wholeText
            if (shown != null && shown != whole) store(id)
        }
    }

    override fun parts(): List<View> = parts

    private fun edged(edge: Int, top: Int) = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT,
    ).apply { setMargins(edge, top, edge, 0) }

    /** The cards of the passages found, reusing the ones that scroll out of sight. */
    private inner class CardAdapter(private val theme: Theme) : BaseAdapter() {
        private var shown: List<ListedPassage> = emptyList()

        fun show(passages: List<ListedPassage>) {
            shown = passages
            notifyDataSetChanged()
        }

        override fun getCount(): Int = shown.size
        override fun getItem(position: Int): ListedPassage = shown[position]
        override fun getItemId(position: Int): Long = position.toLong()

        override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
            val card = convertView as? PassageCard ?: PassageCard(parent.context, theme, clock).apply {
                setOnClickListener { passage?.let { open(it.id) } }
                setOnLongClickListener {
                    passage?.let { toggleWholeText(it.id) }
                    true
                }
            }
            card.show(shown[position])
            return card
        }
    }

    private companion object {
        /** Below the status bar, as on the other screens. */
        const val TOP = 48
        const val SEARCH = 1
        const val LIST = 2
        const val LOG_TAG = "PassageList"
    }
}
