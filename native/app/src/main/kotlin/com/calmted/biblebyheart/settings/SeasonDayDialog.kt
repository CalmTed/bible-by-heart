package com.calmted.biblebyheart.settings

import android.content.Context
import android.text.InputType
import android.view.inputmethod.EditorInfo
import android.widget.LinearLayout
import android.widget.Toast
import com.calmted.biblebyheart.R
import com.calmted.biblebyheart.ui.kit.Button
import com.calmted.biblebyheart.ui.kit.Dialog
import com.calmted.biblebyheart.ui.kit.Input
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.SeasonDay
import com.calmted.biblebyheart.ui.theme.Theme
import java.time.LocalDate

/**
 * Asks the day whose season the app shows, typed as 2027-03-26; an empty field is today. [onDay]
 * is told once, with null for today. Text that is no date says so and leaves the dialog open.
 */
class SeasonDayDialog(
    context: Context,
    theme: Theme,
    clock: FrameClock,
    private val onDay: (LocalDate?) -> Unit,
) : Dialog(context, theme, clock, R.string.settings_try_season) {
    private val field = Input(context, theme).apply {
        inputType = InputType.TYPE_CLASS_DATETIME or InputType.TYPE_DATETIME_VARIATION_DATE
        hint = context.getString(R.string.settings_try_season_hint)
        SeasonDay.tried?.let { setText(it.toString()) }
        imeOptions = EditorInfo.IME_ACTION_DONE
        setOnEditorActionListener { _, action, _ ->
            if (action == EditorInfo.IME_ACTION_DONE) submit()
            action == EditorInfo.IME_ACTION_DONE
        }
    }

    init {
        val edge = theme.dp(Metrics.SCREEN_EDGE)
        fun edged(top: Int) = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT,
        ).apply { setMargins(edge, top, edge, 0) }
        card.addView(field, edged(0))
        val show = Button(context, theme, clock, Button.Kind.PRIMARY).apply {
            setText(R.string.settings_try_season_show)
            setOnClickListener { submit() }
        }
        card.addView(show, edged(theme.dp(Metrics.SPACE_XL)))
        val cancel = Button(context, theme, clock, Button.Kind.SECONDARY).apply {
            setText(R.string.dialog_cancel)
            setOnClickListener { close() }
        }
        card.addView(cancel, edged(theme.dp(Metrics.SPACE_S)).apply { bottomMargin = theme.dp(Metrics.SPACE_M) })
    }

    private fun submit() {
        if (isClosing) return
        val typed = field.text.toString().trim()
        val day = SeasonDay.parse(typed)
        if (day == null && typed.isNotEmpty()) {
            Toast.makeText(context, R.string.settings_try_season_wrong, Toast.LENGTH_SHORT).show()
            return
        }
        close()
        onDay(day)
    }
}
