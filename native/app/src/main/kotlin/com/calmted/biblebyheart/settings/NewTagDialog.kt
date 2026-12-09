package com.calmted.biblebyheart.settings

import android.content.Context
import android.text.InputFilter
import android.view.inputmethod.EditorInfo
import android.widget.LinearLayout
import com.calmted.biblebyheart.R
import com.calmted.biblebyheart.passages.TagChoice
import com.calmted.biblebyheart.ui.kit.Button
import com.calmted.biblebyheart.ui.kit.Dialog
import com.calmted.biblebyheart.ui.kit.Input
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.Theme

/**
 * The name of a new tag, typed as in the passage editor; [onName] is told the typed name once when
 * it is added. A blank name keeps the dialog open.
 */
class NewTagDialog(
    context: Context,
    theme: Theme,
    clock: FrameClock,
    private val onName: (String) -> Unit,
) : Dialog(context, theme, clock, R.string.settings_swipe_tag_new_title) {
    private val field = Input(context, theme).apply {
        hint = context.getString(R.string.passage_editor_new_tag_hint)
        filters = arrayOf(InputFilter.LengthFilter(TagChoice.MAX_NAME))
        imeOptions = EditorInfo.IME_ACTION_DONE
        setOnEditorActionListener { _, action, _ ->
            if (action == EditorInfo.IME_ACTION_DONE) add()
            action == EditorInfo.IME_ACTION_DONE
        }
    }

    init {
        val edge = theme.dp(Metrics.SCREEN_EDGE)
        fun edged(top: Int) = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT,
        ).apply { setMargins(edge, top, edge, 0) }
        card.addView(field, edged(0))
        val add = Button(context, theme, clock, Button.Kind.PRIMARY).apply {
            setText(R.string.settings_swipe_tag_add)
            setOnClickListener { add() }
        }
        card.addView(add, edged(theme.dp(Metrics.SPACE_XL)))
        val cancel = Button(context, theme, clock, Button.Kind.SECONDARY).apply {
            setText(R.string.dialog_cancel)
            setOnClickListener { close() }
        }
        card.addView(cancel, edged(theme.dp(Metrics.SPACE_S)).apply { bottomMargin = theme.dp(Metrics.SPACE_M) })
    }

    private fun add() {
        if (isClosing) return
        val name = TagChoice.cleanName(field.text.toString()) ?: return
        close()
        onName(name)
    }
}
