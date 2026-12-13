package com.calmted.biblebyheart.ui.kit

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.RippleDrawable
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.TextStyle
import com.calmted.biblebyheart.ui.theme.Theme

/**
 * One row of a list: a title, an optional line under it in the second text color, and an
 * optional view at the end, such as a switch or a mark. A row with a click listener ripples
 * under the finger.
 */
class ListRow(context: Context, private val theme: Theme) : LinearLayout(context) {

    private val titleView = Label(context, theme, TextStyle.BODY_STRONG)
    private val subtitleView = Label(context, theme, TextStyle.BODY, theme.palette.textSecond)
    private var trailing: View? = null

    var title: CharSequence
        get() = titleView.text
        set(value) {
            titleView.text = value
        }

    /** Hidden while null. */
    var subtitle: CharSequence?
        get() = subtitleView.text.takeIf { subtitleView.visibility == VISIBLE }
        set(value) {
            subtitleView.text = value
            subtitleView.visibility = if (value == null) GONE else VISIBLE
        }

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        minimumHeight = theme.dp(Metrics.ROW_HEIGHT)
        val edge = theme.dp(Metrics.SCREEN_EDGE)
        val vertical = theme.dp(Metrics.SPACE_M)
        setPadding(edge, vertical, edge, vertical)
        foreground = RippleDrawable(
            ColorStateList.valueOf(theme.palette.backdrop), null, ColorDrawable(theme.palette.text),
        )
        val texts = LinearLayout(context).apply { orientation = VERTICAL }
        texts.addView(titleView)
        texts.addView(subtitleView)
        subtitle = null
        addView(texts, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
    }

    /** Puts [view] at the end of the row, in place of the one before; null removes it. */
    fun setTrailing(view: View?) {
        trailing?.let { removeView(it) }
        trailing = view
        if (view != null) {
            addView(view, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
                marginStart = theme.dp(Metrics.SPACE_M)
            })
        }
    }

    override fun setEnabled(enabled: Boolean) {
        super.setEnabled(enabled)
        alpha = if (enabled) 1f else Metrics.DISABLED_ALPHA
    }
}
