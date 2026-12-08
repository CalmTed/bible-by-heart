package com.calmted.biblebyheart.settings

import android.content.Context
import android.os.Bundle
import android.text.Editable
import android.text.InputFilter
import android.text.TextWatcher
import android.util.Log
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import com.calmted.biblebyheart.R
import com.calmted.biblebyheart.data.TrainMode
import com.calmted.biblebyheart.translations.ShippedTranslation
import com.calmted.biblebyheart.ui.kit.Button
import com.calmted.biblebyheart.ui.kit.ChoiceDialog
import com.calmted.biblebyheart.ui.kit.ConfirmDialog
import com.calmted.biblebyheart.ui.kit.Input
import com.calmted.biblebyheart.ui.kit.Label
import com.calmted.biblebyheart.ui.kit.ListRow
import com.calmted.biblebyheart.ui.kit.RowGroup
import com.calmted.biblebyheart.ui.kit.Toggle
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.nav.Screen
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.TextStyle
import com.calmted.biblebyheart.ui.theme.Theme

/**
 * One train mode's editor: its name, whether it is on, how many tests a session takes and the
 * translation it takes passages from. Each change is stored at once and calls [changed] on the
 * main thread; a deleted mode calls [leave] too. The mode is read by [loadMode]; a mode that is
 * not there leaves at once.
 *
 * Deleting asks first and is not offered for a mode that ships with the app.
 */
class TrainModeEditorScreen(
    override val kind: String,
    private val theme: () -> Theme,
    private val clock: FrameClock,
    private val modeId: String,
    private val translations: List<ShippedTranslation>,
    private val loadMode: (id: String, onLoaded: (Result<TrainMode?>) -> Unit) -> Unit,
    private val saveMode: (TrainMode, onStored: () -> Unit) -> Unit,
    private val deleteMode: (TrainMode, onDeleted: (Boolean) -> Unit) -> Unit,
    private val changed: () -> Unit,
    private val leave: () -> Unit,
) : Screen() {
    private var parts: List<View> = emptyList()
    private var root: FrameLayout? = null

    /** The mode as last read or changed; null until it is read. */
    private var mode: TrainMode? = null

    private var nameField: Input? = null
    private var enabledToggle: Toggle? = null
    private var lengthRow: ListRow? = null
    private var translationRow: ListRow? = null
    private var deleteButton: Button? = null

    override fun save(out: Bundle) {
        out.putString(MODE_ID, modeId)
    }

    override fun createView(context: Context): View {
        val theme = theme()
        val edge = theme.dp(Metrics.SCREEN_EDGE)
        val root = FrameLayout(context).apply { setBackgroundColor(theme.palette.background) }
        this.root = root
        val scroll = ScrollView(context).apply {
            clipToPadding = false
            isVerticalScrollBarEnabled = false
        }
        val column = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(edge, theme.dp(TOP), edge, theme.dp(Metrics.SPACE_XXXL))
        }
        scroll.addView(column)
        root.addView(scroll, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        column.addView(Label(context, theme, TextStyle.TITLE).apply { setText(R.string.settings_train_mode_edit_title) })

        val name = Input(context, theme).apply {
            hint = context.getString(R.string.settings_train_mode_name)
            filters = arrayOf(InputFilter.LengthFilter(TrainModeEdit.NAME_MAX))
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(text: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(text: CharSequence?, start: Int, before: Int, count: Int) {}
                override fun afterTextChanged(text: Editable?) {
                    val typed = text?.toString() ?: return
                    change { it.copy(name = typed) }
                }
            })
        }
        nameField = name
        val nameRow = LinearLayout(context).apply {
            setPadding(edge, theme.dp(Metrics.SPACE_M), edge, theme.dp(Metrics.SPACE_M))
            addView(name, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        }
        val toggle = Toggle(context, theme, clock, false)
        enabledToggle = toggle
        val enabled = ListRow(context, theme).apply {
            title = context.getString(R.string.settings_train_mode_enabled)
            setTrailing(toggle)
            setOnClickListener { change { it.copy(enabled = !it.enabled) } }
        }
        RowGroup.addTo(column, theme, context.getString(R.string.settings_train_mode_edit_heading), listOf(nameRow, enabled))

        val length = ListRow(context, theme).apply {
            title = context.getString(R.string.settings_train_mode_length)
            setOnClickListener { askLength(root) }
        }
        lengthRow = length
        val translation = ListRow(context, theme).apply {
            title = context.getString(R.string.settings_train_mode_translation)
            setOnClickListener { askTranslation(root) }
        }
        translationRow = translation
        RowGroup.addTo(column, theme, context.getString(R.string.settings_train_mode_passages_heading), listOf(length, translation))

        val delete = Button(context, theme, clock, Button.Kind.DANGER).apply {
            setText(R.string.settings_train_mode_delete)
            setOnClickListener { askDelete(root) }
        }
        deleteButton = delete
        column.addView(delete, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            topMargin = theme.dp(Metrics.SPACE_XXL)
        })
        parts = (0 until column.childCount).map(column::getChildAt)

        // The window reaches under the navigation bar from Android 15 on: the last rows scroll clear of it.
        scroll.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(view: View) = view.requestApplyInsets()
            override fun onViewDetachedFromWindow(view: View) {}
        })

        loadMode(modeId) { loaded ->
            loaded.fold(
                onSuccess = { found ->
                    if (found == null) {
                        leave()
                    } else {
                        mode = found
                        show(found)
                    }
                },
                onFailure = { Log.e(LOG_TAG, "Train mode not loaded", it) },
            )
        }
        return root
    }

    override fun parts(): List<View> = parts

    /** Shows [shown] in the fields; a name already in the field is left alone, so the cursor stays. */
    private fun show(shown: TrainMode) {
        val context = root?.context ?: return
        nameField?.let { if (it.text.toString() != shown.name) it.setText(shown.name) }
        enabledToggle?.isOn = shown.enabled
        lengthRow?.subtitle = TrainModeEdit.lengthLabel(context, shown.sessionLength)
        translationRow?.subtitle = translationName(context, shown.translationId)
        deleteButton?.isEnabled = TrainModeEdit.canDelete(shown)
    }

    /** The name of the translation [id]; "Any translation" for null. */
    private fun translationName(context: Context, id: String?): String =
        if (id == null) context.getString(R.string.settings_train_mode_translation_any)
        else translations.firstOrNull { it.id == id }?.name ?: id

    /** Applies [update] to the mode, shows it and stores it; nothing when it is unchanged. */
    private fun change(update: (TrainMode) -> TrainMode) {
        val current = mode ?: return
        val next = update(current)
        if (next == current) return
        mode = next
        show(next)
        saveMode(next) { changed() }
    }

    /** Opens the session lengths; the chosen one is stored at once. */
    private fun askLength(root: FrameLayout) {
        val current = mode ?: return
        val context = root.context
        val options = TrainModeEdit.LENGTHS.map { TrainModeEdit.lengthLabel(context, it) }
        ChoiceDialog(context, theme(), clock, R.string.settings_train_mode_length, options, TrainModeEdit.LENGTHS.indexOf(current.sessionLength)) { index ->
            change { it.copy(sessionLength = TrainModeEdit.LENGTHS[index]) }
        }.showIn(root)
    }

    /** Opens the translations, "Any translation" first; the chosen one is stored at once. */
    private fun askTranslation(root: FrameLayout) {
        val current = mode ?: return
        val context = root.context
        val options = listOf(context.getString(R.string.settings_train_mode_translation_any)) + translations.map { it.name }
        val index = current.translationId?.let { id -> translations.indexOfFirst { it.id == id } }
        val chosen = when {
            current.translationId == null -> 0
            index == null || index < 0 -> -1
            else -> index + 1
        }
        ChoiceDialog(context, theme(), clock, R.string.settings_train_mode_translation, options, chosen) { choice ->
            change { it.copy(translationId = if (choice == 0) null else translations[choice - 1].id) }
        }.showIn(root)
    }

    /** Asks before the mode is deleted, as nothing brings it back. */
    private fun askDelete(root: FrameLayout) {
        ConfirmDialog(
            root.context, theme(), clock,
            R.string.settings_train_mode_delete_title, R.string.settings_train_mode_delete_text,
            R.string.settings_train_mode_delete, Button.Kind.DANGER,
        ) { deleteNow() }.showIn(root)
    }

    private fun deleteNow() {
        val current = mode ?: return
        deleteMode(current) { deleted ->
            if (deleted) {
                changed()
                leave()
            }
        }
    }

    companion object {
        private const val MODE_ID = "modeId"

        /** Below the status bar, as on the other screens. */
        private const val TOP = 48
        private const val LOG_TAG = "TrainModeEditor"

        /** The id of the mode a saved editor was open on. */
        fun modeId(state: Bundle): String? = state.getString(MODE_ID)
    }
}
