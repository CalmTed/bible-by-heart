package com.calmted.biblebyheart.ui.kit

import android.content.Context
import android.os.Build
import android.view.View
import android.view.WindowInsets
import android.widget.LinearLayout
import android.widget.ScrollView
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.Theme

/**
 * A screen's scrolling column with its action buttons at the bottom, in thumb reach, also when
 * the content is short: the room left between the content and the buttons is an [ArtRoom]. A
 * long content pushes the buttons down and scrolls. The column ends above the navigation bar and
 * the keyboard, both of which the window reaches under.
 */
class ActionColumn(context: Context, private val theme: Theme) : ScrollView(context) {
    private val column = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        val edge = theme.dp(Metrics.SCREEN_EDGE)
        setPadding(edge, theme.dp(TOP), edge, theme.dp(Metrics.SPACE_XXXL))
    }
    private val room = ArtRoom(context, theme)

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

    /** Adds [view] at the end of the content, [topDp] below what is above it. */
    fun addContent(view: View, topDp: Int = 0) = column.addView(view, column.indexOfChild(room), spaced(topDp))

    /** Adds [view] under the buttons already there; the first one sits [topDp] below the room. */
    fun addAction(view: View, topDp: Int) = column.addView(view, spaced(topDp))

    /** The column's content, room and buttons, top to bottom, for the screen's parts. */
    fun parts(): List<View> = (0 until column.childCount).map(column::getChildAt)

    /** Takes out the content and the buttons, leaving the empty room. */
    fun clear() {
        column.removeAllViews()
        column.addView(room, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f).apply {
            topMargin = theme.dp(Metrics.SPACE_XL)
        })
    }

    private fun spaced(topDp: Int) = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT,
    ).apply { topMargin = theme.dp(topDp) }

    companion object {
        /** Below the status bar, as on the other screens. */
        const val TOP = 48

        /** Above the first action button, with the room's own space above it. */
        const val FIRST_ACTION_SPACE = Metrics.SPACE_XL
    }
}
