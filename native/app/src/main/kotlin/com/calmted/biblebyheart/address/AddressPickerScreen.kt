package com.calmted.biblebyheart.address

import android.content.Context
import android.os.Bundle
import android.view.View
import com.calmted.biblebyheart.R
import com.calmted.biblebyheart.data.BookNameLanguage
import com.calmted.biblebyheart.feedback.ReportButton
import com.calmted.biblebyheart.translations.OwnText
import com.calmted.biblebyheart.translations.ShippedTranslation
import com.calmted.biblebyheart.ui.kit.BottomInset
import com.calmted.biblebyheart.ui.kit.SystemBars
import com.calmted.biblebyheart.ui.kit.TopInset
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.nav.Screen
import com.calmted.biblebyheart.ui.theme.Theme

/**
 * Where an address is picked, on a screen of its own: the [AddressPickerView] with the
 * [translations] above the books, "My own text" last, starting from [translationId], and the bug
 * beside the title. Back from the books leaves the picker. The screen opens at [pick], a pick that
 * fits the translation's numbering. Own text names its books and numbers its verses as [OwnText]
 * says for [interfaceLanguage]. Add hands the translation and the address to [picked]; the bug
 * runs [report].
 */
class AddressPickerScreen(
    override val kind: String,
    private val theme: () -> Theme,
    private val clock: FrameClock,
    private val translations: List<ShippedTranslation>,
    private val interfaceLanguage: BookNameLanguage,
    translationId: String,
    pick: AddressPick,
    private val picked: (translationId: String, address: Address) -> Unit,
    /** The translation a picker goes back to when [translationId] is not offered. */
    private val fallback: String,
    val report: () -> Unit,
) : Screen() {
    private var startTranslationId = translationId
    private var startPick = pick
    private var view: AddressPickerView? = null
    private var parts: List<View> = emptyList()

    /** The chosen translation's id, one of [translations] or [OwnText.ID]. */
    val translationId: String
        get() = view?.translationId ?: startTranslationId

    val pick: AddressPick
        get() = view?.pick ?: startPick

    override val canStepBack: Boolean
        get() = view?.canStepBack == true

    override fun stepBack() {
        view?.stepBack()
    }

    override fun parts(): List<View> = parts

    override fun createView(context: Context): View {
        val theme = theme()
        // A view built again, such as for another theme, opens where the one before it stood.
        startTranslationId = translationId
        startPick = pick
        val view = AddressPickerView(
            context, theme, clock, translations, interfaceLanguage, startTranslationId, startPick,
            buttonText = { address -> context.getString(R.string.address_picker_add, address) },
            heading = { title -> ReportButton.titleRow(context, theme, clock, title, report) },
            picked = picked,
            fallback = fallback,
        ).apply {
            setBackgroundColor(theme.palette.background)
        }
        this.view = view
        parts = view.parts
        // The window reaches under the system bars from Android 15 on: the steps and the button sit above the
        // navigation bar, the title below the status bar.
        SystemBars.follow(view) { top, bar, _ ->
            view.setPadding(0, top + theme.dp(TopInset.GAP), 0, 0)
            view.bottomInset = bar
        }
        return view
    }

    /** Hands the picked address to the caller, unless nothing is picked or it is too long. */
    fun add() {
        AddressPickerView.addable(pick, translationId, interfaceLanguage)?.let { picked(translationId, it) }
    }

    override fun save(out: Bundle) {
        out.putString(TRANSLATION, translationId)
        out.putInt(BOOK, pick.book ?: NONE)
        out.putInt(CHAPTER, pick.chapter ?: NONE)
        out.putIntArray(START, pick.start?.let { intArrayOf(it.first, it.second) })
        out.putIntArray(END, pick.end?.let { intArrayOf(it.first, it.second) })
    }

    companion object {
        private const val TRANSLATION = "translation"
        private const val BOOK = "book"
        private const val CHAPTER = "chapter"
        private const val START = "start"
        private const val END = "end"
        private const val NONE = -1

        /** The translation a saved picker had chosen; null when none was saved. */
        fun translationId(state: Bundle): String? = state.getString(TRANSLATION)

        /** The pick a saved picker had come to, not yet checked against any numbering. */
        fun pick(state: Bundle): AddressPick {
            fun verse(key: String) = state.getIntArray(key)?.takeIf { it.size == 2 }?.let { it[0] to it[1] }
            return AddressPick(
                book = state.getInt(BOOK, NONE).takeIf { it != NONE },
                chapter = state.getInt(CHAPTER, NONE).takeIf { it != NONE },
                start = verse(START),
                end = verse(END),
            )
        }
    }
}
