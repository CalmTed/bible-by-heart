package com.calmted.biblebyheart.passages

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.text.Editable
import android.text.TextWatcher
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.widget.BaseAdapter
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ListView
import com.calmted.biblebyheart.R
import com.calmted.biblebyheart.data.PassageFilter
import com.calmted.biblebyheart.data.PassageOrder
import com.calmted.biblebyheart.feedback.ReportButton
import com.calmted.biblebyheart.ui.art.FilterIcon
import com.calmted.biblebyheart.ui.art.PlusIcon
import com.calmted.biblebyheart.ui.art.SortIcon
import com.calmted.biblebyheart.ui.kit.ChoiceDialog
import com.calmted.biblebyheart.ui.kit.IconButton
import com.calmted.biblebyheart.ui.kit.Input
import com.calmted.biblebyheart.ui.kit.Label
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.nav.Screen
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.TextStyle
import com.calmted.biblebyheart.ui.theme.Theme

/**
 * The person's saved passages, which [loadPassages] hands over with the chosen order, as cards
 * (see [PassageList]), with a search field above them and a button beside it that opens the
 * choice of order; [chooseOrder] stores a new order and calls back on the main thread once it is
 * stored. A tap on a card runs [open] with its passage's id; a long
 * press shows its whole text, or only its first line again, and [showWholeText] stores that and
 * calls back on the main thread once it is stored.
 * The funnel beside the search runs [filters]; the passages the stored filter hides, or the one
 * [filterBy] hands over, are left out, and a line under the cards says how many and why.
 * The plus beside the title runs [add], the bug runs [report].
 */
class PassageListScreen(
    override val kind: String,
    private val theme: () -> Theme,
    private val clock: FrameClock,
    private val loadPassages: (onLoaded: (Result<SavedPassages>) -> Unit) -> Unit,
    private val chooseOrder: (order: PassageOrder, onStored: () -> Unit) -> Unit,
    private val showWholeText: (id: String, whole: Boolean, onStored: () -> Unit) -> Unit,
    val open: (id: String) -> Unit,
    val filters: () -> Unit,
    val add: () -> Unit,
    val report: () -> Unit,
) : Screen() {
    private var parts: List<View> = emptyList()

    /** Every saved passage, in [order]; null until they are loaded. */
    private var all: List<ListedPassage>? = null
    private var order = PassageOrder.ADDRESS
    /** What the list hides. */
    var filter = PassageFilter()
        private set

    /** The filter the list shows, once it is known: loaded from the store or handed over; null before. */
    val knownFilter: PassageFilter?
        get() = if (all != null || filterHandedOver) filter else null

    /** The filter was handed over by [filterBy], so the stored one, still loading, does not replace it. */
    private var filterHandedOver = false

    /** The order being stored, while a write is under way; one write at a time, so they land in order. */
    private var storingOrder: PassageOrder? = null

    /** The choice of order while it is open. */
    private var sortDialog: ChoiceDialog? = null

    private var search: Input? = null
    private var empty: Label? = null
    private var hidden: Label? = null
    private var adapter: CardAdapter? = null

    /** Passages whose whole-text choice is being stored; one write each at a time, so they land in order. */
    private val storing = mutableSetOf<String>()

    override fun createView(context: Context): View {
        val theme = theme()
        val p = theme.palette
        val edge = theme.dp(Metrics.SCREEN_EDGE)
        val root = FrameLayout(context).apply { setBackgroundColor(p.background) }
        val column = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, theme.dp(TOP), 0, 0)
        }
        root.addView(column, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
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
        val sort = IconButton(context, theme, clock, SortIcon.of(p.text), R.string.passage_list_sort) { openSort(root) }
        val searchRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(search, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            val side = theme.dp(IconButton.SIZE)
            addView(sort, LinearLayout.LayoutParams(side, side).apply { marginStart = theme.dp(Metrics.SPACE_S) })
            val funnel = IconButton(context, theme, clock, FilterIcon.of(p.text), R.string.passage_filters_title, filters)
            addView(funnel, LinearLayout.LayoutParams(side, side))
        }
        column.addView(searchRow, edged(edge, theme.dp(Metrics.SPACE_L)))

        val empty = Label(context, theme, TextStyle.BODY, p.textSecond).apply { visibility = View.GONE }
        this.empty = empty
        column.addView(empty, edged(edge, theme.dp(Metrics.SPACE_L)))

        val adapter = CardAdapter(theme)
        this.adapter = adapter
        val bottom = theme.dp(Metrics.SPACE_XXXL)
        val hidden = Label(context, theme, TextStyle.CAPTION, p.textSecond).apply {
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(0, theme.dp(Metrics.SPACE_S), 0, 0)
            visibility = View.GONE
        }
        this.hidden = hidden
        val list = ListView(context).apply {
            id = LIST
            // A plain view in a frame, so hiding the line leaves no room behind.
            addFooterView(FrameLayout(context).apply { addView(hidden, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT)) }, null, false)
            this.adapter = adapter
            divider = ColorDrawable(Color.TRANSPARENT)
            dividerHeight = theme.dp(Metrics.SPACE_M)
            selector = ColorDrawable(Color.TRANSPARENT)
            isVerticalScrollBarEnabled = false
            clipToPadding = false
            setPadding(edge, theme.dp(Metrics.SPACE_L), edge, bottom)
        }
        column.addView(list, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
        parts = listOf(titleRow, searchRow, list)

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
                onSuccess = {
                    order = it.order
                    if (!filterHandedOver) filter = it.filter
                    all = PassageList.sorted(it.passages, order)
                },
                onFailure = { error ->
                    Log.e(LOG_TAG, "Passages not loaded", error)
                    all = emptyList()
                },
            )
            showFound()
        }
        return root
    }

    /**
     * Opens the choice of order over the screen, once the passages and their stored order are
     * loaded, so the loaded order never replaces a choice; one at a time.
     */
    private fun openSort(root: FrameLayout) {
        if (all == null || sortDialog?.isAttachedToWindow == true) return
        val options = ORDERS.map { root.context.getString(it.second) }
        val chosen = ORDERS.indexOfFirst { it.first == order }
        sortDialog = ChoiceDialog(root.context, theme(), clock, R.string.passage_list_sort, options, chosen) { index ->
            sortBy(ORDERS[index].first)
        }.also { it.showIn(root) }
    }

    /** Shows the passages in [chosen] order and stores it. */
    private fun sortBy(chosen: PassageOrder) {
        if (chosen == order) return
        order = chosen
        all = all?.let { PassageList.sorted(it, chosen) }
        showFound()
        storeOrder()
    }

    /** Stores the shown order, and again if it changed while being stored. */
    private fun storeOrder() {
        if (storingOrder != null) return
        val storing = order
        storingOrder = storing
        chooseOrder(storing) {
            storingOrder = null
            if (order != storing) storeOrder()
        }
    }

    /** Leaves out the passages [chosen] hides from now on. */
    fun filterBy(chosen: PassageFilter) {
        filterHandedOver = true
        if (chosen == filter) return
        filter = chosen
        showFound()
    }

    /**
     * Shows the passages the search finds and the filter does not hide, a line saying why there
     * is none, and a line under them naming how many are hidden and why.
     */
    private fun showFound() {
        val all = all ?: return
        val shown = PassageList.show(all, filter, search?.text?.toString().orEmpty())
        adapter?.show(shown.shown)
        empty?.apply {
            visibility = if (shown.shown.isEmpty()) View.VISIBLE else View.GONE
            setText(if (all.isEmpty()) R.string.passage_list_empty else R.string.passage_list_nothing_found)
            // With no search typed, the line under the cards says why the list is empty.
            if (all.isNotEmpty() && search?.text.isNullOrEmpty()) visibility = View.GONE
        }
        hidden?.apply {
            visibility = if (shown.hidden > 0) View.VISIBLE else View.GONE
            if (shown.hidden > 0) text = hiddenLine(context, shown)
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
            card.show(shown[position], order)
            return card
        }
    }

    private companion object {
        /** "3 passages hidden: archived, level", in the interface language. */
        fun hiddenLine(context: Context, shown: ShownPassages): String {
            val count = context.resources.getQuantityString(R.plurals.passage_list_hidden, shown.hidden, shown.hidden)
            val reasons = shown.reasons.joinToString(", ") { context.getString(REASONS.getValue(it)) }
            return context.getString(R.string.passage_list_hidden_by, count, reasons)
        }

        /** How the line under the cards names each reason. */
        val REASONS = mapOf(
            HideReason.SEARCH to R.string.passage_list_hidden_search,
            HideReason.ARCHIVED to R.string.passage_list_hidden_archived,
            HideReason.UNTAGGED to R.string.passage_list_hidden_untagged,
            HideReason.TAGS to R.string.passage_list_hidden_tags,
            HideReason.LEVEL to R.string.passage_list_hidden_level,
            HideReason.MAX_LEVEL to R.string.passage_list_hidden_max_level,
            HideReason.TRANSLATION to R.string.passage_list_hidden_translation,
        )

        /** Below the status bar, as on the other screens. */
        const val TOP = 48
        const val SEARCH = 1
        const val LIST = 2
        const val LOG_TAG = "PassageList"

        /** The orders the list offers, in the order the choice lists them, with their names. */
        val ORDERS = listOf(
            PassageOrder.ADDRESS to R.string.passage_list_sort_address,
            PassageOrder.LEVEL to R.string.passage_list_sort_level,
            PassageOrder.MAX_LEVEL to R.string.passage_list_sort_max_level,
            PassageOrder.RECENTLY_CREATED to R.string.passage_list_sort_newest,
            PassageOrder.OLDEST_TRAINED to R.string.passage_list_sort_untrained,
        )
    }
}
