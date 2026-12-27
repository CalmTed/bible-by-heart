package com.calmted.biblebyheart.sync

import com.calmted.biblebyheart.account.AccountResult
import com.calmted.biblebyheart.data.News

/**
 * When the phone syncs with its account, and what the settings row shows of it ([state], told
 * through [news]). It syncs by itself only once the person agreed ([SyncChoice.ON]); one sync at a
 * time: asked while one runs, it runs once more after it, and every caller of [now] hears the end
 * of the run that included its ask.
 *
 * Used on the main thread only: [run] calls back there, with how many tests of the history are
 * still to come as they come, and stops before its next call once `goesOn`, asked on any thread, says
 * no: the person turned sync off meanwhile. [later] runs its work there after a delay. [keepSyncedAt] stores
 * the time of a sync that went to the end.
 */
class SyncDriver(
    private val run: (goesOn: () -> Boolean, onHistoryLeft: (Long) -> Unit, onEnded: (AccountResult<Boolean>) -> Unit) -> Unit,
    private val later: (delayMs: Long, work: () -> Unit) -> Unit,
    private val clock: () -> Long,
    private val keepSyncedAt: (Long) -> Unit,
) {
    val news = News()

    var state = SyncState()
        private set

    private val waiting = mutableListOf<(AccountResult<Boolean>) -> Unit>()
    private var again = false
    private var soonAsk = 0

    /** The run going on; null while none does. */
    private var current: Run? = null

    private class Run {
        @Volatile var goesOn = true
    }

    /**
     * Shows what is stored: the person's [choice] and the time of the last sync; a run going on
     * stays. A choice that agrees now, as when the app starts, syncs. A read that began before the
     * last sync ended never takes its time back; a choice forgotten at sign-out forgets it.
     */
    fun load(choice: SyncChoice?, syncedAt: Long?) {
        val agreedBefore = state.agreed
        val lastAt = if (choice == null) syncedAt else listOfNotNull(state.lastAt, syncedAt).maxOrNull()
        show(
            state.copy(
                choice = choice,
                lastAt = lastAt,
                problem = if (choice == state.choice) state.problem else null,
                detail = if (choice == state.choice) state.detail else null,
            ),
        )
        if (!agreedBefore) ask()
    }

    /** The person answered the question, or turned sync off; agreeing syncs at once, and a run going on stops when not. */
    fun choose(choice: SyncChoice) {
        if (choice != SyncChoice.ON) current?.goesOn = false
        show(state.copy(choice = choice, problem = null, detail = null))
        ask()
    }

    /** The history was removed from this phone: the next sync brings all of it, and until it has, the stats say it is coming. */
    fun historyRemoved() = show(state.copy(lastAt = null))

    /** Syncs now when the person agreed: on opening the app, the network back, after a training. */
    fun ask() {
        if (state.agreed) start(null)
    }

    /** As [ask], a few seconds after the last of several changes made one after another. */
    fun soon() {
        val mine = ++soonAsk
        later(SOON_MS) { if (mine == soonAsk) ask() }
    }

    /** Syncs now, agreed or not, and tells [onEnded] how it ended: the developer's row. */
    fun now(onEnded: (AccountResult<Boolean>) -> Unit) = start(onEnded)

    private fun start(onEnded: ((AccountResult<Boolean>) -> Unit)?) {
        if (onEnded != null) waiting += onEnded
        if (state.running) {
            again = true
            return
        }
        again = false
        val ending = waiting.toList()
        waiting.clear()
        show(state.copy(running = true, historyLeft = null))
        val mine = Run()
        current = mine
        run({ mine.goesOn }, { left -> if (state.running) show(state.copy(historyLeft = left)) }) { outcome -> ended(outcome, ending, mine.goesOn) }
    }

    private fun ended(outcome: AccountResult<Boolean>, ending: List<(AccountResult<Boolean>) -> Unit>, wentOn: Boolean) {
        current = null
        val problem = if (wentOn) SyncProblem.of(outcome) else null
        val done = outcome is AccountResult.Done
        val now = clock()
        if (done) keepSyncedAt(now)
        show(
            state.copy(
                running = false,
                historyLeft = null,
                lastAt = if (done) now else state.lastAt,
                problem = problem,
                detail = if (problem == null) null else SyncDetail.of(outcome),
            ),
        )
        ending.forEach { it(outcome) }
        if (waiting.isNotEmpty()) start(null) else if (again) ask()
    }

    private fun show(next: SyncState) {
        if (next == state) return
        state = next
        news.tell()
    }

    companion object {
        /** How long after a change a sync waits for the next one. */
        const val SOON_MS = 5_000L
    }
}
