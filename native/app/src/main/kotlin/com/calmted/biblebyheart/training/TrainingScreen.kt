package com.calmted.biblebyheart.training

import android.content.Context
import android.graphics.Paint
import android.graphics.PointF
import android.graphics.Rect
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.text.Editable
import android.text.SpannableString
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.TextWatcher
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import android.util.Log
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import com.calmted.biblebyheart.R
import com.calmted.biblebyheart.data.BookNameLanguage
import com.calmted.biblebyheart.data.PassageLevel
import com.calmted.biblebyheart.data.RecordId
import com.calmted.biblebyheart.data.StoredDataException
import com.calmted.biblebyheart.data.TestTry
import com.calmted.biblebyheart.feedback.ReportButton
import com.calmted.biblebyheart.training.AnswerOption.Mark
import com.calmted.biblebyheart.ui.art.CloseIcon
import com.calmted.biblebyheart.ui.kit.BottomInset
import com.calmted.biblebyheart.ui.kit.Button
import com.calmted.biblebyheart.ui.kit.Card
import com.calmted.biblebyheart.ui.kit.Chip
import com.calmted.biblebyheart.ui.kit.ChipFlow
import com.calmted.biblebyheart.ui.kit.Entrance
import com.calmted.biblebyheart.ui.kit.IconButton
import com.calmted.biblebyheart.ui.kit.Input
import com.calmted.biblebyheart.ui.kit.Label
import com.calmted.biblebyheart.ui.kit.esvCreditLink
import com.calmted.biblebyheart.ui.kit.Sheet
import com.calmted.biblebyheart.ui.kit.SystemBars
import com.calmted.biblebyheart.ui.kit.TextLink
import com.calmted.biblebyheart.ui.kit.TopInset
import com.calmted.biblebyheart.ui.motion.AnimatedValue
import com.calmted.biblebyheart.ui.motion.DragGesture
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.nav.Screen
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.Motion
import com.calmted.biblebyheart.ui.theme.TextStyle
import com.calmted.biblebyheart.ui.theme.Theme
import kotlin.math.abs
import kotlin.math.sign

/**
 * A training session: ✕ to leave, the progress in the middle and the bug at the top; under them
 * the test being asked: a chip with its level that opens the levels in a sheet, its prompt on top
 * and its answers at the bottom in thumb reach.
 *
 * [plan] hands over the tests, on the main thread, the first time the screen is built. A right
 * answer fills with the gradient, the phone gives a short tick, and the next test slides in from
 * the right; after the last one [finished] runs with the session id. A wrong answer goes quiet
 * beside the right one, marked, and Continue moves it a little later in the session, its misses and
 * tries going with it, and slides the next test in; the last test left is asked again at once.
 * After the third miss, or a long while
 * on a test at level 4 or 5, a quiet line steps the passage back to the level below and asks it
 * there. Another level picked in the levels' sheet replaces the test being asked with a new one
 * at it, the passage's own level kept. Each test answered right goes to [store] with the errors
 * made on the way, and so do a step back and the session's end, finished or left, for the
 * levels earned. A session of the passages [passageIds] alone keeps them through a restart, and
 * every session keeps where it stands: [plan] hands the [saved] one over again, and the screen
 * takes up its answers, words, text and tries where they were. A test answered by an address opens
 * the address picker in a sheet, its books named as [interfaceLanguage] says for own text.
 * A test answered by first words opens the keyboard under its field, and so does one answered by
 * typing the passage, with a row of the passage's words to take above the keyboard. A tap
 * on a done dot looks back at that test, its right answer marked, sliding in from the left; its
 * button, the current dot or back return to the test being asked. A sideways drag moves the test
 * in sight under the finger with the one beside it: to the right the test before, to the left the
 * next one while looking back; released past half the way, or flicked, it settles there. ✕ or back asks first in a sheet, whose Leave runs [leave].
 * The bug runs [report].
 */
class TrainingScreen(
    override val kind: String,
    private val theme: () -> Theme,
    private val clock: FrameClock,
    private val interfaceLanguage: BookNameLanguage,
    val passageIds: List<String>,
    saved: SavedTraining?,
    private val plan: (onPlanned: (Result<TrainingPlan.Session>) -> Unit) -> Unit,
    val finished: (sessionId: String) -> Unit,
    val leave: () -> Unit,
    private val store: (TrainingResults) -> Unit,
    val report: () -> Unit,
) : Screen() {
    /** The session; null until its tests are planned. */
    var run: TrainingRun? = null
        private set

    /** Where the session's tests come from, to ask one at another level; null until planned. */
    private var session: TrainingPlan.Session? = null

    /** The session saved before the screen was built again, until its tests are planned. */
    private var restoring: SavedTraining? = saved

    private var planning = false
    private var parts: List<View> = emptyList()
    private var builtTheme: Theme? = null
    private var root: FrameLayout? = null
    private var stage: FrameLayout? = null
    private var progress: TrainingProgress? = null
    private var message: Label? = null
    private var page: TestPage? = null
    private var leaving: View? = null

    /** The screen opened and no test was there yet to let its answers arrive. */
    private var opens = false

    /** The sheet open over the session, if any: the leave question or the levels. */
    private var sheet: Sheet? = null
    private val moveOn = Runnable { advance() }

    /** When the test being asked was first asked, on the clock that runs while the phone sleeps too. */
    private var askedAt = 0L

    /** The tries at the test being asked so far, and when the one under way began, on the wall clock. */
    private var tries: List<TestTry> = emptyList()
    private var tryStartedAt = 0L

    /** Whether the session's end is stored already. */
    private var ended = false

    /** Shows the level below once the test being asked has taken long enough to offer it. */
    private val stepBackDue = Runnable { run?.let { page?.render(it) } }

    /** How far the next test has slid in, from the edge it came from (0) to its place (1). */
    private val slide = AnimatedValue(clock, 1f, threshold = 0.001f) { applySlide() }

    /** The edge the sliding test comes from: 1 the right, -1 the left. */
    private var slideFrom = 1

    /** How far a sideways drag has moved the test in sight, in pixels: to the right toward the test before it. */
    private val swipe = AnimatedValue(clock, 0f, threshold = 0.5f) { applySwipe() }
    private var swipeGesture: DragGesture? = null

    /** Whether the touch under way may drag the tests sideways. */
    private var swipeTouch = false

    /** The test the drag uncovers beside the one in sight, and its side: -1 the one before, 1 the one after. */
    private var peek: TestPage? = null
    private var peekSide = 0

    /** Back asks before leaving while there are tests to answer. */
    override val canStepBack: Boolean
        get() = run?.finished == false

    override fun stepBack() {
        val sheet = sheet
        val run = run
        when {
            sheet != null && sheet.isOpen -> sheet.stepBack()
            run?.looking != null -> lookAt(run.current)
            else -> askToLeave()
        }
    }

    override fun createView(context: Context): View {
        val theme = theme()
        builtTheme = theme
        val edge = theme.dp(Metrics.SCREEN_EDGE)

        val root = FrameLayout(context).apply { setBackgroundColor(theme.palette.background) }
        this.root = root
        val column = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        root.addView(column, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))

        val progress = TrainingProgress(context, theme, clock, ::lookAt)
        this.progress = progress
        val close = IconButton(context, theme, clock, CloseIcon.of(theme.palette.textSecond), R.string.training_close) {
            if (canStepBack) askToLeave() else leave()
        }
        val top = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            val size = theme.dp(IconButton.SIZE)
            val reach = theme.dp((IconButton.SIZE - IconButton.ICON) / 2)
            // The icons' own edges stand in line with the content's edge while their touch targets reach past it.
            addView(close, LinearLayout.LayoutParams(size, size).apply { marginStart = -reach })
            addView(progress, LinearLayout.LayoutParams(0, size, 1f).apply {
                marginStart = theme.dp(Metrics.SPACE_S)
                marginEnd = theme.dp(Metrics.SPACE_S)
            })
            addView(ReportButton(context, theme, clock, report), LinearLayout.LayoutParams(size, size).apply { marginEnd = -reach })
        }
        column.addView(top, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            marginStart = edge
            marginEnd = edge
        })

        // A drag under way belongs to the view being replaced.
        swipe.stop()
        peek = null
        peekSide = 0
        val swipeGesture = DragGesture(DragGesture.Axis.HORIZONTAL, ViewConfiguration.get(context).scaledTouchSlop.toFloat(), swipe, ::releaseSwipe)
        this.swipeGesture = swipeGesture
        val stage = object : FrameLayout(context) {
            override fun onInterceptTouchEvent(event: MotionEvent): Boolean = swipeTouch(event, this) && swipeGesture.isDragging

            override fun onTouchEvent(event: MotionEvent): Boolean = swipeTouch(event, this)
        }.apply { clipChildren = true }
        this.stage = stage
        val message = Label(context, theme, TextStyle.BODY, theme.palette.textSecond).apply {
            gravity = Gravity.CENTER
            visibility = View.GONE
        }
        this.message = message
        stage.addView(message, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER).apply {
            marginStart = edge
            marginEnd = edge
        })
        column.addView(stage, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))

        // The window reaches under the system bars and the keyboard from Android 15 on: the answers stay above both.
        SystemBars.follow(root) { top, bar, keyboard ->
            column.setPadding(0, top + theme.dp(TopInset.GAP), 0, theme.dp(BottomInset.GAP) + maxOf(bar, keyboard))
        }
        root.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(view: View) {
                // A right answer left in sight when the person went to another screen moves on once they are back.
                if (this@TrainingScreen.run?.movesOn == true) view.postDelayed(moveOn, RIGHT_PAUSE_MS)
            }

            // The session moves on only in sight, so its end never replaces a screen opened over it.
            override fun onViewDetachedFromWindow(view: View) {
                view.removeCallbacks(moveOn)
                view.removeCallbacks(stepBackDue)
            }
        })

        parts = listOf(top, stage)
        val run = run
        if (run != null) show(run, slideFrom = 0) else load()
        return root
    }

    override fun parts(): List<View> = parts

    override fun save(out: Bundle) {
        out.putStringArrayList(PASSAGE_IDS, ArrayList(passageIds))
        val session = session
        val run = run
        val saved = when {
            session != null && run != null -> {
                val firstWords = page?.takeIf { it.index == run.current }?.firstWordsTyped.orEmpty()
                SavedTraining.of(session.id, run, tries, tryStartedAt, spent(), firstWords)
            }
            else -> restoring
        }
        saved?.let { out.putString(SAVED, it.encode()) }
    }

    private fun load() {
        if (planning) return
        planning = true
        plan { planned ->
            planning = false
            planned.onSuccess { session ->
                this.session = session
                val saved = restoring?.takeIf { it.sessionId == session.id }
                if (restoring != null && saved == null) Log.w(LOG_TAG, "Saved training not built again: planned anew")
                restoring = null
                val run = saved?.run?.copy(tests = session.tests) ?: TrainingRun(session.tests)
                this.run = run
                askedAt = SystemClock.elapsedRealtime() - (saved?.spent ?: 0L)
                if (saved != null) {
                    tries = saved.tries
                    tryStartedAt = saved.tryStartedAt
                } else {
                    startTry()
                }
                if (run.finished) {
                    showMessage(R.string.training_nothing)
                } else {
                    show(run, slideFrom = 0)
                    if (opens) answersArrive()
                }
                if (saved != null) {
                    page?.takeIf { it.index == run.current }?.firstWordsTyped = saved.firstWords
                    // A right answer saved on its way to the next test moves on, as it would have.
                    if (run.movesOn) root?.postDelayed(moveOn, RIGHT_PAUSE_MS)
                }
            }.onFailure { error ->
                Log.w(LOG_TAG, "Training not planned", error)
                showMessage(R.string.training_not_planned)
            }
        }
    }

    override fun opened() {
        if (page == null) opens = true else answersArrive()
    }

    /** The test in sight is read before it is answered: its answers arrive a moment after it. */
    private fun answersArrive() {
        opens = false
        val page = page ?: return
        if (run?.pickedRight != true) Entrance.inTurn(page.answering(), clock, theme(), Motion.ANSWERS_AFTER_MS)
    }

    private fun showMessage(text: Int) {
        message?.apply {
            setText(text)
            visibility = View.VISIBLE
        }
    }

    /**
     * Shows the test [run] stands at, sliding it in from the right when [slideFrom] is 1, from the
     * left when it is -1, else in place.
     */
    private fun show(run: TrainingRun, slideFrom: Int) {
        val stage = stage ?: return
        val theme = builtTheme ?: return
        val test = run.tests.getOrNull(run.shown) ?: return
        swipe.snapTo(0f)
        dropPeek()
        progress?.show(run.current, run.tests.size, run.looking)
        scheduleStepBack(run)
        val old = page
        if (old != null && old.index == run.shown && old.test === test) return old.render(run)

        val next = TestPage(stage.context, theme, test, run.shown, lookingBack = run.looking != null)
        next.render(run)
        leaving?.let(stage::removeView)
        leaving = null
        page = next
        stage.addView(next, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        if (!next.typing) hideKeyboard()
        if (old == null || slideFrom == 0 || stage.width == 0) {
            old?.let(stage::removeView)
            slide.snapTo(1f)
        } else {
            leaving = old
            this.slideFrom = slideFrom
            slide.snapTo(0f)
            slide.animateTo(1f, Motion.MOVE) {
                leaving?.let(stage::removeView)
                leaving = null
            }
        }
    }

    private fun applySlide() {
        val width = stage?.width ?: return
        val t = slide.value
        page?.translationX = slideFrom * (1f - t) * width
        leaving?.translationX = -slideFrom * t * width
    }

    /**
     * Feeds [event] on the [stage] to the sideways drag, when the touch began where it may drag:
     * nothing settling, no right answer on its way, and not on the row of words, which scrolls
     * sideways itself. Returns whether the drag still wants the touch.
     */
    private fun swipeTouch(event: MotionEvent, stage: View): Boolean {
        val gesture = swipeGesture ?: return false
        if (event.actionMasked == MotionEvent.ACTION_DOWN) {
            val run = run
            swipeTouch = run != null && !run.finished && !run.movesOn && !slide.isAnimating &&
                page?.scrollsSideways(event.rawX, event.rawY) != true
        }
        if (!swipeTouch) return false
        return gesture.onTouchEvent(event, stage)
    }

    /** The test beside the one in sight on [side], -1 before and 1 after, if it can be shown from here. */
    private fun besideShown(run: TrainingRun, side: Int): Int? =
        (run.shown + side).takeIf { side != 0 && run.lookAt(it) != run }

    /**
     * Places the test in sight where the drag has moved it, and the one it uncovers beside it,
     * built on its first frame in sight. With none on that side, the test moves a third as far.
     */
    private fun applySwipe() {
        val stage = stage ?: return
        val page = page ?: return
        val run = run ?: return
        val theme = builtTheme ?: return
        val moved = swipe.value
        val side = -sign(moved).toInt()
        if (side != peekSide) dropPeek()
        val beside = besideShown(run, side)
        if (peek == null && beside != null) {
            val test = run.tests[beside]
            peek = TestPage(stage.context, theme, test, beside, lookingBack = beside != run.current).also {
                it.render(run)
                stage.addView(it, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
            }
            peekSide = side
        }
        val shownAt = if (peek == null) moved / RESISTANCE else moved
        page.translationX = shownAt
        peek?.translationX = shownAt + peekSide * stage.width
    }

    /** Removes the test a drag uncovered, if any. */
    private fun dropPeek() {
        peek?.let { stage?.removeView(it) }
        peek = null
        peekSide = 0
    }

    /**
     * Ends a sideways drag let go at [velocity]: past half the way, or flicked there, the test
     * uncovered settles in sight; else the one in sight settles back.
     */
    private fun releaseSwipe(velocity: Float) {
        val width = stage?.width?.toFloat() ?: return
        val moved = swipe.value
        val peek = peek
        val run = run
        val next = peek?.let { run?.lookAt(it.index) }
        if (peek == null || run == null || next == null || next == run || !swipeSettlesBeside(moved, velocity, width)) {
            swipe.animateTo(0f, Motion.MOVE, velocity) { dropPeek() }
            return
        }
        this.run = next
        progress?.show(next.current, next.tests.size, next.looking)
        scheduleStepBack(next)
        leaving?.let { stage?.removeView(it) }
        leaving = page
        page = peek
        this.peek = null
        slideFrom = peekSide
        peekSide = 0
        swipe.snapTo(0f)
        peek.render(next)
        if (peek.typing) peek.openField() else hideKeyboard()
        slide.snapTo(abs(moved) / width)
        slide.animateTo(1f, Motion.MOVE, -slideFrom * velocity / width) {
            leaving?.let { stage?.removeView(it) }
            leaving = null
        }
    }

    private fun pick(answer: Answer) = run?.let { settle(it.pick(answer)) }

    private fun keyIn(text: String) = run?.let { settle(it.keyIn(text)) }

    /** How long the test being asked has been asked, in milliseconds. */
    private fun spent(): Long = SystemClock.elapsedRealtime() - askedAt

    /** Renders the test again when its time offers the level below, if it has not yet. */
    private fun scheduleStepBack(run: TrainingRun) {
        val root = root ?: return
        root.removeCallbacks(stepBackDue)
        val after = run.test?.level?.let(TrainingRun::timeToStepBack) ?: return
        val left = after - spent()
        if (left > 0) root.postDelayed(stepBackDue, left)
    }

    private fun check() = run?.let { settle(it.check()) }

    /** Moves the session on to [picked], after an answer or a change to what is typed. */
    private fun settle(picked: TrainingRun) {
        val run = run ?: return
        if (picked == run) return
        this.run = picked
        if (run.picked == null && picked.picked != null) endTry()
        if (picked.pickedRight) recordDone(picked)
        page?.render(picked)
        if (picked.pickedRight) {
            page?.performHapticFeedback(
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.VIRTUAL_KEY,
            )
        }
        if (picked.movesOn) {
            root?.postDelayed(moveOn, RIGHT_PAUSE_MS)
        } else if (picked.pickedWrong || picked.waits) {
            // The keyboard stays through a right answer's pause, as the next test may want it too.
            hideKeyboard()
        }
    }

    private fun hideKeyboard() {
        val root = root ?: return
        root.context.getSystemService(InputMethodManager::class.java)?.hideSoftInputFromWindow(root.windowToken, 0)
    }

    /** Moves on after an answer: to the next test, a missed one moved later, the same one again, or the end. */
    private fun advance() {
        val run = run ?: return
        val next = run.next(tries, spent())
        if (next == run) return
        this.run = next
        // The last test left, missed, is the same test asked again: its tries and time go on.
        val another = next.current != run.current || run.current < run.tests.lastIndex
        if (another) {
            // A test coming back takes up the tries and time it had before it was moved later.
            val back = next.waiting[next.current]
            askedAt = SystemClock.elapsedRealtime() - (back?.spent ?: 0L)
            tries = back?.tries.orEmpty()
        }
        startTry()
        if (next.finished) {
            end()
            session?.let { finished(it.id) }
        } else {
            show(next, slideFrom = if (another) 1 else 0)
        }
    }

    /** Looks back at the done test [index], or comes back to the one being asked when [index] is it. */
    private fun lookAt(index: Int) {
        val run = run ?: return
        val next = run.lookAt(index)
        if (next == run) return
        this.run = next
        show(next, slideFrom = if (next.shown < run.shown) -1 else 1)
    }

    private fun askToLeave() = open { context, theme ->
        LeaveSheet(context, theme, clock) {
            end()
            leave()
        }
    }

    private fun startTry() {
        tryStartedAt = System.currentTimeMillis()
    }

    private fun endTry() {
        tries = tries + TestTry(tryStartedAt, System.currentTimeMillis())
    }

    /** Stores the test [run] has just answered right, with the errors made on the way. */
    private fun recordDone(run: TrainingRun) {
        val session = session ?: return
        val test = run.test ?: return
        store(TrainingResults.Done(TestRecord.of(RecordId.random(), session.id, test, run.wrongs, tries)))
    }

    /** Stores the session's end once, with the passages of the tests done in it. */
    private fun end() {
        val run = run ?: return
        if (ended) return
        ended = true
        if (run.trained.isNotEmpty()) store(TrainingResults.Ended(run.trained))
    }

    /**
     * Steps the passage of the test being asked back to [level]: the test goes into the history
     * with the step, the passage is asked there from now on, its later tests in the session too,
     * and a new test at it slides in.
     */
    private fun stepBackTo(level: PassageLevel) {
        val run = run ?: return
        val test = run.test ?: return
        val session = session ?: return
        val passage = SessionLevels.stepBack(test.standing.passage, level)
        val replaced = run.replace(session.steppedBack(passage))
        if (replaced == run) return
        val stepped = replaced.tests.indices.filter { it > replaced.current && replaced.tests[it].planned.passageId == passage.id }.toSet()
        val next = replaced.copy(
            tests = replaced.tests.mapIndexed { i, later -> if (i in stepped) session.steppedBack(passage) else later },
            // A later test stepped back is a new one: a missed one waiting there no longer comes back.
            waiting = replaced.waiting - stepped,
        )
        if (run.picked == null) endTry()
        store(TrainingResults.SteppedBack(TestRecord.of(RecordId.random(), session.id, test, run.wrongs, tries, steppedBack = true), passage))
        this.run = next
        askedAt = SystemClock.elapsedRealtime()
        tries = emptyList()
        startTry()
        show(next, slideFrom = 1)
    }

    private fun showLevels(test: AskedTest) = open { context, theme ->
        LevelSheet(context, theme, clock, test, LevelSheet.pickable(test, session?.developerMode == true), ::askAt)
    }

    /** Asks the test being asked again as a new test at [level], sliding it in from the right. */
    private fun askAt(level: PassageLevel) {
        val run = run ?: return
        val test = run.test ?: return
        val session = session ?: return
        val next = run.replace(session.again(test, level))
        if (next == run) return
        this.run = next
        askedAt = SystemClock.elapsedRealtime()
        tries = emptyList()
        startTry()
        show(next, slideFrom = 1)
    }

    private fun pickPlace(place: AskedTest.Place) =
        open { context, theme -> AddressSheet(context, theme, clock, place, interfaceLanguage) { pick(Answer.At(it)) } }

    /** Opens the sheet [make] builds, unless one is open already. */
    private fun open(make: (Context, Theme) -> Sheet) {
        val root = root ?: return
        val theme = builtTheme ?: return
        if (sheet?.isOpen == true) return
        hideKeyboard()
        sheet = make(root.context, theme).also { it.showIn(root) }
    }

    private val Sheet.isOpen: Boolean
        get() = isAttachedToWindow && !isClosing

    /**
     * One test: the question, the prompt in a card, then the answers, the calm line and Continue.
     * Scripture is set in its own style wherever it stands: in the card, or in the answers when
     * they are passages' text and the card holds the address. A test answered by an address has
     * one button to pick it instead of answers; a test answered by first words has the address
     * large on top and a field at the bottom, right above the keyboard, with the passages found
     * rising over it, the typed part in bold amber. Once answered, the right answer shows where the
     * answers would, and a wrong one stands crossed out under it. A done test [lookingBack] at shows
     * its right answer and a button back to the test being asked, and nothing in it can be picked.
     * Once it is done, the whole text of its passage stands above the answers, whatever part was asked
     * (see [WholeText]), the rest of it quiet beside that part; a long text scrolls there.
     * A test answered by typing the passage has its address large on top, unless the address is
     * asked after the text, and the field under it, the row of words to take at the bottom; a
     * wrong word taken shows the text up to it in the card, the right word ringed.
     */
    private inner class TestPage(
        context: Context,
        theme: Theme,
        val test: AskedTest,
        val index: Int,
        private val lookingBack: Boolean,
    ) : LinearLayout(context) {
        private val options: List<AnswerOption>
        private val place = test.place
        private val firstWords = test.firstWords
        private val scriptureAnswers = test.choosesText || firstWords != null
        private val answerStyle = if (scriptureAnswers) TextStyle.SCRIPTURE_CARD else TextStyle.BUTTON
        private val answerGravity = if (firstWords != null) Gravity.START or Gravity.CENTER_VERTICAL else Gravity.CENTER
        private val typedMark = theme.palette.accent
        private val pickPlace = Button(context, theme, clock).apply {
            setText(R.string.training_pick_address)
            setOnClickListener { place?.let(::pickPlace) }
        }
        /** The answers to choose from in their scroll, and the most they may take, set while measuring. */
        private var answers: ScrollView? = null
        private var answersCap = Int.MAX_VALUE

        /** The room the prompt takes above the answers. */
        private var promptRoom: View? = null

        private val wrongPick = AnswerOption(context, theme, clock, "", answerStyle, answerGravity).apply { isEnabled = false }
        private val pageTheme = theme

        private val gaps = test.gaps
        private val passageTyping = test.typing
        private val caption = Label(context, theme, TextStyle.CAPTION, theme.palette.textSecond)
        private val promptText = Label(context, theme, if (test.choosesText) TextStyle.HEADING else TextStyle.SCRIPTURE)
        private val promptScroll = ScrollView(context).apply { isVerticalScrollBarEnabled = false }

        /** Under an address that asks for the text: the whole text in a card, once the test is done. */
        private val textUnderAddress: Label? = if (scriptureAnswers) Label(context, theme, TextStyle.SCRIPTURE) else null
        private val underAddress: Card? = textUnderAddress?.let { label ->
            Card(context, theme).apply {
                addView(label)
                visibility = View.GONE
            }
        }

        private var wholeShown = false

        /** The label that shows the whole text once the test is done. */
        private val wholeLabel: Label
            get() = textUnderAddress ?: promptText

        /** The bank's words, in its order: chips that put their word into the next gap. */
        private val bank: List<Pair<Int, Chip>> = gaps?.missing.orEmpty().map { word ->
            word to Chip(context, theme, clock).apply {
                theme.style(this, TextStyle.SCRIPTURE_CARD)
                text = gaps?.text(word)
                setOnClickListener { putBack(this, word) }
            }
        }
        private val bankScroll = object : ScrollView(context) {
            override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
                // The bank keeps to its share of the screen, so the text above it stays in sight however many words are missing.
                val cap = (resources.displayMetrics.heightPixels * BANK_SHARE).toInt()
                val most = if (MeasureSpec.getMode(heightMeasureSpec) == MeasureSpec.UNSPECIFIED) cap else minOf(cap, MeasureSpec.getSize(heightMeasureSpec))
                super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(most, MeasureSpec.AT_MOST))
            }
        }.apply {
            isVerticalScrollBarEnabled = false
            val flow = ChipFlow(context, theme.dp(Metrics.SPACE_S), clock)
            bank.forEach { (_, chip) -> flow.addView(chip) }
            addView(flow)
        }

        /** The gap whose word is flying into it, held empty until it lands; null while none is. */
        private var landing: Int? = null
        private var flying: Label? = null
        private var flightFrom = PointF()
        private var flightTo = PointF()
        private val flight = AnimatedValue(clock, 1f, threshold = 0.001f) { applyFlight() }

        /** The passages found by the words typed, in the order they rise; empty while none is. */
        private var found: List<FirstWords.Found> = emptyList()
        private val foundOptions: List<AnswerOption> = if (firstWords == null) emptyList() else List(FirstWords.SHOWN) { i ->
            AnswerOption(context, theme, clock, "", answerStyle, answerGravity).apply {
                visibility = View.GONE
                setOnClickListener { found.getOrNull(i)?.let(::pickFound) }
            }
        }
        private val wordsField: Input? = firstWords?.let {
            Input(context, theme).apply {
                setHint(R.string.training_first_words)
                imeOptions = EditorInfo.IME_ACTION_DONE
                addTextChangedListener(object : TextWatcher {
                    override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                    override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
                    override fun afterTextChanged(s: Editable?) = showFound(s?.toString().orEmpty())
                })
            }
        }
        private var settingText = false
        private var wasTyping = false
        private val typingField: TypingField? = passageTyping?.let {
            TypingField(context, theme) { if (it.checked) check() else rowWords.firstOrNull()?.let(::take) }.apply {
                setHint(R.string.training_start_typing)
                gravity = Gravity.TOP or Gravity.START
                addTextChangedListener(object : TextWatcher {
                    override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                    override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
                    override fun afterTextChanged(s: Editable?) {
                        if (!settingText) keyIn(s?.toString().orEmpty())
                    }
                })
            }
        }
        private val surroundingBefore = passageTyping?.before?.let { surrounding(it, before = true) }

        /** The sentences after the part: under the field while it is typed, then right under the card. */
        private val surroundingAfter = passageTyping?.after?.let { surrounding(it, before = false) }
        private val cardAfter = passageTyping?.after?.let { surrounding(it, before = false) }

        /** The card the typed text settles into once the field closes; null for a test not typed. */
        private var typedCard: Card? = null

        /** The field's height the card settles from, and how far its text stood from the card's. */
        private var settleHeight = 0
        private var settleShift = PointF()
        private val settle = AnimatedValue(clock, 1f, threshold = 0.001f) { applySettle() }
        private val notFit = Label(context, theme, TextStyle.CAPTION, theme.palette.textSecond).apply {
            setText(R.string.training_not_fit)
            visibility = View.GONE
        }

        /** The calm line after text was put in at once: only what is typed counts. */
        private val typedOnly = Label(context, theme, TextStyle.CAPTION, theme.palette.textSecond).apply {
            setText(R.string.training_typed_only)
            visibility = View.GONE
        }

        /** Level 5's check of the typed text, and the line naming the next letter after one that misses. */
        private val checkText = Button(context, theme, clock).apply {
            setText(R.string.training_check_text)
            visibility = View.GONE
            setOnClickListener { check() }
        }
        private val hintLine = Label(context, theme, TextStyle.CAPTION, theme.palette.textSecond).apply { visibility = View.GONE }

        /** The words the row offers to take, in its order. */
        private var rowWords: List<String> = emptyList()
        private val rowLine = LinearLayout(context).apply { orientation = HORIZONTAL }
        private val rowScroll = HorizontalScrollView(context).apply {
            isHorizontalScrollBarEnabled = false
            visibility = View.GONE
            addView(rowLine)
        }
        /** The calm line under a wrong answer refused for text put in at once; any other wrong answer is said by its marks alone. */
        private val line = Label(context, theme, TextStyle.BODY, theme.palette.textSecond).apply {
            gravity = Gravity.CENTER
            setText(R.string.training_typed_only)
        }
        private val stepBack = TextLink(context, theme, clock).apply {
            gravity = Gravity.CENTER
            val room = theme.dp(TextLink.ROOM)
            setPadding(room, room, room, room)
            visibility = View.GONE
        }
        private val next = Button(context, theme, clock).apply {
            if (lookingBack) {
                setText(R.string.training_back_to_test)
                setOnClickListener { this@TrainingScreen.run?.let { lookAt(it.current) } }
            } else {
                setText(R.string.training_continue)
                setOnClickListener { advance() }
            }
        }

        /** The first words typed in the field of a test answered by them; empty for any other test. */
        var firstWordsTyped: String
            get() = wordsField?.text?.toString().orEmpty()
            set(value) {
                wordsField?.apply {
                    setText(value)
                    setSelection(value.length)
                }
            }

        /** How many of the page's parts, from the top, ask the test; the rest answer it. */
        private var asked = 0

        /** The parts in sight that answer the test, below the ones that ask it, from the top. */
        fun answering(): List<View> = (asked until childCount).map(::getChildAt).filter { it.visibility == View.VISIBLE }

        /** Whether the field is open for typing: the keyboard belongs to this page. */
        val typing: Boolean
            get() = wordsField?.visibility == View.VISIBLE || typingField?.visibility == View.VISIBLE

        init {
            orientation = VERTICAL
            val edge = theme.dp(Metrics.SCREEN_EDGE)
            setPadding(edge, 0, edge, 0)

            val levelChip = Chip(context, theme, clock).apply {
                theme.style(this, TextStyle.OVERLINE, theme.palette.accent)
                background = theme.gradientOutline(Metrics.CORNER_PILL)
                minHeight = 0
                setPadding(theme.dp(Metrics.SPACE_M), theme.dp(CHIP_PADDING), theme.dp(Metrics.SPACE_M), theme.dp(CHIP_PADDING))
                text = context.getString(R.string.training_level_chip, test.level.number)
                contentDescription = context.getString(R.string.training_level_change, test.level.number)
                // After a right answer the next test is on its way in: the levels of this one are no longer asked.
                setOnClickListener { if (this@TrainingScreen.run?.pickedRight != true) showLevels(test) }
                // A done test is not asked again from here: its place stays, so the page lines up with the others.
                if (lookingBack) visibility = View.INVISIBLE
            }
            // The credit takes the room beside the chip and is no taller, so every test lines up; the largest letters wrap it.
            addView(LinearLayout(context).apply {
                orientation = HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                addView(levelChip, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))
                addView(View(context), LayoutParams(0, 0, 1f))
                if (test.showsEsv) {
                    addView(esvCreditLink(context, theme, clock).apply {
                        setPadding(theme.dp(Metrics.SPACE_M), theme.dp(CHIP_PADDING), 0, theme.dp(CHIP_PADDING))
                        gravity = Gravity.END
                    }, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))
                }
            }, below(Metrics.SPACE_M))
            caption.setText(
                when {
                    passageTyping != null && place == null -> R.string.training_type_passage
                    passageTyping != null -> R.string.training_finish_passage
                    firstWords != null -> R.string.training_how_it_begins
                    test.choosesText -> R.string.training_which_text
                    else -> R.string.training_where_written
                },
            )
            addView(caption, below(Metrics.SPACE_XL))
            if (typingField != null) {
                addView(typingRoom(typingField), LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f).apply { topMargin = theme.dp(Metrics.SPACE_S) })
            } else {
                addRoom()
            }
            asked = childCount
            addView(line, below(Metrics.SPACE_L))
            val choosing = test.choosing
            options = test.options.mapIndexed { i, text ->
                AnswerOption(context, theme, clock, text, answerStyle, answerGravity).apply { if (choosing) setOnClickListener { pick(Answer.Option(i)) } }
            }
            if (options.isEmpty()) {
                if (!choosing) addView(wrongPick, below(Metrics.SPACE_S))
            } else {
                val answers = LinearLayout(context).apply { orientation = VERTICAL }
                options.forEachIndexed { i, option -> answers.addView(option, below(if (i == 0) 0 else Metrics.SPACE_S)) }
                if (!choosing) answers.addView(wrongPick, below(Metrics.SPACE_S))
                addView(answersScroll(answers), below(Metrics.SPACE_M))
            }
            if (gaps != null) addView(bankScroll, below(Metrics.SPACE_M))
            if (place != null) addView(pickPlace, below(Metrics.SPACE_M))
            wordsField?.let { addView(it, below(Metrics.SPACE_L)) }
            if (typingField != null) addView(rowScroll, below(Metrics.SPACE_M))
            if (passageTyping?.checked == true) addView(checkText, below(Metrics.SPACE_M))
            addView(next, below(Metrics.SPACE_L))
            addView(stepBack, below(0))
        }

        /**
         * The answers to choose from, scrolling within their share of the screen when they are
         * many or long on a short screen, so the prompt above them keeps at least [PROMPT_LEAST] dp.
         */
        private fun answersScroll(answers: View) = object : ScrollView(context) {
            override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
                val cap = minOf((resources.displayMetrics.heightPixels * ANSWERS_SHARE).toInt(), answersCap)
                val most = if (MeasureSpec.getMode(heightMeasureSpec) == MeasureSpec.UNSPECIFIED) cap else minOf(cap, MeasureSpec.getSize(heightMeasureSpec))
                super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(most, MeasureSpec.AT_MOST))
            }
        }.apply {
            isVerticalScrollBarEnabled = false
            addView(answers)
            this@TestPage.answers = this
        }

        override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
            // The answers are measured before the prompt's room, which takes what is left: when
            // that is under its least, the answers give up the difference and scroll.
            val scroll = answers
            val room = promptRoom
            answersCap = Int.MAX_VALUE
            scroll?.forceLayout()
            super.onMeasure(widthMeasureSpec, heightMeasureSpec)
            if (scroll == null || room == null) return
            val lacking = pageTheme.dp(PROMPT_LEAST) - room.measuredHeight
            if (lacking <= 0 || scroll.measuredHeight == 0) return
            answersCap = maxOf(0, scroll.measuredHeight - lacking)
            scroll.forceLayout()
            room.forceLayout()
            super.onMeasure(widthMeasureSpec, heightMeasureSpec)
        }

        /** Scrolls the answers so [option] is in sight, after the next layout. */
        private fun bringIntoSight(option: View) {
            option.post { option.requestRectangleOnScreen(Rect(0, 0, option.width, option.height), false) }
        }

        private fun below(gap: Int, height: Int = LayoutParams.WRAP_CONTENT) =
            LayoutParams(LayoutParams.MATCH_PARENT, height).apply { topMargin = pageTheme.dp(gap) }

        /** The prompt in a card, or the address large, with the passages found by first words rising over it. */
        private fun addRoom() {
            val prompt = LinearLayout(context).apply { orientation = VERTICAL }
            if (firstWords != null) {
                prompt.addView(Label(context, pageTheme, TextStyle.ADDRESS_LARGE).apply { text = test.prompt })
            } else {
                promptText.text = test.prompt
                prompt.addView(Card(context, pageTheme).apply { addView(promptText) })
            }
            underAddress?.let { prompt.addView(it, below(Metrics.SPACE_M)) }
            promptScroll.addView(prompt)
            // The passages found rise into the room under the address and scroll there when it is short, so the field stays in sight.
            val room = FrameLayout(context).apply {
                addView(promptScroll, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
                if (foundOptions.isNotEmpty()) {
                    val column = LinearLayout(context).apply { orientation = VERTICAL }
                    foundOptions.forEachIndexed { i, option -> column.addView(option, below(if (i == 0) 0 else Metrics.SPACE_S)) }
                    val foundScroll = ScrollView(context).apply {
                        isVerticalScrollBarEnabled = false
                        setBackgroundColor(pageTheme.palette.background)
                        addView(column)
                    }
                    addView(foundScroll, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM))
                }
            }
            addView(room, LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f).apply { topMargin = pageTheme.dp(Metrics.SPACE_S) })
            promptRoom = room
        }

        /**
         * The address large, when the test gives it, over the [field] the passage is typed into,
         * and the card the typed text shows in once the field is closed; the field and the card
         * take the room left, between the sentences around a part of a longer passage.
         */
        private fun typingRoom(field: TypingField): View = LinearLayout(context).apply {
            orientation = VERTICAL
            if (place == null) addView(Label(context, pageTheme, TextStyle.ADDRESS_LARGE).apply { text = test.prompt })
            surroundingBefore?.let { addView(it, below(Metrics.SPACE_M)) }
            val card = Card(context, pageTheme).apply { addView(promptText) }
            typedCard = card
            promptScroll.addView(LinearLayout(context).apply {
                orientation = VERTICAL
                addView(card)
                cardAfter?.let { addView(it, below(Metrics.SPACE_S)) }
            })
            val rest = { LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f).apply { topMargin = pageTheme.dp(Metrics.SPACE_M) } }
            addView(promptScroll, rest())
            addView(field, rest())
            surroundingAfter?.let { addView(it, below(Metrics.SPACE_S)) }
            addView(notFit, below(Metrics.SPACE_S))
            addView(typedOnly, below(Metrics.SPACE_S))
            addView(hintLine, below(Metrics.SPACE_S))
        }

        /**
         * Marks the answers for the answer [run] holds, if any, and offers the level below when it
         * does. A test looked back at shows its right answer.
         */
        fun render(run: TrainingRun) {
            val shown = if (lookingBack) null else run.picked
            val wrong = shown != null && !test.isRight(shown)
            // A wrong word is shown in its gap and the bank: the address is not answered yet.
            val wrongWord = shown as? Answer.Word
            gaps?.let { renderGaps(it, run, wrongWord) }
            if (test.choosing) {
                val shownPick = if (lookingBack) test.right else (shown as? Answer.Option)?.index
                options.forEachIndexed { i, option ->
                    option.show(markOf(i, shownPick, test.right))
                    option.isEnabled = shownPick == null
                }
                // On a short screen the answers scroll: the right one is brought into sight once marked.
                if (shownPick != null) options.getOrNull(test.right)?.let(::bringIntoSight)
            } else {
                // A wrong word, put in a gap or taken while typing, is shown before the address is asked.
                val answered = (shown != null && !(wrong && shown.fills)) || lookingBack
                options.forEach { option ->
                    option.isEnabled = false
                    option.show(if (shown != null && !wrong) Mark.PICKED_RIGHT else Mark.SHOWN_RIGHT)
                    option.visibility = if (answered) View.VISIBLE else View.GONE
                }
                val wrongAnswer = wrong && wrongWord == null
                if (wrongAnswer) wrongPick.text = wrongText(shown)
                wrongPick.show(Mark.PICKED_WRONG)
                // A text that stops short of its wrong word has no word to cross out.
                wrongPick.visibility = if (wrongAnswer && wrongPick.text.isNotEmpty()) View.VISIBLE else View.GONE
                pickPlace.visibility = if (answered || run.filling) View.GONE else View.VISIBLE
                wordsField?.let { field ->
                    field.visibility = if (answered) View.GONE else View.VISIBLE
                    if (answered) showFound("") else openKeyboard(field)
                }
                passageTyping?.let { typing ->
                    val wrongAt = when {
                        !wrong -> null
                        shown is Answer.Taken -> typing.at(shown.typed)
                        shown is Answer.Pasted -> typing.at(shown.typed)
                        shown is Answer.Typed -> typing.wrongWord(shown.text).index
                        else -> null
                    }
                    renderTyping(typing, run, wrongAt, answered)
                }
            }
            line.visibility = if (wrong && shown is Answer.Pasted) View.VISIBLE else View.GONE
            next.visibility = if (wrong || lookingBack || run.waits) View.VISIBLE else View.GONE
            val lower = if (lookingBack) null else run.stepBack(spent())
            stepBack.visibility = if (lower == null) View.GONE else View.VISIBLE
            if (lower != null) {
                stepBack.text = context.getString(R.string.training_step_back, lower.number)
                stepBack.setOnClickListener { stepBackTo(lower) }
            }
            if (run.isDone(index)) showWhole()
        }

        /** Shows the passage's whole text, the part that was asked in sight and the rest quiet around it. */
        private fun showWhole() {
            val whole = test.whole
            val label = wholeLabel
            val text = SpannableString(whole.text)
            for ((from, until) in listOf(0 to whole.askedFrom, whole.askedUntil to text.length)) {
                if (from < until) text.setSpan(ForegroundColorSpan(pageTheme.palette.textSecond), from, until, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
            label.text = text
            underAddress?.visibility = View.VISIBLE
            // The sentences around a typed part stand in the whole text now.
            listOf(surroundingBefore, surroundingAfter, cardAfter).forEach { it?.visibility = View.GONE }
            // Once: shown again, the text stays where the person has scrolled it.
            if (!wholeShown) bringIntoSight(whole.askedFrom, label)
            wholeShown = true
        }

        /**
         * Shows [gaps] as [run] has filled them, all of them on a test looked back at; a [wrongWord]
         * rings the right word in its gap and crosses out its chip. The bank stays while gaps are
         * left; the caption asks for the address once they are filled.
         */
        private fun renderGaps(gaps: Gaps, run: TrainingRun, wrongWord: Answer.Word?) {
            val filling = !lookingBack && run.filling
            val filled = if (lookingBack) gaps.count else run.putBack.size
            val shown = GapText.of(gaps, filled, pageTheme, ringed = wrongWord?.gap, landing = landing)
            promptText.text = shown.text
            caption.setText(if (!filling) R.string.training_where_written else if (test.inOrder) R.string.training_put_in_order else R.string.training_put_back)
            bankScroll.visibility = if (filling) View.VISIBLE else View.GONE
            for ((word, chip) in bank) {
                val crossed = wrongWord?.word == word
                chip.visibility = if (word in run.putBack && !lookingBack) View.GONE else View.VISIBLE
                chip.isEnabled = wrongWord == null
                chip.setTextColor(if (crossed) pageTheme.palette.textSecond else pageTheme.palette.text)
                chip.paintFlags = if (crossed) chip.paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
                else chip.paintFlags and Paint.STRIKE_THRU_TEXT_FLAG.inv()
            }
            // A word on its way in aims at where its gap stands now: the text scrolls once it has landed.
            if (filling && landing == null) shown.next?.let(::bringIntoSight)
        }

        /**
         * Shows [typing] as [run] has typed it: the field open while the text is typed, the
         * letters that do not fit quiet with a line saying so, and the row of words to take; at
         * level 5 the Check instead, and the next letter after a check that misses. The card holds
         * the text once it is typed, or up to the word at [wrongAt] of a wrong answer, that word
         * ringed.
         */
        private fun renderTyping(typing: Typing, run: TrainingRun, wrongAt: Int?, answered: Boolean) {
            val field = typingField ?: return
            val typingNow = !lookingBack && !answered && wrongAt == null && run.filling
            // The field closing on this page: the text settles from where it was typed into the card.
            val settleFrom = if (wasTyping && !typingNow && field.isShown) {
                PointF(positionOf(field).x + field.totalPaddingLeft, positionOf(field).y + field.totalPaddingTop) to field.height
            } else {
                null
            }
            field.visibility = if (typingNow) View.VISIBLE else View.GONE
            surroundingAfter?.visibility = field.visibility
            // A text cut at a wrong word does not go on into the sentences after the part.
            cardAfter?.visibility = if (wrongAt == null) View.VISIBLE else View.GONE
            promptScroll.visibility = if (typingNow) View.GONE else View.VISIBLE
            if (place != null && !typingNow && wrongAt == null) caption.setText(R.string.training_where_written)
            checkText.visibility = if (typingNow && typing.checked) View.VISIBLE else View.GONE
            if (wrongAt != null) {
                val index = wrongAt
                val right = typing.words.getOrNull(index).orEmpty()
                promptText.text = SpannableStringBuilder(typing.words.take(index).joinToString(" ")).apply {
                    if (isNotEmpty()) append(' ')
                    val start = length
                    append(right)
                    setSpan(RingSpan(pageTheme), start, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
            } else {
                promptText.text = typing.text
            }
            if (!typingNow) {
                settleFrom?.let { (textAt, height) -> settleInto(textAt, height) }
                notFit.visibility = View.GONE
                typedOnly.visibility = View.GONE
                hintLine.visibility = View.GONE
                showRow(emptyList())
                // The address is asked next: the keyboard makes room for its button.
                if (wasTyping && place != null && !answered && wrongAt == null) hideKeyboard()
                wasTyping = false
                return
            }
            settle.snapTo(1f)
            val text = run.typedText
            if (field.text?.toString() != text) {
                settingText = true
                field.setText(text)
                field.setSelection(text.length)
                settingText = false
            }
            // Level 5 tells nothing about the text until it is checked.
            val fitting = if (typing.checked) text.length else typing.fitting(text)
            field.showUnfit(fitting)
            notFit.visibility = if (fitting < text.length) View.VISIBLE else View.GONE
            typedOnly.visibility = if (run.warned) View.VISIBLE else View.GONE
            val hint = run.hint?.takeIf { it < text.length }
            field.showHint(hint)
            hintLine.visibility = if (hint == null) View.GONE else View.VISIBLE
            if (hint != null) hintLine.text = context.getString(R.string.training_goes_on, text[hint].toString())
            showRow(typing.row(text))
            if (!wasTyping) openKeyboard(field)
            wasTyping = true
        }

        /**
         * Starts the card at the field's [height], its text where the field's stood at [textAt], and
         * settles it on the move spring to its own size and place.
         */
        private fun settleInto(textAt: PointF, height: Int) {
            settleHeight = height
            settleShift = PointF()
            settle.snapTo(0f)
            // The card's text has its place once the card is laid out at the field's height.
            promptText.post {
                if (settle.value != 0f || settle.isAnimating) return@post
                val cardText = positionOf(promptText)
                // What was typed stands below the sentences before it, once the card shows the whole text.
                val typedLine = promptText.layout?.takeIf { run?.isDone(index) == true }
                    ?.let { it.getLineTop(it.getLineForOffset(test.whole.askedFrom)) } ?: 0
                settleShift = PointF(
                    textAt.x - cardText.x - promptText.totalPaddingLeft,
                    textAt.y - cardText.y - promptText.totalPaddingTop - typedLine,
                )
                applySettle()
                settle.animateTo(1f, Motion.MOVE)
            }
        }

        private fun applySettle() {
            val card = typedCard ?: return
            val rest = 1f - settle.value
            card.minimumHeight = (settleHeight * rest).toInt().coerceAtLeast(0)
            card.translationX = settleShift.x * rest
            card.translationY = settleShift.y * rest
        }

        /** The quiet sentences [text] around a part, none when the part starts or ends the passage. */
        private fun surrounding(text: String, before: Boolean): SurroundingText? =
            text.takeIf { it.isNotEmpty() }?.let { SurroundingText(context, pageTheme, it, before) }

        /** Offers [words] in the row above the keyboard, each a chip that takes it; none hides the row. */
        private fun showRow(words: List<String>) {
            if (words == rowWords) return
            rowWords = words
            rowLine.removeAllViews()
            words.forEach { word ->
                rowLine.addView(
                    Chip(context, pageTheme, clock).apply {
                        pageTheme.style(this, TextStyle.SCRIPTURE_CARD)
                        text = word
                        setOnClickListener { take(word) }
                    },
                    LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply { marginEnd = pageTheme.dp(Metrics.SPACE_S) },
                )
            }
            rowScroll.scrollTo(0, 0)
            rowScroll.visibility = if (words.isEmpty()) View.GONE else View.VISIBLE
        }

        /** Takes [word] from the row for the word being typed. */
        private fun take(word: String) {
            val run = this@TrainingScreen.run ?: return
            pick(Answer.Taken(run.typedText, word))
        }

        /** Scrolls [label]'s text, once it is laid out, so the character at [offset] stands in sight. */
        private fun bringIntoSight(offset: Int, label: Label = promptText) = label.post {
            val layout = label.layout ?: return@post
            val line = layout.getLineForOffset(offset)
            val top = label.top + label.totalPaddingTop + layout.getLineTop(line) + (label.parent as View).top
            val bottom = top + layout.getLineBottom(line) - layout.getLineTop(line)
            val seen = promptScroll.scrollY until promptScroll.scrollY + promptScroll.height
            if (top !in seen || bottom !in seen) promptScroll.smoothScrollTo(0, top - promptScroll.height / 3)
        }

        /**
         * Puts the bank's [word] into the next gap. A right word flies there from its [chip], its
         * gap held empty until it lands; a wrong one stays and is crossed out.
         */
        private fun putBack(chip: Chip, word: Int) {
            val run = this@TrainingScreen.run ?: return
            val gaps = gaps ?: return
            land()
            val answer = Answer.Word(run.putBack.size, word)
            val goesIn = run.pick(answer).putBack.size > run.putBack.size
            val from = if (goesIn) positionOf(chip) else null
            if (goesIn) landing = answer.gap
            pick(answer)
            if (from != null) fly(gaps.text(gaps.order[answer.gap]), from, chip)
        }

        /** Where [view]'s top left corner stands in this page. */
        private fun positionOf(view: View): PointF {
            val page = IntArray(2).also(::getLocationInWindow)
            val at = IntArray(2).also(view::getLocationInWindow)
            return PointF((at[0] - page[0]).toFloat(), (at[1] - page[1]).toFloat())
        }

        /**
         * Flies [word] from the chip that stood at [from] into the held gap, drawn over the page,
         * on the move spring. Its text starts where the [chip]'s text stood, and lands on the
         * gap's baseline.
         */
        private fun fly(word: String, from: PointF, chip: Chip) {
            val label = Label(context, pageTheme, TextStyle.SCRIPTURE).apply { text = word }
            label.measure(MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED), MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED))
            label.layout(0, 0, label.measuredWidth, label.measuredHeight)
            flightFrom = PointF(
                from.x + (chip.width - label.measuredWidth) / 2f,
                from.y + (chip.height - label.measuredHeight) / 2f,
            )
            label.translationX = flightFrom.x
            label.translationY = flightFrom.y
            overlay.add(label)
            flying = label
            // The gap's place is known once the text is laid out with it held.
            promptText.post {
                if (flying !== label) return@post
                val target = heldGapPosition()
                if (target == null) return@post land()
                flightTo = PointF(target.x, target.y - label.baseline)
                flight.snapTo(0f)
                flight.animateTo(1f, Motion.MOVE) { land() }
            }
        }

        /** Where the held gap's start stands on its baseline, in this page; null when it is not laid out. */
        private fun heldGapPosition(): PointF? {
            val layout = promptText.layout ?: return null
            val gap = landing ?: return null
            val gaps = gaps ?: return null
            val offset = GapText.of(gaps, gap, pageTheme).next ?: return null
            val line = layout.getLineForOffset(offset)
            val text = positionOf(promptText)
            return PointF(
                text.x + promptText.totalPaddingLeft + layout.getPrimaryHorizontal(offset),
                text.y + promptText.totalPaddingTop + layout.getLineBaseline(line),
            )
        }

        private fun applyFlight() {
            val label = flying ?: return
            val t = flight.value
            label.translationX = flightFrom.x + (flightTo.x - flightFrom.x) * t
            label.translationY = flightFrom.y + (flightTo.y - flightFrom.y) * t
        }

        /** Ends a word's flight where it is: the word stands in its gap. */
        private fun land() {
            val label = flying ?: return
            flying = null
            flight.stop()
            overlay.remove(label)
            landing = null
            if (page === this) this@TrainingScreen.run?.let(::render)
        }

        override fun onDetachedFromWindow() {
            super.onDetachedFromWindow()
            flying?.let(overlay::remove)
            flying = null
            landing = null
            flight.stop()
            settle.snapTo(1f)
        }

        /** How a wrong [answer] is shown, crossed out under the right one. */
        private fun wrongText(answer: Answer?): CharSequence = when (answer) {
            is Answer.At -> place?.let { answer.address.format(it.language) }.orEmpty()
            is Answer.Found -> firstWords?.textOf(answer.passageId)?.let { FirstWords.shown(it) }.orEmpty()
            is Answer.Taken -> answer.word
            is Answer.Typed -> passageTyping?.wrongWord(answer.text)?.typed.orEmpty()
            else -> ""
        }

        /** Raises the passages that start with [typed] over the field, the typed part in bold amber. */
        private fun showFound(typed: String) {
            val words = firstWords ?: return
            found = if (typed.isEmpty()) emptyList() else words.found(typed)
            foundOptions.forEachIndexed { i, option ->
                val passage = found.getOrNull(i)
                option.visibility = if (passage == null) View.GONE else View.VISIBLE
                if (passage != null) option.text = marked(FirstWords.shown(passage.text, typed), typed.length)
            }
        }

        private fun marked(text: String, typedLength: Int): CharSequence {
            val end = minOf(typedLength, text.length)
            return SpannableString(text).apply {
                setSpan(ForegroundColorSpan(typedMark), 0, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                setSpan(StyleSpan(Typeface.BOLD), 0, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
        }

        /** Answers with the passage [passage]; the field starts empty when the test is asked again. */
        private fun pickFound(passage: FirstWords.Found) {
            wordsField?.setText("")
            pick(Answer.Found(passage.passageId))
        }

        /** Opens the keyboard for the field open on this page, if any. */
        fun openField() {
            (wordsField ?: typingField)?.takeIf { it.visibility == View.VISIBLE }?.let(::openKeyboard)
        }

        /** Whether the point at ([x], [y]) on the screen is on the row of words, which scrolls sideways. */
        fun scrollsSideways(x: Float, y: Float): Boolean {
            if (!rowScroll.isShown) return false
            val at = IntArray(2).also(rowScroll::getLocationOnScreen)
            return x >= at[0] && x < at[0] + rowScroll.width && y >= at[1] && y < at[1] + rowScroll.height
        }

        private fun openKeyboard(field: Input) {
            // The keyboard opens for a field in a window: on a page still on its way in, once it is there.
            field.post {
                if (!field.isShown || page !== this) return@post
                field.requestFocus()
                field.context.getSystemService(InputMethodManager::class.java)?.showSoftInput(field, 0)
            }
        }
    }

    companion object {
        private const val LOG_TAG = "Training"
        private const val PASSAGE_IDS = "passage_ids"
        private const val SAVED = "saved"

        /** The passages a saved session of chosen passages trains; empty for a session of a train mode. */
        fun passageIds(state: Bundle): List<String> = state.getStringArrayList(PASSAGE_IDS).orEmpty()

        /** The session saved in [state], where it stood; null when none was planned or it cannot be read. */
        fun saved(state: Bundle): SavedTraining? = state.getString(SAVED)?.let { text ->
            try {
                SavedTraining.decode(text)
            } catch (e: StoredDataException) {
                Log.w(LOG_TAG, "Saved training not read", e)
                null
            }
        }

        /** How far ahead a sideways drag's release looks along the finger's speed, in seconds. */
        private const val FLING_SECONDS = 0.25f

        /** How much less the test in sight moves under a drag toward a side with no test. */
        private const val RESISTANCE = 3f

        /**
         * Whether a sideways drag let go [moved] pixels from its start at [velocity] settles on
         * the test beside: past half the [width], or flicked past it, in the way it moved.
         */
        fun swipeSettlesBeside(moved: Float, velocity: Float, width: Float): Boolean {
            if (width <= 0f || moved == 0f) return false
            val reached = moved + velocity * FLING_SECONDS
            return sign(reached) == sign(moved) && abs(reached) >= width / 2
        }

        /** How long a right answer stays in sight before the next test comes in. */
        private const val RIGHT_PAUSE_MS = 450L

        /** Above and below the level chip's text, in dp: a slim pill that leaves the room to the test. */
        private const val CHIP_PADDING = 6

        /** The most of the screen's height the bank of missing words takes before it scrolls. */
        private const val BANK_SHARE = 0.4f

        /** The most of the screen's height the answers to choose from take before they scroll. */
        private const val ANSWERS_SHARE = 0.5f

        /** The least room, in dp, the prompt keeps above the answers to choose from: an address in its card. */
        private const val PROMPT_LEAST = 96

        /** How the answer [option] is marked when [picked] is the one chosen, or null for none, and [right] the right one. */
        fun markOf(option: Int, picked: Int?, right: Int): Mark = when {
            picked == null -> Mark.PLAIN
            picked == right -> if (option == right) Mark.PICKED_RIGHT else Mark.PLAIN
            option == right -> Mark.SHOWN_RIGHT
            option == picked -> Mark.PICKED_WRONG
            else -> Mark.QUIET
        }
    }
}
