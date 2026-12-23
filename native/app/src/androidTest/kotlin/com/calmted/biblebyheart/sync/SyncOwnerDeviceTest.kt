package com.calmted.biblebyheart.sync

import com.calmted.biblebyheart.account.AccountResult
import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.data.Database
import com.calmted.biblebyheart.data.AppSchema
import com.calmted.biblebyheart.data.HistoryEntry
import com.calmted.biblebyheart.data.MigrationHarness.newFile
import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.data.Storage
import com.calmted.biblebyheart.data.Tag
import com.calmted.biblebyheart.data.TaskExecutor
import com.calmted.biblebyheart.data.TestLevel
import com.calmted.biblebyheart.data.TestQuestion
import com.calmted.biblebyheart.data.TestTry
import com.calmted.biblebyheart.settings.SelectedTag
import com.calmted.biblebyheart.settings.SettingsPage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.concurrent.Executor

/** A phone that holds records synced with another account: counted, then joined to this one or taken off. */
class SyncOwnerDeviceTest {
    private val inline = TaskExecutor(Executor { it.run() }) { it.run() }
    private val servers = mutableMapOf<String, FakeSyncServer>()
    private var now = 1_800_000_000_000L

    private fun <T> on(storage: Storage, work: (Storage.Parts) -> T): T = storage.runHere(work)

    private fun sync(storage: Storage, account: String): AccountResult<Boolean> {
        now += 60_000
        return SyncRun(SyncStoredPhone(storage, account), { AccountResult.Done(servers.getOrPut(account) { FakeSyncServer(pageSize = 50) }.exchange(it)) }, { now }).run()
    }

    private fun passage(id: String) =
        Passage(id, now, createdAt = now, translationId = "kjv", address = Address(43, 3, if (id == "p1") 16 else 17), text = "For God so loved the world")

    private fun test(id: String, passageId: String) = HistoryEntry(
        id = id, createdAt = now, sessionId = "s-$id", passageId = passageId, level = TestLevel.L10,
        tries = listOf(TestTry(now - 1000, now)), question = TestQuestion(), errorCount = 0,
    )

    /** A phone whose passage, tag and test were synced with "anna", and that changed two things after. */
    private fun annasPhone(file: File): Storage {
        val storage = Storage(file, inline) { now }
        on(storage) { parts ->
            parts.tags.save(Tag("t1", now, name = "Church"))
            parts.passages.save(passage("p1"))
            parts.history.append(test("h1", "p1"))
        }
        assertEquals(AccountResult.Done(false), sync(storage, "anna"))
        now += 60_000
        on(storage) { parts ->
            parts.passages.save(passage("p2"))
            parts.history.append(test("h2", "p2"))
            SettingsPage.change(parts) { it.copy(swipeTagId = "t1", haptics = false) }
        }
        return storage
    }

    @Test
    fun anotherAccountsRecordsAreCountedByTheChangesThatNeverReachedItAndSettingsAreNotAmongThem() {
        val storage = annasPhone(newFile("sync-owner-count"))
        on(storage) { parts ->
            assertEquals(OtherAccount(unsynced = 2), SyncOwner.other(parts, "olya"))
            assertNull(SyncOwner.other(parts, "anna"))
        }
    }

    @Test
    fun aPhoneThatNeverSyncedHoldsNoOtherAccountsRecords() {
        val storage = Storage(newFile("sync-owner-never"), inline) { now }
        on(storage) { parts ->
            parts.passages.save(passage("p1"))
            assertNull(SyncOwner.other(parts, "olya"))
        }
    }

    @Test
    fun aPhoneLeftWithOnlyWhatEveryPhoneMakesIsNotAskedAboutAndATagOfAPersonsIs() {
        val storage = Storage(newFile("sync-owner-empty"), inline) { now }
        on(storage) { SelectedTag.ensure(it, "Selected", now) }
        assertEquals(AccountResult.Done(false), sync(storage, "anna"))
        on(storage) { parts ->
            assertNull(SyncOwner.other(parts, "olya"))
            parts.tags.save(Tag("t1", now, name = "Church"))
            assertEquals(OtherAccount(unsynced = 1), SyncOwner.other(parts, "olya"))
        }
    }

    @Test
    fun aHistoryRemovedFromThePhoneComesBackFromTheAccountWithTheNextSync() {
        val storage = Storage(newFile("sync-owner-history"), inline) { now }
        on(storage) { parts ->
            parts.passages.save(passage("p1"))
            parts.history.append(test("h1", "p1"))
        }
        assertEquals(AccountResult.Done(false), sync(storage, "anna"))
        assertEquals(SyncQuestion(), on(storage) { SyncOwner.question(it, "anna") })

        storage.removeHistory { it.getOrThrow() }
        assertTrue(on(storage) { it.history.ids() }.isEmpty())
        assertEquals(SyncQuestion(historyReturns = true), on(storage) { SyncOwner.question(it, "anna") })

        assertEquals(AccountResult.Done(true), sync(storage, "anna"))
        assertEquals(listOf("h1"), on(storage) { it.history.ids() }.toList())
    }

    @Test
    fun theSamePersonsRecordsJoinTheAccountSignedInAndAreNotAskedAgain() {
        val storage = annasPhone(newFile("sync-owner-add"))
        on(storage) { it.sync.forget() }
        on(storage) { parts -> assertNull(SyncOwner.other(parts, "olya")) }

        assertEquals(AccountResult.Done(false), sync(storage, "olya"))
        val fresh = Storage(newFile("sync-owner-add-second"), inline) { now }
        assertEquals(AccountResult.Done(true), sync(fresh, "olya"))
        on(fresh) { parts ->
            assertEquals(setOf("p1", "p2"), parts.passages.all().map { it.id }.toSet())
            assertEquals(setOf("h1", "h2"), parts.history.ids().toSet())
        }
    }

    @Test
    fun someoneElsesRecordsAndSettingsLeaveThePhoneAfterASilentCopyAndThePhonesOwnSettingsStay() {
        val file = newFile("sync-owner-remove")
        val storage = annasPhone(file)
        var removed: Result<Unit>? = null
        storage.removeOtherAccount { removed = it }
        assertTrue(removed?.isSuccess == true)

        on(storage) { parts ->
            assertTrue(parts.passages.allWithDeleted().isEmpty())
            assertTrue(parts.tags.allWithDeleted().isEmpty())
            assertTrue(parts.history.ids().isEmpty())
            assertTrue(parts.sync.accounts().isEmpty())
            assertNull(parts.settings.read().swipeTagId)
            assertEquals(false, parts.settings.read().haptics)
            assertNull(parts.device.selectedTagMadeAt())
            assertNull(SyncOwner.other(parts, "olya"))
        }
        val copy = File(file.parentFile, file.name + ".other-account")
        Database.open(copy, AppSchema.schema).use { db ->
            db.rawQuery("SELECT COUNT(*) FROM passages", null).use { it.moveToFirst(); assertEquals(2, it.getInt(0)) }
        }

        // The copy outlives a reset that failed, and goes with one that went through.
        storage.replaceState("test", { error("disk full") }, {}, after = { copy.delete() })
        assertTrue(copy.exists())
        storage.wipe("test") { it.getOrThrow() }
        assertFalse(copy.exists())
    }
}
