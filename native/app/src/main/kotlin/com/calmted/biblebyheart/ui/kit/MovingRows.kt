package com.calmted.biblebyheart.ui.kit

import android.view.View
import android.view.ViewTreeObserver
import android.widget.ListView
import com.calmted.biblebyheart.ui.motion.AnimatedValue
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.motion.RowPlaces
import com.calmted.biblebyheart.ui.theme.Motion

/**
 * Slides the rows of [list] to their new places when what it shows changes: each from where it
 * stood, or from the edge it was behind, and a row that was not there fades in. A change on the way
 * bends each row toward its newer place. [idOf] tells which row a view of the list shows.
 *
 * Use: hand every new list of ids to [changing] before the list is told of it, and call [placed]
 * for a view that is given to another row.
 */
class MovingRows(private val list: ListView, private val clock: FrameClock, private val idOf: (View) -> String) {
    /** A row on its way, [offset] from its place. */
    private class Move(val id: String, val offset: AnimatedValue)

    private val moves = HashMap<View, Move>()
    private val fades = HashMap<View, AnimatedValue>()

    /** What the rows on the display were laid out from. */
    private var laid: List<String> = emptyList()
    private var next: List<String> = emptyList()

    /** The rows before a change that is not laid out yet. */
    private var before: RowPlaces? = null
    private var speeds: Map<String, Float> = emptyMap()

    /** The change was made while the list was out of sight, such as on a screen over it. */
    private var away = false

    /** Whether the rows show a change made out of sight, once: they move then instead of arriving. */
    fun takeAway(): Boolean = away.also { away = false }

    /** The list is about to show [ids]. With [still] they take their places at once. */
    fun changing(ids: List<String>, still: Boolean) {
        next = ids
        // Taken back before it was laid out, a change moves nothing.
        if (still || !Entrance.moves || laid.isEmpty() || ids == laid) {
            before = null
            away = false
            laid = ids
            return
        }
        if (before != null) return
        val views = (0 until list.childCount).map(list::getChildAt)
        before = RowPlaces(laid, views.associate { idOf(it) to it.top + it.translationY }, list.height.toFloat())
        speeds = moves.values.associate { it.id to it.offset.velocity }
        away = !list.isAttachedToWindow
        // Out of sight the list hears of no change: it is laid out anew when it comes back.
        if (away) list.requestLayout()
        val wait = if (away) Motion.AFTER_ENTER_MS else 0L
        list.viewTreeObserver.addOnPreDrawListener(object : ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean {
                list.viewTreeObserver.removeOnPreDrawListener(this)
                before?.let { start(it, wait) }
                before = null
                laid = next
                return true
            }
        })
    }

    /** Puts a [view] on its way in its place at once. */
    fun placed(view: View) {
        moves.remove(view)?.let { move ->
            move.offset.stop()
            view.translationY = 0f
        }
        fades.remove(view)?.let { fade ->
            fade.stop()
            view.alpha = 1f
        }
    }

    private fun start(from: RowPlaces, wait: Long) {
        for (view in (0 until list.childCount).map(list::getChildAt)) {
            val id = idOf(view)
            val offset = from.offset(id, view.top.toFloat(), view.height.toFloat())
            placed(view)
            when {
                offset == null -> fadeIn(view, wait)
                offset != 0f -> slide(view, id, offset, wait)
            }
        }
    }

    private fun slide(view: View, id: String, from: Float, wait: Long) {
        view.translationY = from
        val move = Move(id, AnimatedValue(clock, from, threshold = 0.5f) { view.translationY = it })
        moves[view] = move
        after(wait) {
            if (moves[view] === move) {
                move.offset.animateTo(0f, Motion.MOVE, speeds[id] ?: 0f) { if (moves[view] === move) moves.remove(view) }
            }
        }
    }

    private fun fadeIn(view: View, wait: Long) {
        view.alpha = 0f
        val fade = AnimatedValue(clock, 0f, threshold = 0.005f) { view.alpha = it.coerceIn(0f, 1f) }
        fades[view] = fade
        after(wait) {
            if (fades[view] === fade) fade.animateTo(1f, Motion.GENTLE) { if (fades[view] === fade) fades.remove(view) }
        }
    }

    private fun after(wait: Long, run: () -> Unit) {
        if (wait == 0L) run() else list.postDelayed(run, wait)
    }
}
