package com.calmted.biblebyheart.home

import android.content.Context
import android.view.Gravity
import android.widget.FrameLayout
import android.widget.LinearLayout
import com.calmted.biblebyheart.R
import com.calmted.biblebyheart.ui.AppLanguage
import com.calmted.biblebyheart.ui.art.CloseIcon
import com.calmted.biblebyheart.ui.kit.Fold
import com.calmted.biblebyheart.ui.kit.IconButton
import com.calmted.biblebyheart.ui.kit.Label
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.TextStyle
import com.calmted.biblebyheart.ui.theme.Theme

/**
 * Fedir's messages on home, one card each, above everything else (see [HomeMessages]): its kind
 * over its text, and a cross that closes it for good. It asks [load] each time the app comes into
 * view, and shows a message from its start and takes it away at its end by the phone's clock, also
 * while home stays open. A message that begins while home is seen folds open, and a closed or ended
 * one folds away; [close] keeps that it was closed. With nothing to show it takes no room.
 */
class HomeMessagesView(
    context: Context,
    private val theme: Theme,
    private val clock: FrameClock,
    private val language: AppLanguage,
    private val load: (onLoaded: (KeptMessages) -> Unit) -> Unit,
    private val close: (id: String) -> Unit,
) : LinearLayout(context) {
    private var kept = KeptMessages.NONE
    private var shownMessages: List<ShownMessage> = emptyList()
    private val again = Runnable(::render)

    /** The cards open or opening, by their message's id. */
    private val folds = LinkedHashMap<String, Fold>()

    /** The messages were shown once: until then they stand in their places as home opens. */
    private var filled = false

    init {
        orientation = VERTICAL
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        if (visibility == VISIBLE) {
            load { loaded ->
                kept = loaded
                render()
            }
        } else {
            removeCallbacks(again)
        }
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        removeCallbacks(again)
    }

    /** Shows the messages of this moment, and looks again when the next one begins or ends. */
    private fun render() {
        val now = System.currentTimeMillis()
        val shown = kept.shown(now, language)
        removeCallbacks(again)
        if (windowVisibility == VISIBLE) {
            kept.nextChange(now)?.let { at -> postDelayed(again, (at - now).coerceAtMost(MAX_WAIT)) }
        }
        val before = shownMessages.associateBy { it.id }
        val still = !filled
        filled = true
        if (shown == shownMessages) return
        shownMessages = shown
        val ids = shown.map { it.id }.toSet()
        for (gone in folds.keys - ids) folds.remove(gone)?.let { fold -> fold.show(false) { removeView(fold) } }
        var last = -1
        for (message in shown) {
            val same = folds[message.id]?.takeIf { before[message.id] == message }
            if (same == null || indexOfChild(same) < last) {
                val was = folds.remove(message.id)
                was?.let(::removeView)
                val fold = Fold(context, clock, card(message), gap = theme.dp(Metrics.SPACE_S), open = was != null)
                folds[message.id] = fold
                last += 1
                addView(fold, last.coerceAtMost(childCount), LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
                fold.show(true, still)
            } else {
                last = indexOfChild(same)
            }
        }
    }

    private fun closeMessage(id: String) {
        kept = kept.copy(closed = kept.closed + id)
        close(id)
        render()
    }

    private fun card(message: ShownMessage): FrameLayout {
        val palette = theme.palette
        val (kindText, kindColor) = when (message.kind) {
            HomeMessageKind.NEWS -> R.string.home_message_news to palette.accent
            HomeMessageKind.PROBLEM -> R.string.home_message_problem to palette.attention
            HomeMessageKind.MAINTENANCE -> R.string.home_message_maintenance to palette.textSecond
        }
        val edge = theme.dp(Metrics.SPACE_L)
        val closeSize = theme.dp(CLOSE_TARGET)
        val words = LinearLayout(context).apply {
            orientation = VERTICAL
            setPadding(edge, edge, closeSize, edge)
            addView(Label(context, theme, TextStyle.CAPTION, kindColor).apply { setText(kindText) })
            addView(
                Label(context, theme, TextStyle.BODY).apply { text = message.text },
                LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply { topMargin = theme.dp(Metrics.SPACE_XS) },
            )
        }
        val cross = IconButton(context, theme, clock, CloseIcon.of(palette.textSecond), R.string.home_message_close) {
            closeMessage(message.id)
        }
        return FrameLayout(context).apply {
            background = theme.rounded(palette.surface, Metrics.CORNER)
            addView(words, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT))
            addView(cross, FrameLayout.LayoutParams(closeSize, closeSize, Gravity.TOP or Gravity.END))
        }
    }

    private companion object {
        /** The cross's touch target, in dp: the platform's least. */
        const val CLOSE_TARGET = 48

        /** The longest wait before looking again, so a far end is not one long timer. */
        const val MAX_WAIT = 6 * 60 * 60 * 1000L
    }
}
