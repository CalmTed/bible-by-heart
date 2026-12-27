package com.calmted.biblebyheart.passages

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.SystemClock
import android.text.Editable
import android.text.TextWatcher
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ListView
import com.calmted.biblebyheart.R
import com.calmted.biblebyheart.data.DataNews
import com.calmted.biblebyheart.data.LevelRange
import com.calmted.biblebyheart.data.PassageFilter
import com.calmted.biblebyheart.data.PassageOrder
import com.calmted.biblebyheart.data.Tag
import com.calmted.biblebyheart.feedback.ReportButton
import com.calmted.biblebyheart.ui.art.FilterIcon
import com.calmted.biblebyheart.ui.art.PlusIcon
import com.calmted.biblebyheart.ui.art.SortIcon
import com.calmted.biblebyheart.ui.kit.BottomInset
import com.calmted.biblebyheart.ui.kit.Button
import com.calmted.biblebyheart.ui.kit.ChoiceDialog
import com.calmted.biblebyheart.ui.kit.ConfirmDialog
import com.calmted.biblebyheart.translations.EsvCredit
import com.calmted.biblebyheart.ui.kit.Entrance
import com.calmted.biblebyheart.ui.kit.IconButton
import com.calmted.biblebyheart.ui.kit.Input
import com.calmted.biblebyheart.ui.kit.Label
import com.calmted.biblebyheart.ui.kit.esvCreditLink
import com.calmted.biblebyheart.ui.kit.MovingRows
import com.calmted.biblebyheart.ui.kit.RoundButton
import com.calmted.biblebyheart.ui.kit.SwipeRow
import com.calmted.biblebyheart.ui.kit.SystemBars
import com.calmted.biblebyheart.ui.kit.TopInset
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.nav.Screen
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.Motion
import com.calmted.biblebyheart.ui.theme.TextStyle
import com.calmted.biblebyheart.ui.theme.Theme

/**
 * The person's saved passages, which [loadPassages] hands over with the chosen order each time the
 * list comes into view (see [PassageList.refreshed]), as cards
 * (see [PassageList]), with a search field above them and a button beside it that opens the
 * choice of order; [chooseOrder] stores a new order and calls back on the main thread once it is
 * stored. A tap on a card runs [open] with its passage's id; a long
 * press shows its whole text, or only its first line again, and [showWholeText] stores that and
 * calls back on the main thread once it is stored.
 * The funnel beside the search runs [filters]; the passages the stored filter hides, or the one
 * [filterBy] hands over, are left out, and a line under the cards says how many and why.
 * A card swiped right uncovers the action that puts the chosen tag on its passage or takes it off,
 * or archives it or takes it out of the archive when no tag is chosen; swiped left, the action
 * that archives it, or deletes an archived one after asking. [change] stores each change, one
 * at a time in the order they are made, and calls back on the main thread once it is stored.
 * The plus beside the title offers the two ways to add a passage: from the suggestions, which runs
 * [suggested], and by hand, which runs [byHand]. The bug runs [report].
 */
class PassageListScreen(
    override val kind: String,
    private val theme: () -> Theme,
    private val clock: FrameClock,
    private val loadPassages: (onLoaded: (Result<SavedPassages>) -> Unit) -> Unit,
    private val chooseOrder: (order: PassageOrder, onStored: () -> Unit) -> Unit,
    private val showWholeText: (id: String, whole: Boolean, onStored: () -> Unit) -> Unit,
    private val change: (id: String, change: PassageChange, onStored: () -> Unit) -> Unit,
    val open: (id: String) -> Unit,
    val filters: () -> Unit,
    val suggested: () -> Unit,
    val byHand: () -> Unit,
    val report: () -> Unit,
    /** The levels the list shows, in place of the stored filter's; null keeps the stored ones. */
    private val levels: LevelRange? = null,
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

    /** The choice of how to add a passage while it is open. */
    private var addDialog: ChoiceDialog? = null

    private var search: Input? = null
    private var empty: Label? = null
    private var hidden: Label? = null
    private var esvCredit: View? = null
    private var adapter: CardAdapter? = null
    private var rows: MovingRows? = null

    /** Passages whose whole-text choice is being stored; one write each at a time, so they land in order. */
    private val storing = mutableSetOf<String>()

    /** The tag a swipe puts on a passage; null for the archive. */
    private var swipeTag: Tag? = null

    /** Changes shown and not yet confirmed stored, oldest first; one is stored at a time, so they land in order. */
    private val pendingChanges = ArrayDeque<Pair<String, PassageChange>>()
    private var storingChange = false

    /** Whether the order and the filter were read from the store; they are read once. */
    private var settingsRead = false

    /** How many reads were started; a read that is not the latest one is dropped. */
    private var loads = 0

    private var root: FrameLayout? = null

    /** The question before a deletion while it is open. */
    private var removeDialog: ConfirmDialog? = null

    override fun createView(context: Context): View {
        val theme = theme()
        val p = theme.palette
        val edge = theme.dp(Metrics.SCREEN_EDGE)
        val root = FrameLayout(context).apply { setBackgroundColor(p.background) }
        this.root = root
        val column = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
        }
        root.addView(column, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        val title = Label(context, theme, TextStyle.TITLE).apply { setText(R.string.passage_list_title) }
        val titleRow = ReportButton.titleRow(context, theme, clock, title, report)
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
        // The list scrolls under the add button, so its last card stays clear of the button.
        val bottom = theme.dp(Metrics.SPACE_XXXL + RoundButton.SIZE + BottomInset.GAP)
        val add = RoundButton(context, theme, clock, PlusIcon.of(p.onAccent), R.string.passage_list_add) { openAdd(root) }
        root.addView(add, FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT).apply {
            gravity = Gravity.BOTTOM or Gravity.END
            marginEnd = edge
        })
        BottomInset.hideUnderKeyboard(add)
        val hidden = Label(context, theme, TextStyle.CAPTION, p.textSecond).apply {
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(0, theme.dp(Metrics.SPACE_S), 0, 0)
            visibility = View.GONE
        }
        this.hidden = hidden
        val esvCredit = esvCreditLink(context, theme, clock).apply { visibility = View.GONE }
        this.esvCredit = esvCredit
        val list = ListView(context).apply {
            id = LIST
            // Plain views in a column, so hiding a line leaves no room behind.
            addFooterView(LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                addView(hidden, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
                addView(esvCredit, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    gravity = Gravity.CENTER_HORIZONTAL
                })
            }, null, false)
            this.adapter = adapter
            divider = ColorDrawable(Color.TRANSPARENT)
            dividerHeight = theme.dp(Metrics.SPACE_M)
            selector = ColorDrawable(Color.TRANSPARENT)
            isVerticalScrollBarEnabled = false
            clipToPadding = false
            // A swiped card slides past the list's side padding, up to the screen's edges.
            clipChildren = false
            setPadding(edge, theme.dp(Metrics.SPACE_L), edge, bottom)
        }
        rows = MovingRows(list, clock) { row -> ((row as? SwipeRow)?.content as? PassageCard)?.passage?.id ?: UNDER_CARDS }
        column.addView(list, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
        parts = listOf(titleRow, searchRow, list)

        // The window reaches under the system bars from Android 15 on: the last card scrolls clear of the
        // navigation bar, the title sits below the status bar.
        SystemBars.follow(column) { top, bar, _ ->
            column.setPadding(0, top + theme.dp(TopInset.GAP), 0, 0)
            list.setPadding(edge, theme.dp(Metrics.SPACE_L), edge, bottom + bar)
            (add.layoutParams as FrameLayout.LayoutParams).bottomMargin = theme.dp(BottomInset.GAP) + bar
            add.requestLayout()
        }

        // Read each time the list comes back into view, the first time too, so a passage trained or
        // changed on another screen shows its new level and last training.
        DataNews.follow(root, ::reload)
        return root
    }

    /**
     * Reads the passages again. The order and the filter come from the store only the first time;
     * after that the filter, the search and the order the person chose stay as they are. A read
     * that is overtaken by a later one is dropped.
     */
    private fun reload() {
        val attempt = ++loads
        loadPassages { loaded ->
            if (attempt != loads) return@loadPassages
            loaded.fold(
                onSuccess = {
                    if (!settingsRead) {
                        order = it.order
                        if (!filterHandedOver) filter = levels?.let { range -> it.filter.copy(levels = range) } ?: it.filter
                        settingsRead = true
                    }
                    swipeTag = it.swipeTag
                    all = PassageList.sorted(
                        PassageList.refreshed(it.passages, all.orEmpty(), pendingChanges.toList(), storing.toSet(), swipeTag),
                        order,
                    )
                },
                onFailure = { error ->
                    Log.e(LOG_TAG, "Passages not loaded", error)
                    if (all == null) all = emptyList()
                },
            )
            showFound()
        }
    }

    /**
     * Opens the choice of order over the screen, once the passages and their stored order are
     * loaded, so the loaded order never replaces a choice; one at a time.
     */
    private fun openSort(root: FrameLayout) {
        if (all == null || sortDialog?.isAttachedToWindow == true) return
        val options = PassageOrders.CHOICES.map { root.context.getString(it.second) }
        val chosen = PassageOrders.CHOICES.indexOfFirst { it.first == order }
        sortDialog = ChoiceDialog(root.context, theme(), clock, R.string.passage_list_sort, options, chosen) { index ->
            sortBy(PassageOrders.CHOICES[index].first)
        }.also { it.showIn(root) }
    }

    /** Opens the choice of how to add a passage over the screen; one at a time. */
    private fun openAdd(root: FrameLayout) {
        if (addDialog?.isAttachedToWindow == true) return
        val options = listOf(R.string.passage_list_add_suggested, R.string.passage_list_add_by_hand).map(root.context::getString)
        addDialog = ChoiceDialog(root.context, theme(), clock, R.string.passage_list_add, options, NONE_CHOSEN) { index ->
            if (index == 0) suggested() else byHand()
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
        esvCredit?.visibility = if (EsvCredit.due(shown.shown.filter { it.text.isNotEmpty() }.map { it.translationId })) View.VISIBLE else View.GONE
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

    /** What a swipe right does to [item]: the chosen tag on or off, or the archive when none is chosen. */
    private fun leftChange(item: ListedPassage): PassageChange =
        swipeTag?.let { PassageChange.Tagged(it.id, it.id !in item.tagIds) } ?: PassageChange.Archived(!item.archived)

    private fun label(context: Context, change: PassageChange): String = when (change) {
        is PassageChange.Tagged -> context.getString(
            if (change.on) R.string.passage_swipe_tag_add else R.string.passage_swipe_tag_remove, swipeTag?.name.orEmpty(),
        )
        is PassageChange.Archived -> context.getString(if (change.on) R.string.passage_swipe_archive else R.string.passage_swipe_unarchive)
        PassageChange.Removed -> context.getString(R.string.passage_swipe_delete)
    }

    /** Runs a swipe's action on the passage [id] as it is now: [of] tells what it does to it. */
    private fun swiped(id: String, of: (ListedPassage) -> PassageChange) {
        val item = all?.firstOrNull { it.id == id } ?: return
        when (val change = of(item)) {
            PassageChange.Removed -> confirmRemove(id)
            else -> make(id, change)
        }
    }

    /** Asks before deleting the passage [id]; one question at a time. */
    private fun confirmRemove(id: String) {
        val root = root ?: return
        if (removeDialog?.let { it.isAttachedToWindow && !it.isClosing } == true) return
        removeDialog = ConfirmDialog(
            root.context, theme(), clock, R.string.passage_delete_title, R.string.passage_delete_text,
            R.string.passage_swipe_delete, Button.Kind.DANGER,
        ) { make(id, PassageChange.Removed) }.also { it.showIn(root) }
    }

    /** Shows [change] of the passage [id] at once and stores it. */
    private fun make(id: String, change: PassageChange) {
        val all = all ?: return
        this.all = if (change == PassageChange.Removed) {
            all.filter { it.id != id }
        } else {
            all.map { if (it.id == id) PassageList.changed(it, change, swipeTag) else it }
        }
        showFound()
        pendingChanges.addLast(id to change)
        storeChanges()
    }

    /** Stores the oldest change not yet stored, then the next one. A change stays pending until it is stored. */
    private fun storeChanges() {
        if (storingChange) return
        val (id, next) = pendingChanges.firstOrNull() ?: return
        storingChange = true
        change(id, next) {
            pendingChanges.removeFirstOrNull()
            storingChange = false
            storeChanges()
        }
    }

    override fun parts(): List<View> = parts

    override fun opened() {
        adapter?.open()
    }

    private fun edged(edge: Int, top: Int) = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT,
    ).apply { setMargins(edge, top, edge, 0) }

    /**
     * The cards of the passages found, reusing the ones that scroll out of sight. Each time the
     * list opens the cards in sight rise in one after another, as the suggestions do (see [open]);
     * a change made while it is open, or on the filters over it, slides them to their new places.
     */
    private inner class CardAdapter(private val theme: Theme) : BaseAdapter() {
        private var shown: List<ListedPassage> = emptyList()

        /** The list opened and no card has risen in yet; while they are laid out to, [arriving]. */
        private var opens = false
        private var arriving = false

        /** The rows that rose in while arriving: a row handed out again in the same layout rises once. */
        private val risen = HashSet<View>()

        /** Until when the cards are still rising in, in uptime milliseconds. */
        private var risingUntil = 0L

        fun show(passages: List<ListedPassage>) {
            shown = passages
            rows?.changing(passages.map { it.id } + UNDER_CARDS, still = opens || SystemClock.uptimeMillis() < risingUntil)
            if (opens && passages.isNotEmpty()) arrive()
            notifyDataSetChanged()
        }

        /** Lets the cards in sight rise in, at once or when the list first has some. */
        fun open() {
            if (rows?.takeAway() == true) return
            opens = true
            if (shown.isEmpty()) return
            arrive()
            notifyDataSetChanged()
        }

        private fun arrive() {
            opens = false
            arriving = true
            risingUntil = SystemClock.uptimeMillis() + Motion.AFTER_ENTER_MS
            // Posted after the layout the change asks for, which hands out the cards in sight.
            root?.post {
                arriving = false
                risen.clear()
            }
        }

        override fun getCount(): Int = shown.size
        override fun getItem(position: Int): ListedPassage = shown[position]
        override fun getItemId(position: Int): Long = position.toLong()

        override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
            val row = convertView as? SwipeRow ?: SwipeRow(parent.context, theme, clock, PassageCard(parent.context, theme, clock))
            val card = row.content as PassageCard
            if (convertView == null) {
                card.setOnClickListener { card.passage?.let { open(it.id) } }
                card.setOnLongClickListener {
                    card.passage?.let { toggleWholeText(it.id) }
                    true
                }
            }
            val item = shown[position]
            // Handed out from the top one in sight down, so the list scrolled far rises as one at its top.
            if (card.passage?.id != item.id) {
                row.closeNow()
                rows?.placed(row)
            }
            if (arriving && risen.add(row)) Entrance.riseIn(row, risen.size - 1, clock, theme)
            card.show(item, order)
            val left = leftChange(item)
            row.setLeftAction(label(row.context, left), if (left is PassageChange.Tagged) Button.Kind.SECONDARY else Button.Kind.PRIMARY) {
                swiped(item.id, ::leftChange)
            }
            val right = rightChange(item)
            row.setRightAction(label(row.context, right), if (item.archived) Button.Kind.DANGER else Button.Kind.PRIMARY) {
                swiped(item.id, ::rightChange)
            }
            return row
        }
    }

    private companion object {
        /** What a swipe left does to [item]: archives it, or deletes it once it is archived. */
        fun rightChange(item: ListedPassage): PassageChange =
            if (item.archived) PassageChange.Removed else PassageChange.Archived(true)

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
            HideReason.TRANSLATION to R.string.passage_list_hidden_translation,
        )
        const val SEARCH = 1
        const val LIST = 2

        /** What the line under the cards goes by among the rows that move. */
        const val UNDER_CARDS = "under-cards"

        /** A choice with no option marked. */
        const val NONE_CHOSEN = -1
        const val LOG_TAG = "PassageList"
    }
}
