package com.calmted.biblebyheart.account

import android.content.Context
import android.text.SpannableString
import android.text.Spanned
import android.text.TextPaint
import android.text.method.LinkMovementMethod
import android.text.style.ClickableSpan
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import com.calmted.biblebyheart.R
import com.calmted.biblebyheart.ui.kit.LegalLinks
import com.calmted.biblebyheart.ui.kit.Toggle
import com.calmted.biblebyheart.ui.kit.openWebLink
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.TextStyle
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
        val privacy = context.getString(R.string.settings_privacy)
        val terms = context.getString(R.string.settings_terms)
        val full = context.getString(R.string.register_agree, privacy, terms)
        val text = SpannableString(full)
        link(text, full, privacy, LegalLinks.privacy(context), context, theme)
        link(text, full, terms, LegalLinks.TERMS, context, theme)
        addView(
            TextView(context).apply {
                theme.style(this, TextStyle.BODY, theme.palette.textSecond)
                setText(text)
                movementMethod = LinkMovementMethod.getInstance()
            },
            LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f),
        )
    }

    private fun link(text: SpannableString, full: String, name: String, url: String, context: Context, theme: Theme) {
        val start = full.indexOf(name)
        if (start < 0) return
        text.setSpan(
            object : ClickableSpan() {
                override fun onClick(view: View) = openWebLink(context, url)

                override fun updateDrawState(paint: TextPaint) {
                    paint.color = theme.palette.accent
                    paint.isUnderlineText = true
                }
            },
            start,
            start + name.length,
            Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
        )
    }
}
