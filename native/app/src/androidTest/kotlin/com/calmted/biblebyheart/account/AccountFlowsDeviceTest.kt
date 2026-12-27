package com.calmted.biblebyheart.account

import com.calmted.biblebyheart.api.ApiClient
import com.calmted.biblebyheart.api.ApiVersion
import com.calmted.biblebyheart.data.MigrationHarness.newFile
import com.calmted.biblebyheart.data.Storage
import com.calmted.biblebyheart.data.Tag
import com.calmted.biblebyheart.data.TaskExecutor
import com.calmted.biblebyheart.sync.SyncCopies
import com.calmted.biblebyheart.sync.SyncLog
import com.calmted.biblebyheart.sync.SyncOwner
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.HttpURLConnection
import java.net.URL
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The account calls on real sqlite and the Keystore: what the phone keeps, and that every change of it is told. */
class AccountFlowsDeviceTest {
    private val anna = Session("access-1", "refresh-1", userName = "Anna", email = "a@b.c")

    /** The status and body each path is answered with, one after another, the last one again and again; a null is no network. */
    private val answers = mutableMapOf<String, List<Pair<Int, String>?>>()

    private val executor = TaskExecutor({ it.run() }, { it.run() })
    private val storage = Storage(newFile("account-flows"), executor)
    private val news = AccountNews()

    /** The account as a screen that follows the news reads it, at each piece of news. */
    private val shown = mutableListOf<AccountSummary?>()
    private val flows = AccountFlows(ApiClient("https://api.test/", ::open) { 1_000L }, executor, storage, news)

    init {
        answers["api/version"] = listOf(200 to """{"version":"${ApiVersion.CURRENT}"}""")
        news.follow { shown += kept()?.summary() }
    }

    private fun open(url: URL): HttpURLConnection {
        val path = url.path.removePrefix("/")
        val queue = answers[path] ?: error("no answer for $path")
        if (queue.size > 1) answers[path] = queue.drop(1)
        return Connection(url, queue.first())
    }

    private fun kept(): Session? {
        var read: Session? = null
        storage.run({ SessionStore(it.device).load() }) { read = it.getOrThrow() }
        return read
    }

    private fun keep(session: Session) = storage.run({ SessionStore(it.device).save(session) }) { it.getOrThrow() }

    private fun outcome(call: ((AccountResult<Unit>) -> Unit) -> Unit): AccountResult<Unit> {
        var ended: AccountResult<Unit>? = null
        call { ended = it }
        return ended ?: error("the call did not end")
    }

    @Test
    fun aSignInIsToldWithTheAccountsNameBeforeItEnds() {
        answers["api/user/codeLogin"] = listOf(200 to """{"token":"access-1","refreshToken":"refresh-1"}""")
        answers["api/user/get"] = listOf(200 to """{"uuid":"u","userName":"anna","userTitle":"Anna","email":"a@b.c"}""")

        var toldFirst = false
        flows.logInWithEmailCode("a@b.c", "123456", null) { toldFirst = shown.size == 1 }

        assertTrue(toldFirst)
        assertEquals(listOf<AccountSummary?>(anna.summary()), shown)
        assertEquals(anna.copy(accountId = "u"), kept())
    }

    @Test
    fun aSignInWhoseDetailsDoNotComeKeepsTheEmailAndLearnsTheNameLater() {
        answers["api/user/codeLogin"] = listOf(200 to """{"token":"access-1","refreshToken":"refresh-1"}""")
        answers["api/user/get"] = listOf(500 to "Down", 200 to """{"uuid":"u","userName":"Anna","email":"a@b.c"}""")

        assertEquals(AccountResult.Done(Unit), outcome { flows.logInWithEmailCode("a@b.c", "123456", null, it) })
        assertEquals(listOf<AccountSummary?>(AccountSummary("", "a@b.c")), shown)

        flows.completeSummary()
        assertEquals(anna.summary(), shown.last())
    }

    @Test
    fun signingOutIsToldAlsoWithoutANetwork() {
        keep(anna)
        answers["api/user/logout"] = listOf(null)

        assertEquals(AccountResult.Done(Unit), outcome(flows::logOut))
        assertEquals(listOf<AccountSummary?>(null), shown)
    }

    @Test
    fun aNewNameIsToldAndKeptWithRenewedTokens() {
        keep(anna)
        val data = 200 to """{"uuid":"u","userName":"Anna","email":"a@b.c"}"""
        answers["api/user/get"] = listOf(401 to "Expired", data)
        answers["api/user/refreshToken"] = listOf(200 to """{"newAccessToken":"access-2","refreshToken":"refresh-2"}""")
        answers["api/user/edit"] = listOf(200 to "User data updated")

        assertEquals(AccountResult.Done(Unit), outcome { flows.rename("Anna Maria", it) })

        assertEquals(Session("access-2", "refresh-2", userName = "Anna Maria", email = "a@b.c"), kept())
        assertEquals(AccountSummary("Anna Maria", "a@b.c"), shown.last())
    }

    @Test
    fun aNameChangedWithoutANetworkLeavesTheOldOne() {
        keep(anna)
        answers["api/user/get"] = listOf(null)

        assertTrue(outcome { flows.rename("Anna Maria", it) } is AccountResult.Unavailable)
        assertEquals(anna, kept())
        assertTrue(shown.isEmpty())
    }

    @Test
    fun aRefusedDeletionKeepsTheRenewedTokensWithTheAccountsName() {
        keep(anna)
        answers["api/user/remove"] = listOf(401 to "Expired", 500 to "Down")
        answers["api/user/refreshToken"] = listOf(200 to """{"newAccessToken":"access-2","refreshToken":"refresh-2"}""")

        assertFalse(outcome { flows.deleteAccount(wipePhone = false, it) } is AccountResult.Done)
        assertEquals(anna.copy(accessToken = "access-2", refreshToken = "refresh-2"), kept())
    }

    @Test
    fun aDeletedAccountIsTold() {
        keep(anna)
        answers["api/user/remove"] = listOf(200 to "User was removed if existed")

        assertEquals(AccountResult.Done(Unit), outcome { flows.deleteAccount(wipePhone = false, it) })
        assertEquals(listOf<AccountSummary?>(null), shown)
    }

    @Test
    fun aSyncSendsNothingWhileThePhoneHoldsAnotherAccountsRecordsAndKeepsTheIdItLearned() {
        keep(anna)
        storage.run({ parts ->
            parts.tags.save(Tag("t1", 1, name = "Church"))
            parts.sync.write("other", SyncCopies(SyncLog.RECORDS), SyncCopies(SyncLog.RECORDS, after = 4))
        }) { it.getOrThrow() }
        answers["api/user/get"] = listOf(200 to """{"uuid":"u","userName":"Anna","email":"a@b.c"}""")
        // No answer for the sync call: asking it fails the test's server.

        var ended: AccountResult<Boolean>? = null
        flows.sync({ true }, {}, {}) { ended = it }

        assertEquals(AccountResult.Unavailable(SyncOwner.OTHER_ACCOUNT), ended)
        assertEquals("u", kept()?.accountId)
    }

    @Test
    fun whatStaysOnThePhoneAfterItsAccountWasDeletedIsNoOtherAccounts() {
        keep(anna)
        answers["api/user/remove"] = listOf(200 to "User was removed if existed")
        storage.run({ parts ->
            parts.tags.save(Tag("t1", 1, name = "Church"))
            parts.sync.write("u", SyncCopies(SyncLog.RECORDS), SyncCopies(SyncLog.RECORDS, after = 4))
        }) { it.getOrThrow() }

        assertEquals(AccountResult.Done(Unit), outcome { flows.deleteAccount(wipePhone = false, it) })

        storage.run({ parts ->
            assertNull(SyncOwner.other(parts, "new"))
            assertEquals(listOf("t1"), parts.tags.all().map { it.id })
        }) { it.getOrThrow() }
    }

    @Test
    fun aLateAnswerDoesNotUndoASignOutOrANewerSignIn() {
        storage.run({ parts ->
            val store = SessionStore(parts.device)
            store.save(anna)
            store.clear()
            store.replace(anna, anna.copy(userName = "Late"))
            assertNull(store.load())

            val newer = Session("access-9", "refresh-9", userName = "Olya")
            store.save(newer)
            store.replace(anna, null)
            assertEquals(newer, store.load())
        }) { it.getOrThrow() }
    }

    private class Connection(url: URL, private val answer: Pair<Int, String>?) : HttpURLConnection(url) {
        override fun connect() = Unit
        override fun usingProxy() = false
        override fun disconnect() = Unit
        override fun getResponseCode(): Int = answer?.first ?: throw IOException("offline")
        override fun getInputStream(): InputStream = body(getResponseCode() in 200..299)
        override fun getErrorStream(): InputStream = body(getResponseCode() !in 200..299)
        override fun getOutputStream(): OutputStream = ByteArrayOutputStream()
        private fun body(right: Boolean): InputStream =
            if (right) ByteArrayInputStream(answer?.second.orEmpty().toByteArray()) else throw IOException("no such stream")
    }
}
