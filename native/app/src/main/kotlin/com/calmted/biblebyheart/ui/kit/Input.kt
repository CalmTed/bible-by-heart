package com.calmted.biblebyheart.ui.kit

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.text.InputType
import android.widget.EditText
import com.calmted.biblebyheart.ui.art.Artwork
import com.calmted.biblebyheart.ui.art.ArtworkDrawable
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.TextStyle
import com.calmted.biblebyheart.ui.theme.Theme

/**
 * A text field inside the gradient outline, with an accent cursor and a quiet hint. One line
 * of plain text unless the owner sets another input type. A [leadingIcon] sits at its start,
 * showing what kind of text it takes.
 */
open class Input(
    context: Context,
    theme: Theme,
    style: TextStyle = TextStyle.BODY,
    leadingIcon: Artwork? = null,
) : EditText(context) {
    init {
        val palette = theme.palette
        theme.style(this, style)
        setHintTextColor(palette.textSecond)
        highlightColor = theme.selection
        inputType = InputType.TYPE_CLASS_TEXT
        minHeight = theme.dp(Metrics.BUTTON_HEIGHT)
        setPadding(
            theme.dp(Metrics.SPACE_L), theme.dp(Metrics.SPACE_M),
            theme.dp(Metrics.SPACE_L), theme.dp(Metrics.SPACE_M),
        )
        background = theme.gradientOutline(Metrics.CORNER_INPUT)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            textCursorDrawable = GradientDrawable().apply {
                setColor(palette.accent)
                setSize(theme.dp(Metrics.OUTLINE), 0)
            }
        }
        if (leadingIcon != null) {
            val size = theme.dp(ICON)
            setCompoundDrawablesRelative(ArtworkDrawable(leadingIcon, size).apply { setBounds(0, 0, size, size) }, null, null, null)
            compoundDrawablePadding = theme.dp(Metrics.SPACE_M)
        }
    }

    override fun setEnabled(enabled: Boolean) {
        super.setEnabled(enabled)
        alpha = if (enabled) 1f else Metrics.DISABLED_ALPHA
    }

    private companion object {
        /** The leading icon's side, in dp. */
        const val ICON = 20
    }
}
