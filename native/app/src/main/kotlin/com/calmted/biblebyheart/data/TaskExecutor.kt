package com.calmted.biblebyheart.data

import android.os.Handler
import android.os.Looper
import android.os.Process
import java.util.concurrent.Executor
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

/**
 * Runs work off the main thread and hands its result back on the main thread, so disk and
 * network never block drawing. The result arrives as a [Result]: an exception thrown by the
 * work becomes a failure instead of crashing a worker thread.
 *
 * [run] and [Task.cancel] are called on the main thread. Because the cancelled check and the
 * delivery both happen on the main thread, a task cancelled there never delivers afterwards.
 */
class TaskExecutor(
    private val background: Executor,
    private val postToMain: (Runnable) -> Unit,
) {
    fun <T> run(work: () -> T, onResult: (Result<T>) -> Unit): Task {
        val task = Task()
        background.execute {
            if (task.isCancelled) return@execute
            val result = try {
                Result.success(work())
            } catch (e: Exception) {
                Result.failure(e)
            }
            postToMain(Runnable { if (!task.isCancelled) onResult(result) })
        }
        return task
    }

    /** A handle to stop a result from being delivered, for example when its screen closes. */
    class Task internal constructor() {
        @Volatile
        var isCancelled = false
            private set

        /** Skips the work if it has not started and drops its result if it has. */
        fun cancel() {
            isCancelled = true
        }
    }

    companion object {
        /**
         * A small pool is enough: the work is short disk and network calls, and fewer threads
         * leave more of an old phone's cores for drawing.
         */
        private const val WORKER_THREADS = 3

        /** The executor the app uses: background-priority daemon workers and the main looper. */
        fun forApp(): TaskExecutor {
            val mainHandler = Handler(Looper.getMainLooper())
            val workerNumber = AtomicInteger()
            val pool = Executors.newFixedThreadPool(WORKER_THREADS) { runnable ->
                Thread(
                    {
                        Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND)
                        runnable.run()
                    },
                    "bbh-worker-${workerNumber.incrementAndGet()}",
                ).apply { isDaemon = true }
            }
            return TaskExecutor(pool) { mainHandler.post(it) }
        }
    }
}
