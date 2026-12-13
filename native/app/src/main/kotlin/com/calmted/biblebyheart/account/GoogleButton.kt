package com.calmted.biblebyheart.account

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import com.calmted.biblebyheart.R
import com.calmted.biblebyheart.ui.art.ArtworkDrawable
import com.calmted.biblebyheart.ui.art.GoogleMark
import com.calmted.biblebyheart.ui.kit.Button
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.Theme

/** The account forms' "Sign in with Google": the outlined button with Google's mark at its start. */
fun googleButton(context: Context, theme: Theme, clock: FrameClock, onTap: () -> Unit): Button =
    Button(context, theme, clock, Button.Kind.SECONDARY).apply {
        setText(R.string.google_sign_in)
        val size = theme.dp(MARK)
        val mark = ArtworkDrawable(GoogleMark.artwork, size).apply { setBounds(0, 0, size, size) }
        // As wide as the mark, so the label stands in the button's middle.
        val balance = ColorDrawable(Color.TRANSPARENT).apply { setBounds(0, 0, size, size) }
        val side = theme.dp(Metrics.SPACE_L)
        setPadding(side, 0, side, 0)
        setCompoundDrawablesRelative(mark, null, balance, null)
        setOnClickListener { onTap() }
    }

/** The side of Google's mark, in dp. */
private const val MARK = 20
