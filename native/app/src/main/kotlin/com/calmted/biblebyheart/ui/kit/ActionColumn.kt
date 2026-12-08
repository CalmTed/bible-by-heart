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
import com.calmted.biblebyheart.ui.art.ArtworkView
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.Theme

/**
 * A screen's scrolling column: its picture's [ArtRoom] on top, then the content, then the action
 * buttons at the bottom, in thumb reach, also when the content is short: the space left over
 * sits between the content and the buttons. A long content pushes the buttons down and scrolls.
 * The column ends above the navigation bar and the keyboard, both of which the window reaches under.
 */
class ActionColumn(context: Context, private val theme: Theme) : ScrollView(context) {
    private val column = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        val edge = theme.dp(Metrics.SCREEN_EDGE)
        setPadding(edge, theme.dp(TOP), edge, theme.dp(Metrics.SPACE_XXXL))
    }
    private var room: View = ArtRoom(context, theme)
    private val gap = Space(context)

    /** A space above the content that takes the room the content leaves, so the content sits lower than the middle. */
    private val lead = Space(context)

    /** Whether the content is centered between the picture and the buttons; see [centerContent]. */
    private var centered = false

    /** How many buttons are at the end of the column. */
    private var actions = 0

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

    /** Takes the picture's room away, for a form that has no picture. */
    fun hidePicture() {
        room.visibility = View.GONE
    }

    /** Shows [artwork] in the picture's place, instead of the placeholder, at the same size. */
    fun setPicture(artwork: Artwork) {
        val picture = ArtworkView(context, artwork, theme.dp(ArtRoom.HEIGHT))
        val index = column.indexOfChild(room)
        column.removeViewAt(index)
        column.addView(picture, index, room.layoutParams)
        room = picture
    }

    /** Puts [view] above the picture, as a title row with the screen's top buttons; the picture then sits [Metrics.SPACE_L] below it. */
    fun addHeader(view: View) {
        column.addView(view, 0, spaced(0))
        (room.layoutParams as LinearLayout.LayoutParams).topMargin = theme.dp(Metrics.SPACE_L)
    }

    /** Adds [view] at the end of the content, [topDp] below what is above it. */
    fun addContent(view: View, topDp: Int = 0) {
        column.addView(view, column.indexOfChild(gap), spaced(topDp))
    }

    /** Adds [view] under the buttons already there; the first one sits [topDp] below what is above it. */
    fun addAction(view: View, topDp: Int) {
        column.addView(view, spaced(topDp))
        actions++
    }

    /** The column's room, content and buttons, top to bottom, for the screen's parts. */
    fun parts(): List<View> = (0 until column.childCount).map(column::getChildAt).filter { it !== gap && it !== lead }

    /** Takes out the header, the content and the buttons, leaving the room. */
    fun clear() {
        column.removeAllViews()
        actions = 0
        column.addView(room, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT,
        ).apply { bottomMargin = theme.dp(Metrics.SPACE_XL) })
        column.addView(lead, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, if (centered) LEAD_WEIGHT else 0f))
        column.addView(gap, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
    }

    /**
     * Puts the content lower than the middle: the room above it is twice the room below it, so
     * the fields sit where a thumb reaches them, and the buttons stay at the bottom.
     */
    fun centerContent() {
        centered = true
        (lead.layoutParams as LinearLayout.LayoutParams).weight = LEAD_WEIGHT
        column.requestLayout()
    }

    private fun spaced(topDp: Int) = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT,
    ).apply { topMargin = theme.dp(topDp) }

    companion object {
        /** Below the status bar, as on the other screens. */
        const val TOP = 48

        /** Above the first action button. */
        const val FIRST_ACTION_SPACE = Metrics.SPACE_XL

        /** The room above centered content, against the room below it at weight 1. */
        private const val LEAD_WEIGHT = 2f
    }
}
