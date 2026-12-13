package com.calmted.biblebyheart.account

import android.content.Context
import android.view.Gravity
import android.widget.LinearLayout
import com.calmted.biblebyheart.R
import com.calmted.biblebyheart.ui.kit.Toggle
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.Theme

/**
 * The agreement line of the register form: a switch, then "I agree with the Privacy policy and
 * the Terms of use". The two names open their pages; a tap anywhere else on the line flips the
 * switch and [onChange] hears the new state.
 */
class AgreeRow(
    context: Context,
    theme: Theme,
    clock: FrameClock,
    private val onChange: () -> Unit,
) : LinearLayout(context) {
    private val toggle = Toggle(context, theme, clock, on = false)

    /** Whether the person has agreed. */
    val agreed: Boolean get() = toggle.isOn

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        isClickable = true
        isFocusable = true
        setOnClickListener {
            toggle.isOn = !toggle.isOn
            onChange()
        }
        addView(toggle, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
            marginEnd = theme.dp(Metrics.SPACE_M)
        })
        addView(
            LegalText.view(context, theme, R.string.register_agree),
            LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f),
        )
    }
}
