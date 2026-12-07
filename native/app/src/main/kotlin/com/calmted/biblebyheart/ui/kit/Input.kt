package com.calmted.biblebyheart.ui.kit

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.text.InputType
import android.widget.EditText
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.TextStyle
import com.calmted.biblebyheart.ui.theme.Theme

/**
 * A text field inside the gradient outline, with an accent cursor and a quiet hint. One line
 * of plain text unless the owner sets another input type.
 */
open class Input(
    context: Context,
    theme: Theme,
    style: TextStyle = TextStyle.BODY,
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
    }

    override fun setEnabled(enabled: Boolean) {
        super.setEnabled(enabled)
        alpha = if (enabled) 1f else Metrics.DISABLED_ALPHA
    }
}
