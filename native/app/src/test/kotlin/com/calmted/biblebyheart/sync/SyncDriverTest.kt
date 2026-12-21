package com.calmted.biblebyheart.sync

import com.calmted.biblebyheart.account.AccountResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SyncDriverTest {
    private class Rig {
        var now = 1_000L
        val runs = mutableListOf<Pair<(Long) -> Unit, (AccountResult<Boolean>) -> Unit>>()
        val delayed = mutableListOf<Pair<Long, () -> Unit>>()
        val kept = mutableListOf<Long>()
        val driver = SyncDriver(
            run = { left, ended -> runs += left to ended },
            later = { ms, work -> delayed += ms to work },
            clock = { now },
            keepSyncedAt = { kept += it },
        )

        fun end(outcome: AccountResult<Boolean>) = runs.last().second(outcome)
    }

    @Test
    fun nothing_runs_by_itself_before_the_person_agreed() {
        val rig = Rig()
        rig.driver.ask()
        rig.driver.load(null, null)
        rig.driver.choose(SyncChoice.NOT_NOW)
        rig.driver.soon()
        rig.delayed.forEach { it.second() }
        assertTrue(rig.runs.isEmpty())
        assertEquals(SyncLine.OFF, rig.driver.state.line)
    }

    @Test
    fun agreeing_syncs_at_once_and_a_stored_agreement_syncs_when_read() {
        val agreed = Rig()
        agreed.driver.choose(SyncChoice.ON)
        assertEquals(1, agreed.runs.size)

        val started = Rig()
        started.driver.load(SyncChoice.ON, 500L)
        assertEquals(1, started.runs.size)
        started.driver.load(SyncChoice.ON, 500L)
        assertEquals(1, started.runs.size)
    }

    @Test
    fun one_sync_at_a_time_and_an_ask_meanwhile_runs_once_more_after_it() {
        val rig = Rig()
        rig.driver.choose(SyncChoice.ON)
        rig.driver.ask()
        rig.driver.ask()
        assertEquals(1, rig.runs.size)
        rig.end(AccountResult.Done(false))
        assertEquals(2, rig.runs.size)
        rig.end(AccountResult.Done(false))
        assertEquals(2, rig.runs.size)
    }

    @Test
    fun a_developer_sync_runs_without_the_agreement_and_hears_its_own_end() {
        val rig = Rig()
        val heard = mutableListOf<AccountResult<Boolean>>()
        rig.driver.now { heard += it }
        assertEquals(1, rig.runs.size)
        rig.end(AccountResult.Unavailable("offline"))
        assertEquals(listOf<AccountResult<Boolean>>(AccountResult.Unavailable("offline")), heard)
    }

    @Test
    fun changes_one_after_another_sync_once_a_few_seconds_after_the_last() {
        val rig = Rig()
        rig.driver.load(SyncChoice.ON, null)
        rig.end(AccountResult.Done(false))
        rig.driver.soon()
        rig.driver.soon()
        assertEquals(listOf(SyncDriver.SOON_MS, SyncDriver.SOON_MS), rig.delayed.map { it.first })
        rig.delayed.forEach { it.second() }
        assertEquals(2, rig.runs.size)
    }

    @Test
    fun the_row_shows_the_history_left_then_the_time_of_a_sync_that_went_to_the_end() {
        val rig = Rig()
        rig.driver.choose(SyncChoice.ON)
        assertEquals(SyncLine.RUNNING, rig.driver.state.line)
        rig.runs.last().first(1200)
        assertEquals(SyncLine.HISTORY_LEFT, rig.driver.state.line)
        assertEquals(1200L, rig.driver.state.historyLeft)
        rig.now = 9_000L
        rig.end(AccountResult.Done(true))
        assertEquals(SyncLine.LAST, rig.driver.state.line)
        assertEquals(9_000L, rig.driver.state.lastAt)
        assertEquals(listOf(9_000L), rig.kept)
        assertNull(rig.driver.state.historyLeft)
    }

    @Test
    fun a_sync_that_stopped_says_why_and_keeps_the_time_of_the_last_good_one() {
        val rig = Rig()
        rig.driver.load(SyncChoice.ON, 700L)
        rig.end(AccountResult.Unavailable("timeout"))
        assertEquals(SyncLine.OFFLINE, rig.driver.state.line)
        assertEquals(700L, rig.driver.state.lastAt)
        rig.driver.ask()
        rig.end(AccountResult.Refused(400, "bad"))
        assertEquals(SyncLine.REFUSED, rig.driver.state.line)
        assertTrue(rig.kept.isEmpty())
        rig.driver.ask()
        rig.end(AccountResult.Done(false))
        assertEquals(SyncLine.LAST, rig.driver.state.line)
    }

    @Test
    fun a_read_that_began_before_a_sync_ended_never_takes_its_time_back() {
        val rig = Rig()
        rig.driver.choose(SyncChoice.ON)
        rig.now = 9_000L
        rig.end(AccountResult.Done(false))
        rig.driver.load(SyncChoice.ON, null)
        assertEquals(9_000L, rig.driver.state.lastAt)
        rig.driver.load(null, null)
        assertNull(rig.driver.state.lastAt)
    }

    @Test
    fun the_history_is_coming_until_a_sync_went_to_the_end_once() {
        val rig = Rig()
        assertFalse(rig.driver.state.historyComing)
        rig.driver.choose(SyncChoice.ON)
        assertTrue(rig.driver.state.historyComing)
        rig.end(AccountResult.Unavailable("timeout"))
        assertTrue(rig.driver.state.historyComing)
        rig.driver.ask()
        rig.end(AccountResult.Done(true))
        assertFalse(rig.driver.state.historyComing)
        rig.driver.load(null, null)
        assertFalse(rig.driver.state.historyComing)
    }

    @Test
    fun signed_out_is_no_problem_to_show_and_a_sign_out_forgets_the_agreement() {
        assertNull(SyncProblem.of(AccountResult.Unavailable(AccountResult.NOT_SIGNED_IN)))
        val rig = Rig()
        rig.driver.load(SyncChoice.ON, 700L)
        rig.end(AccountResult.Unavailable("timeout"))
        rig.driver.load(null, null)
        assertFalse(rig.driver.state.agreed)
        assertNull(rig.driver.state.problem)
        rig.driver.ask()
        assertEquals(1, rig.runs.size)
    }
}
