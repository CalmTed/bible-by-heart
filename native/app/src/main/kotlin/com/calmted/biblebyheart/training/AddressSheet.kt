package com.calmted.biblebyheart.training

import android.content.Context
import android.widget.LinearLayout
import com.calmted.biblebyheart.R
import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.address.AddressPick
import com.calmted.biblebyheart.address.AddressPickerView
import com.calmted.biblebyheart.data.BookNameLanguage
import com.calmted.biblebyheart.ui.kit.Sheet
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.Theme

/**
 * The address picker risen as a sheet to answer a test: the translation stays the one of [place],
 * so there is no row of translations, and its button ("Check John 3:16") closes the sheet and hands
 * the address to [picked] at once. Back goes back through the picker's steps, then closes the sheet.
 */
class AddressSheet(
    context: Context,
    theme: Theme,
    clock: FrameClock,
    place: AskedTest.Place,
    interfaceLanguage: BookNameLanguage,
    private val picked: (Address) -> Unit,
) : Sheet(context, theme, clock) {
    private val picker = AddressPickerView(
        context, theme, clock, translations = emptyList(), interfaceLanguage, place.translationId, AddressPick(),
        buttonText = { address -> context.getString(R.string.training_check, address) },
        heading = { title -> title },
        picked = { _, address -> check(address) },
        fallback = place.translationId,
    )

    init {
        // The picker keeps its own edges and lifts its button off the bottom by itself.
        card.setPadding(0, theme.dp(Metrics.SPACE_XL), 0, 0)
        val height = (resources.displayMetrics.heightPixels * HEIGHT_SHARE).toInt()
        card.addView(picker, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, height))
    }

    override fun stepBack() {
        if (picker.canStepBack) picker.stepBack() else close()
    }

    private fun check(address: Address) {
        if (isClosing) return
        close()
        picked(address)
    }

    private companion object {
        /** How much of the screen's height the sheet takes: the steps fit without scrolling, the test stays in sight above. */
        const val HEIGHT_SHARE = 0.82f
    }
}
