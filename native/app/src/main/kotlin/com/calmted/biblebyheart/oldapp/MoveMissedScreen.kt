package com.calmted.biblebyheart.oldapp

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import com.calmted.biblebyheart.R
import com.calmted.biblebyheart.ui.PlaceholderScreen.Action
import com.calmted.biblebyheart.ui.kit.Button
import com.calmted.biblebyheart.ui.kit.Label
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.nav.Screen
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.TextStyle
import com.calmted.biblebyheart.ui.theme.Theme

/**
 * Shown on a start when the old app's data is there but could not be moved: says calmly that
 * nothing is lost, and offers to try again, to send a report through the share sheet, or to go
 * on for now. The old data is only ever read, so it stays as it was whatever the person picks.
 *
 * [tryAgain] runs the move again and calls back with whether it missed again; on a miss the
 * screen stays and says so, with the new [reason]. [missedAgain] is true for a screen built
 * again after such a try.
 */
class MoveMissedScreen(
    override val kind: String,
    private val theme: () -> Theme,
    private val clock: FrameClock,
    reason: String,
    missedAgain: Boolean,
    private val tryAgain: (onMissedAgain: (String) -> Unit) -> Unit,
    later: () -> Unit,
) : Screen() {
    var reason: String = reason
        private set

    /** True while a try runs: the buttons wait for it. */
    var trying: Boolean = false
        private set

    /** True after a try that missed again. */
    var missedAgain: Boolean = missedAgain
        private set

    val actions: List<Action> = listOf(
        Action(R.string.move_missed_try_again) { runTry() },
        Action(R.string.move_missed_report) { view?.let { report(it.context) } },
        Action(R.string.move_missed_later, later),
    )

    private var view: View? = null
    private var status: Label? = null
    private var buttons: List<Button> = emptyList()
    private var parts: List<View> = emptyList()

    private fun runTry() {
        if (trying) return
        trying = true
        render()
        tryAgain { newReason ->
            reason = newReason
            trying = false
            missedAgain = true
            render()
        }
    }

    override fun createView(context: Context): View {
        val theme = theme()
        val p = theme.palette
        val column = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            val edge = theme.dp(Metrics.SCREEN_EDGE)
            setPadding(edge, theme.dp(TOP), edge, theme.dp(Metrics.SPACE_XXXL))
        }
        column.addView(Label(context, theme, TextStyle.TITLE).apply { setText(R.string.move_missed_title) })
        column.addView(
            Label(context, theme, TextStyle.BODY, p.textSecond).apply { setText(R.string.move_missed_body) },
            spaced(theme, Metrics.SPACE_S),
        )
        status = Label(context, theme, TextStyle.BODY).apply { setText(R.string.move_missed_again) }
        column.addView(status, spaced(theme, Metrics.SPACE_M))
        buttons = actions.mapIndexed { i, action ->
            val kind = if (i == 0) Button.Kind.PRIMARY else Button.Kind.SECONDARY
            Button(context, theme, clock, kind).apply {
                setText(action.label)
                setOnClickListener { action.run() }
            }.also { column.addView(it, spaced(theme, if (i == 0) Metrics.SPACE_XXL else Metrics.SPACE_M)) }
        }
        parts = (0 until column.childCount).map(column::getChildAt)
        val root = ScrollView(context).apply {
            setBackgroundColor(p.background)
            isFillViewport = true
            addView(column)
        }
        view = root
        render()
        return root
    }

    private fun render() {
        status?.visibility = if (missedAgain) View.VISIBLE else View.GONE
        buttons.forEach { it.isEnabled = !trying }
    }

    override fun parts(): List<View> = parts

    override fun save(out: Bundle) {
        out.putString(REASON, reason)
        out.putBoolean(MISSED_AGAIN, missedAgain)
    }

    /** Opens the share sheet with a report of the reason and the versions, which the person reads before sending. */
    private fun report(context: Context) {
        val text = MoveReport.text(
            intro = context.getString(R.string.move_missed_report_intro),
            reason = reason,
            appVersion = appVersion(context),
            androidVersion = "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
        )
        val send = Intent(Intent.ACTION_SEND)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_EMAIL, arrayOf(MoveReport.ADDRESS))
            .putExtra(Intent.EXTRA_SUBJECT, context.getString(R.string.move_missed_report_subject))
            .putExtra(Intent.EXTRA_TEXT, text)
        context.startActivity(Intent.createChooser(send, null))
    }

    private fun appVersion(context: Context): String = try {
        val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(context.packageName, 0)
        }
        info.versionName ?: "?"
    } catch (e: PackageManager.NameNotFoundException) {
        "?"
    }

    private fun spaced(theme: Theme, topDp: Int) = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT,
    ).apply { topMargin = theme.dp(topDp) }

    companion object {
        private const val REASON = "reason"
        private const val MISSED_AGAIN = "missed_again"

        /** Below the status bar, as on the other screens. */
        private const val TOP = 48

        /** The reason [save] wrote. */
        fun reason(state: Bundle): String = state.getString(REASON).orEmpty()

        /** Whether [save] found a try that missed again. */
        fun missedAgain(state: Bundle): Boolean = state.getBoolean(MISSED_AGAIN)
    }
}
