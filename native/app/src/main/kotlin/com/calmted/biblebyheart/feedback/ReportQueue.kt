package com.calmted.biblebyheart.feedback

import android.util.Log
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Sends the reports waiting on the phone, oldest first, through [send]. A report leaves the
 * phone once the API has it, or once the API has said it never will; the first report that has
 * to wait stops the round, because the next ones would wait for the same reason (offline, or the
 * API's limit on reports).
 *
 * One round runs at a time: a round asked for while another runs is skipped, and the running
 * one also sends the reports written meanwhile, because it reads the oldest waiting report
 * afresh each time.
 */
class ReportQueue(
    private val send: (Report) -> ReportSender.Outcome,
    private val log: (String) -> Unit = { Log.w(LOG_TAG, it) },
) {
    private val running = AtomicBoolean(false)

    /**
     * Sends the [oldest] waiting report and [remove]s it by id, until none waits or one has to
     * wait. Blocks: run it on the task executor. Returns how many reports the API took.
     */
    fun sendWaiting(oldest: () -> Report?, remove: (String) -> Unit): Int {
        if (!running.compareAndSet(false, true)) return 0
        try {
            var taken = 0
            val tried = mutableSetOf<String>()
            while (true) {
                val report = oldest() ?: break
                // A report that is still there after it was removed would be sent forever.
                check(tried.add(report.id)) { "report ${report.id} is still waiting after it was removed" }
                when (send(report)) {
                    ReportSender.Outcome.TAKEN -> taken++
                    // Named by id and screen only: what the person wrote stays out of the log.
                    ReportSender.Outcome.REFUSED -> log("Report ${report.id} from ${report.screen} refused by the API, dropped")
                    ReportSender.Outcome.LATER -> break
                }
                remove(report.id)
            }
            return taken
        } finally {
            running.set(false)
        }
    }

    private companion object {
        const val LOG_TAG = "ReportQueue"
    }
}
