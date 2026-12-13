package com.calmted.biblebyheart.account

import android.content.Context
import android.text.SpannableString
import android.text.Spanned
import android.text.TextPaint
import android.text.method.LinkMovementMethod
import android.text.style.ClickableSpan
import android.view.View
import android.widget.TextView
import com.calmted.biblebyheart.R
import com.calmted.biblebyheart.ui.kit.LegalLinks
import com.calmted.biblebyheart.ui.kit.openWebLink
import com.calmted.biblebyheart.ui.theme.TextStyle
import com.calmted.biblebyheart.ui.theme.Theme

/** A line naming the Privacy policy and the Terms of use, whose names open their pages. */
object LegalText {
    /** The line [template], which holds the policy's name first and the terms' second. */
    fun view(context: Context, theme: Theme, template: Int, style: TextStyle = TextStyle.BODY): TextView {
        val privacy = context.getString(R.string.settings_privacy)
        val terms = context.getString(R.string.settings_terms)
        val full = context.getString(template, privacy, terms)
        val text = SpannableString(full)
        link(text, full, privacy, LegalLinks.privacy(context), context, theme)
        link(text, full, terms, LegalLinks.TERMS, context, theme)
        return TextView(context).apply {
            theme.style(this, style, theme.palette.textSecond)
            setText(text)
            movementMethod = LinkMovementMethod.getInstance()
        }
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
