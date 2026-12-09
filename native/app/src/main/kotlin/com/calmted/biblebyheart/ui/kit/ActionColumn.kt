package com.calmted.biblebyheart.ui.kit

import android.content.Context
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.LayerDrawable
import android.os.Build
import android.view.View
import android.view.WindowInsets
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Space
import com.calmted.biblebyheart.ui.art.Artwork
import com.calmted.biblebyheart.ui.art.ArtworkDrawable
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.Theme

/**
 * A screen's scrolling column with no picture: the content sits lower than the middle, where a
 * thumb reaches it, and the action buttons at the bottom, also when the content is short. A long
 * content pushes the buttons down and scrolls. The column ends above the navigation bar and the
 * keyboard, both of which the window reaches under.
 */
class ActionColumn(context: Context, private val theme: Theme) : ScrollView(context) {
    private val column = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        val edge = theme.dp(Metrics.SCREEN_EDGE)
        setPadding(edge, theme.dp(TOP), edge, theme.dp(Metrics.SPACE_XXXL))
    }

    /** The room above the content: twice the room below it, so the content sits lower than the middle. */
    private val lead = Space(context)
    private val gap = Space(context)

    /** Runs when the room the navigation bar and the keyboard take at the bottom changes. */
    var onBottomChanged: (() -> Unit)? = null

    init {
        setBackgroundColor(theme.palette.background)
        isFillViewport = true
        clipToPadding = false
        addView(column)
        clear()
        setOnApplyWindowInsetsListener { view, insets ->
            val bottom = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                insets.getInsets(WindowInsets.Type.ime() or WindowInsets.Type.navigationBars()).bottom
            } else {
                0
            }
            if (bottom != view.paddingBottom) {
                view.setPadding(0, 0, 0, bottom)
                onBottomChanged?.invoke()
            }
            insets
        }
        // The navigator adds the screen after the window handed out its insets: ask for them again.
        addOnAttachStateChangeListener(object : OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(view: View) = view.requestApplyInsets()
            override fun onViewDetachedFromWindow(view: View) {}
        })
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

    /** The column's content and buttons, top to bottom, for the screen's parts. */
    fun parts(): List<View> = (0 until column.childCount).map(column::getChildAt).filter { it !== gap && it !== lead }

    /** Takes out the content and the buttons. */
    fun clear() {
        column.removeAllViews()
        column.addView(lead, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, LEAD_WEIGHT))
        column.addView(gap, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
    }

    private fun spaced(topDp: Int) = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT,
    ).apply { topMargin = theme.dp(topDp) }

    companion object {
        /** Below the status bar, as on the other screens. */
        const val TOP = 48

        /** Above the first action button. */
        const val FIRST_ACTION_SPACE = Metrics.SPACE_XL

        /** The room above the content, against the room below it at weight 1. */
        private const val LEAD_WEIGHT = 2f
    }
}
