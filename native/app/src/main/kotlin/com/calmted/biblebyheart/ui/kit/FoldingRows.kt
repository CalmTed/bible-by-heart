package com.calmted.biblebyheart.ui.kit

import android.annotation.SuppressLint
import android.content.Context
import android.view.View
import android.widget.LinearLayout
import com.calmted.biblebyheart.ui.motion.Arrival
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.motion.RowOrder
import com.calmted.biblebyheart.ui.theme.Theme

/**
 * A group's card of rows that come and go (see [RowGroup]): a row that left the list folds away in
 * its place, a new one folds open, and the rest follow. What the card is first filled with stands
 * there at once.
 *
 * Out of sight, under another screen, it takes no change: its screen shows it anew when it comes
 * back, and the rows move then, once the screen is at rest.
 */
@SuppressLint("ViewConstructor")
class FoldingRows(context: Context, private val theme: Theme, private val clock: FrameClock) : LinearLayout(context) {
    /** A row in its [fold]: the [hairline] over it, then what it shows, the last in [box]. */
    private class Row(val fold: Fold, val box: LinearLayout, val hairline: View)

    /** The rows by their ids, in the order they stand in, those on their way out too. */
    private var rows: Map<String, Row> = emptyMap()
    private val arrival = Arrival(clock.nowNanos)

    init {
        orientation = VERTICAL
        RowGroup.asCard(this, theme)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        arrival.arrived()
    }

    /** Shows [views], each by the id of what it tells of, in place of what the card showed. */
    fun show(views: List<Pair<String, View>>) {
        val still = rows.isEmpty()
        if (!still && !isAttachedToWindow) return
        val byId = views.toMap()
        val before = rows
        val wait = arrival.waitMs
        rows = RowOrder.leaving(before.keys.toList(), views.map { it.first }).associateWith { before[it] ?: made(still) }
        rows.values.forEachIndexed { i, row ->
            if (getChildAt(i) !== row.fold) {
                removeView(row.fold)
                addView(row.fold, i, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
            }
        }
        // All stand in their places by now: a row that closes at once is taken out here.
        for ((id, row) in rows) {
            val view = byId[id]
            if (view == null) {
                row.fold.show(false, wait = wait) { drop(id) }
            } else {
                if (row.box.childCount > 1) row.box.removeViewAt(1)
                row.box.addView(view)
                row.hairline.visibility = if (id == views.first().first) GONE else VISIBLE
                row.fold.show(true, still, wait)
            }
        }
    }

    private fun drop(id: String) {
        rows[id]?.let { removeView(it.fold) }
        rows = rows - id
    }

    private fun made(open: Boolean): Row {
        val hairline = RowGroup.hairline(context, theme)
        val box = LinearLayout(context).apply {
            orientation = VERTICAL
            addView(hairline)
        }
        return Row(Fold(context, clock, box, open = open), box, hairline)
    }
}
