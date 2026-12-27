package com.calmted.biblebyheart.account

import org.junit.Assert.assertEquals
import org.junit.Test

class AccountNewsTest {
    private val news = AccountNews()
    private val heard = mutableListOf<String>()

    @Test
    fun everyPlaceThatFollowsHearsOfAChangeUntilItStops() {
        val stop = news.follow { heard += "settings" }
        news.follow { heard += "report" }
        news.tell()
        assertEquals(listOf("settings", "report"), heard)

        stop()
        news.tell()
        assertEquals(listOf("settings", "report", "report"), heard)
    }

    @Test
    fun aPlaceThatLeavesWhileItIsToldDoesNotStopTheOthers() {
        var stop: () -> Unit = {}
        stop = news.follow {
            heard += "user"
            stop()
        }
        news.follow { heard += "settings" }
        news.tell()
        news.tell()
        assertEquals(listOf("user", "settings", "settings"), heard)
    }
}
