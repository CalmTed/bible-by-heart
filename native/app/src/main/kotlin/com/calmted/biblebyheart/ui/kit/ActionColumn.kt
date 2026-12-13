package com.calmted.biblebyheart.ui.kit

import android.content.Context
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.LayerDrawable
import android.view.View
import android.widget.LinearLayout
import android.widget.Space
import com.calmted.biblebyheart.ui.art.Artwork
import com.calmted.biblebyheart.ui.art.ArtworkDrawable
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.Theme

/**
 * A screen's scrolling column with little content and no picture: the content stands in the middle
 * of the screen and the action buttons at the bottom, in thumb reach, also when the content is short. A long
 * content pushes the buttons down and scrolls. The column ends above the navigation bar and the
 * keyboard, both of which the window reaches under, and scrolls out of sight at the status bar.
 */
class ActionColumn(context: Context, private val theme: Theme) : ScreenScroll(context) {
    private val column = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        val edge = theme.dp(Metrics.SCREEN_EDGE)
        setPadding(edge, theme.dp(TopInset.GAP), edge, theme.dp(BottomInset.GAP))
    }

    /** The room above the content, as large as the room below it, so the content stands in the middle. */
    private val lead = Space(context)
    private val gap = Space(context)

    /** The buttons not for the typing, which give their room up while the keyboard is open. */
    private val underKeyboard = mutableListOf<View>()

    /** Runs when the room the navigation bar and the keyboard take at the bottom changes. */
    var onBottomChanged: (() -> Unit)? = null

    init {
        setBackgroundColor(theme.palette.background)
        isFillViewport = true
        addView(column)
        clear()
        SystemBars.follow(this) { top, bar, keyboard ->
            val bottom = maxOf(bar, keyboard)
            underKeyboard.forEach { it.visibility = if (keyboard > 0) GONE else VISIBLE }
            if (top != paddingTop) setPadding(0, top, 0, paddingBottom)
            if (bottom != paddingBottom) {
                setPadding(0, paddingTop, 0, bottom)
                onBottomChanged?.invoke()
            }
        }
    }

    /** Paints [backdrop] behind the whole column, over the background color. It does not scroll. */
    fun setBackdrop(backdrop: Artwork) {
        background = LayerDrawable(arrayOf(ColorDrawable(theme.palette.background), ArtworkDrawable(backdrop)))
    }

    /** Adds [view] at the end of the content, [topDp] below what is above it. */
    fun addContent(view: View, topDp: Int = 0) {
        column.addView(view, column.indexOfChild(gap), spaced(topDp))
    }

    /** Adds [view] under the buttons already there; the first one sits [topDp] below what is above it. */
    fun addAction(view: View, topDp: Int) {
        column.addView(view, spaced(topDp))
    }

    /** Adds [view] as [addAction] does, gone while the keyboard is open: it is not for the typing. */
    fun addActionUnderKeyboard(view: View, topDp: Int) {
        underKeyboard += view
        addAction(view, topDp)
    }

    /** The column's content and buttons, top to bottom, for the screen's parts. */
    fun parts(): List<View> = (0 until column.childCount).map(column::getChildAt).filter { it !== gap && it !== lead }

    /** Takes out the content and the buttons. */
    fun clear() {
        column.removeAllViews()
        underKeyboard.clear()
        column.addView(lead, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
        column.addView(gap, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
    }

    private fun spaced(topDp: Int) = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT,
    ).apply { topMargin = theme.dp(topDp) }

    companion object {
        /** Above the first action button. */
        const val FIRST_ACTION_SPACE = Metrics.SPACE_XL
    }
}
