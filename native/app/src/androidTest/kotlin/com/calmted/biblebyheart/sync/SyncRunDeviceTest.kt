package com.calmted.biblebyheart.sync

import com.calmted.biblebyheart.account.AccountResult
import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.data.HistoryEntry
import com.calmted.biblebyheart.data.MigrationHarness.newFile
import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.data.PassageLevel
import com.calmted.biblebyheart.data.Storage
import com.calmted.biblebyheart.data.Tag
import com.calmted.biblebyheart.data.TaskExecutor
import com.calmted.biblebyheart.data.TestLevel
import com.calmted.biblebyheart.data.TestQuestion
import com.calmted.biblebyheart.data.TestTry
import com.calmted.biblebyheart.data.TrainMode
import com.calmted.biblebyheart.data.PassageOrder
import com.calmted.biblebyheart.json.Json
import com.calmted.biblebyheart.json.JsonInteger
import com.calmted.biblebyheart.json.JsonString
import com.calmted.biblebyheart.settings.SelectedTag
import com.calmted.biblebyheart.settings.SettingsPage
import com.calmted.biblebyheart.translations.TranslationText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.Executor

/** Two phones of one account syncing through the run, each on its own sqlite, over a fake server. */
class SyncRunDeviceTest {
    private val inline = TaskExecutor(Executor { it.run() }) { it.run() }
    private val server = FakeSyncServer(pageSize = 2)
    private var now = 1_800_000_000_000L

    private fun phone(name: String) = Storage(newFile(name), inline) { now }

    private fun <T> on(storage: Storage, work: (Storage.Parts) -> T): T = storage.runHere(work)

    private fun sync(storage: Storage, exchange: (SyncAsk) -> SyncAnswer = server::exchange): AccountResult<Boolean> {
        now += 60_000
        return SyncRun(SyncStoredPhone(storage, "account-1"), { AccountResult.Done(exchange(it)) }, { now }).run()
    }

    private fun passage(id: String, translation: String = "kjv", text: String = "For God so loved the world", tagIds: List<String> = emptyList(), ownText: Boolean = false) =
        Passage(id, now, createdAt = now, translationId = translation, address = Address(43, 3, 16), text = text, tagIds = tagIds, ownText = ownText)

    private fun test(id: String, passageId: String) = HistoryEntry(
        id = id, createdAt = now, sessionId = "s-$id", passageId = passageId, level = TestLevel.L10,
        tries = listOf(TestTry(now - 1000, now)), question = TestQuestion(), errorCount = 0,
    )

    @Test
    fun aNewPhonesOwnSelectedTagBuiltInModeAndSettingsGiveWayToTheAccounts() {
        val first = phone("sync-run-first")
        on(first) { parts ->
            SelectedTag.ensure(parts, "Selected", now) { "a-selected" }
            parts.trainModes.save(TrainMode("a-mode", 0, name = "Default", builtIn = true, includeTagIds = listOf("a-selected")))
            SettingsPage.change(parts) { it.copy(activeTrainModeId = "a-mode") }
            parts.passages.save(passage("p1", tagIds = listOf("a-selected")))
            parts.history.append(test("t1", "p1"))
        }
        assertEquals(AccountResult.Done(false), sync(first))

        now += 3_600_000
        val second = phone("sync-run-second")
        on(second) { parts ->
            SelectedTag.ensure(parts, "Selected", now) { "b-selected" }
            parts.trainModes.save(TrainMode("b-mode", 0, name = "Default", builtIn = true, enabled = false))
            SettingsPage.change(parts) { it.copy(activeTrainModeId = "b-mode") }
        }
        assertEquals(AccountResult.Done(true), sync(second))

        on(second) { parts ->
            assertEquals(listOf("a-selected"), parts.tags.all().map { it.id })
            assertEquals("a-selected", parts.tags.allWithDeleted().first { it.id == "b-selected" }.joinedInto)
            val modes = parts.trainModes.all()
            assertEquals(listOf("a-mode"), modes.map { it.id })
            assertEquals(listOf("a-selected"), modes.single().includeTagIds)
            assertTrue(modes.single().enabled)
            val settings = parts.settings.read()
            assertEquals("a-selected", settings.swipeTagId)
            assertEquals("a-mode", settings.activeTrainModeId)
            assertEquals(listOf("p1"), parts.passages.all().map { it.id })
            assertEquals(listOf("t1"), parts.history.all().map { it.id })
        }
        sync(first)
        on(first) { parts ->
            assertEquals(listOf("a-selected"), parts.tags.all().map { it.id })
            assertEquals(listOf("a-mode"), parts.trainModes.all().map { it.id })
            assertEquals("a-mode", parts.settings.read().activeTrainModeId)
        }
    }

    @Test
    fun anEsvTextTypedByHandStaysWhileItsAddressStays() {
        val first = phone("sync-run-esv-first")
        on(first) { it.passages.save(passage("p1", translation = TranslationText.ESV, text = "typed by hand", ownText = true)) }
        sync(first)
        assertTrue(server.records(SyncLog.RECORDS).values.none { Json.encode(it.json).contains("typed by hand") })

        val second = phone("sync-run-esv-second")
        sync(second)
        on(second) { parts ->
            val passage = parts.passages.get("p1")
            assertEquals("", passage?.text)
            passage?.let { parts.passages.save(it.copy(level = PassageLevel.TWO, maxLevel = PassageLevel.TWO)) }
        }
        sync(second)
        sync(first)

        on(first) { parts ->
            val passage = parts.passages.get("p1")
            assertEquals("typed by hand", passage?.text)
            assertEquals(PassageLevel.TWO, passage?.level)
        }
    }

    @Test
    fun aChangeMadeOnThePhoneWhileTheAnswerCameIsJoinedNeverOverwritten() {
        val first = phone("sync-run-meanwhile-first")
        on(first) { it.passages.save(passage("p1")) }
        sync(first)
        val second = phone("sync-run-meanwhile-second")
        on(second) { it.tags.save(Tag("church", 0, name = "Church")) }
        sync(second)

        on(first) { parts -> parts.passages.get("p1")?.let { parts.passages.save(it.copy(text = "For God so loved")) } }
        sync(first)
        var changed = false
        sync(second) { ask ->
            val answer = server.exchange(ask)
            // While the answer is on its way, nothing of the phone's storage is held: a screen stores a change.
            if (answer is SyncAnswer.Newer && !changed) {
                changed = true
                on(second) { parts -> parts.passages.get("p1")?.let { parts.passages.save(it.copy(tagIds = listOf("church"))) } }
            }
            answer
        }

        assertTrue(changed)
        on(second) { parts ->
            val passage = parts.passages.get("p1")
            assertEquals("For God so loved", passage?.text)
            assertEquals(listOf("church"), passage?.tagIds)
        }
        val kept = server.records(SyncLog.RECORDS).getValue(SyncKey(SyncPart.PASSAGES, "p1"))
        assertEquals(listOf("church"), kept.ids("tagIds"))
    }

    @Test
    fun aBackupRestoredWhileASyncWaitsKeepsItsWin() {
        val phone = phone("sync-run-restored")
        on(phone) { it.passages.save(passage("p1")) }
        sync(phone)
        on(phone) { parts -> parts.passages.get("p1")?.let { parts.passages.save(it.copy(level = PassageLevel.TWO, maxLevel = PassageLevel.TWO)) } }
        val stopped = runCatching {
            sync(phone) { ask ->
                val answer = server.exchange(ask)
                // A restore lands while the answer is on its way.
                if (answer is SyncAnswer.Taken) on(phone) { parts -> parts.sync.restoredOver(parts.sync.accounts()) }
                answer
            }
        }

        assertTrue(stopped.exceptionOrNull() is IllegalStateException)
        assertEquals(SyncStart.RESTORED_BACKUP, on(phone) { it.sync.read(SyncLog.RECORDS, "account-1").start })
    }

    @Test
    fun aValueOnlyANewerAppKnowsWaitsAsItsCopyAndIsNeverSentOver() {
        val phone = phone("sync-run-newer-app")
        on(phone) { parts ->
            parts.trainModes.save(TrainMode("m", 0, name = "Mine"))
            parts.passages.save(passage("p1"))
            parts.history.append(test("t1", "p1"))
        }
        sync(phone)
        val mode = server.records(SyncLog.RECORDS).getValue(SyncKey(SyncPart.TRAIN_MODES, "m"))
        val newerMode = mode.with("order", JsonString("by-mood")).with("mood", JsonString("calm")).withUpdatedAt(now + 1)
        server.sentByAnother(SyncLog.RECORDS, newerMode)
        val newerTest = SyncForm.test(test("t2", "p1")).with("level", JsonInteger(99))
        server.sentByAnother(SyncLog.HISTORY, newerTest)

        assertEquals(AccountResult.Done(false), sync(phone))
        on(phone) { parts ->
            assertEquals(PassageOrder.OLDEST_TRAINED, parts.trainModes.get("m")?.order)
            assertEquals(listOf("t1"), parts.history.all().map { it.id })
            assertEquals(newerTest, parts.sync.read(SyncLog.HISTORY, "account-1").copies.getValue(newerTest.key).record)
        }
        on(phone) { parts -> parts.passages.get("p1")?.let { parts.passages.save(it.copy(text = "For God so loved")) } }
        sync(phone)
        assertEquals(newerMode, server.records(SyncLog.RECORDS).getValue(mode.key))

        // An update of the app reads the copy that waited: it is written on the phone.
        on(phone) { parts ->
            val before = parts.sync.read(SyncLog.RECORDS, "account-1")
            val readable = SyncCopy(newerMode.with("order", JsonString(PassageOrder.OLDEST_TRAINED.code)).with("name", JsonString("Ours")), before.copies.getValue(mode.key).mark)
            parts.sync.write("account-1", before, before.copy(copies = before.copies + (mode.key to readable)))
        }
        assertEquals(AccountResult.Done(true), sync(phone))
        on(phone) { parts -> assertEquals("Ours", parts.trainModes.get("m")?.name) }
    }

    /**
     * [phone], timing how long each of its calls holds the storage: a history page's join takes the
     * time it is joined before the storage is held off.
     */
    private class Timed(private val phone: SyncPhone) : SyncPhone {
        var longestMs = 0L
        var longestCall = ""
        var historyJoins = 0

        private fun <T> timed(call: String, asideMs: Long = 0, work: () -> T): T {
            val start = System.nanoTime()
            return work().also {
                val ms = (System.nanoTime() - start) / 1_000_000 - asideMs
                if (ms > longestMs) {
                    longestMs = ms
                    longestCall = call
                }
            }
        }

        override fun read(log: SyncLog) = timed("read $log") { phone.read(log) }

        override fun keep(before: SyncCopies, after: SyncCopies) = timed("keep ${after.log}") { phone.keep(before, after) }

        override fun join(before: SyncCopies, pages: List<SyncAnswer.Newer>, now: Long): SyncCopies.Joined? {
            if (before.log != SyncLog.HISTORY) return timed("join ${before.log}") { phone.join(before, pages, now) }
            historyJoins++
            val start = System.nanoTime()
            before.joined(pages, emptyList(), now)
            val asideMs = (System.nanoTime() - start) / 1_000_000
            return timed("join history after ${before.after}", asideMs) { phone.join(before, pages, now) }
        }
    }

    @Test
    fun fiveYearsOfHistoryComePageByPageAndNoWriteHoldsTheStorageOverASecond() {
        val pagedServer = FakeSyncServer(pageSize = 200)
        val days = 5 * 365
        val perDay = 15
        val passages = (0 until 275).map { passage("p$it") }
        passages.forEach { pagedServer.sentByAnother(SyncLog.RECORDS, SyncForm.passage(it, null)) }
        val start = now - days * 86_400_000L
        for (day in 0 until days) {
            for (n in 0 until perDay) {
                val at = start + day * 86_400_000L + n * 30_000L
                val entry = test("d$day-$n", passages[(day * perDay + n) % passages.size].id)
                    .copy(createdAt = at, sessionId = "s-$day", tries = listOf(TestTry(at - 20_000, at)))
                pagedServer.sentByAnother(SyncLog.HISTORY, SyncForm.test(entry))
            }
        }
        val storage = phone("sync-run-five-years")
        val timed = Timed(SyncStoredPhone(storage, "account-1"))
        val left = mutableListOf<Long>()
        val began = System.nanoTime()
        val outcome = SyncRun(timed, { AccountResult.Done(pagedServer.exchange(it)) }, { now }, onHistoryLeft = { left += it }).run()
        val tookMs = (System.nanoTime() - began) / 1_000_000
        println("five years: ${days * perDay} tests in ${tookMs} ms, ${timed.historyJoins} joins, the longest call ${timed.longestMs} ms (${timed.longestCall})")

        assertEquals(AccountResult.Done(true), outcome)
        assertEquals(days * perDay, on(storage) { it.history.ids().size })
        assertEquals((days * perDay + 199) / 200, timed.historyJoins)
        assertEquals(0L, left.last())
        assertTrue("the longest call held the storage ${timed.longestMs} ms", timed.longestMs < 1000)
    }
}
