package com.calmted.biblebyheart.ui.kit

import android.content.Context
import com.calmted.biblebyheart.R
import com.calmted.biblebyheart.translations.EsvCredit
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.theme.TextStyle
import com.calmted.biblebyheart.ui.theme.Theme

/** The quiet line that names the ESV's owner wherever [EsvCredit.due] says so; a tap opens its site. */
fun esvCreditLink(context: Context, theme: Theme, clock: FrameClock): TextLink = TextLink(context, theme, clock).apply {
    theme.style(this, TextStyle.CAPTION, theme.palette.textSecond)
    setPadding(0, paddingTop, 0, paddingBottom)
    setText(R.string.esv_credit)
    setOnClickListener { openWebLink(context, EsvCredit.URL) }
}
