package com.calmted.biblebyheart.data

import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class TaskExecutorTest {
    /** Stands in for the main looper: posted runnables wait here until the test runs them. */
    private val mainQueue = LinkedBlockingQueue<Runnable>()
    private val worker = Executors.newSingleThreadExecutor { Thread(it, "test-worker") }
    private val executor = TaskExecutor(worker) { mainQueue.put(it) }

    @After
    fun stopWorker() {
        worker.shutdownNow()
    }

    private fun runNextOnMain() {
        val next = mainQueue.poll(5, TimeUnit.SECONDS)
        assertNotNull("nothing was posted to the main thread", next)
        next?.run()
    }

    private fun drainWorker() {
        val done = CountDownLatch(1)
        worker.execute { done.countDown() }
        assertTrue(done.await(5, TimeUnit.SECONDS))
    }

    @Test
    fun workRunsOnTheBackgroundExecutor() {
        var workThread: String? = null
        executor.run({ workThread = Thread.currentThread().name }) {}
        runNextOnMain()
        assertEquals("test-worker", workThread)
    }

    @Test
    fun resultIsDeliveredOnlyThroughTheMainThread() {
        var delivered: Result<Int>? = null
        executor.run({ 6 * 7 }) { delivered = it }
        drainWorker()
        assertNull("delivered before the main thread ran it", delivered)
        runNextOnMain()
        assertEquals(42, delivered?.getOrNull())
    }

    @Test
    fun exceptionInWorkIsDeliveredAsFailure() {
        val error = IllegalStateException("disk gone")
        var delivered: Result<Unit>? = null
        executor.run({ throw error }) { delivered = it }
        runNextOnMain()
        assertSame(error, delivered?.exceptionOrNull())
    }

    @Test
    fun cancelBeforeTheWorkStartsSkipsTheWork() {
        val gate = CountDownLatch(1)
        worker.execute { gate.await() }
        var workRan = false
        val task = executor.run({ workRan = true }) {}
        task.cancel()
        gate.countDown()
        drainWorker()
        assertFalse(workRan)
        assertTrue(mainQueue.isEmpty())
    }

    @Test
    fun cancelAfterTheWorkFinishedDropsTheResult() {
        var delivered = false
        val task = executor.run({ 1 }) { delivered = true }
        drainWorker()
        task.cancel()
        runNextOnMain()
        assertFalse(delivered)
    }

    @Test
    fun resultsArriveInTheOrderTheWorkFinished() {
        val delivered = mutableListOf<Int>()
        executor.run({ 1 }) { delivered += it.getOrThrow() }
        executor.run({ 2 }) { delivered += it.getOrThrow() }
        runNextOnMain()
        runNextOnMain()
        assertEquals(listOf(1, 2), delivered)
    }
}
