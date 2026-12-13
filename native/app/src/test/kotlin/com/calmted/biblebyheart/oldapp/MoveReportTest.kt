package com.calmted.biblebyheart.oldapp

import org.junit.Assert.assertEquals
import org.junit.Test

class MoveReportTest {
    @Test
    fun aReportHoldsTheReasonAndBothVersions() {
        assertEquals(
            "Not moved:\n\nstate version 9 is not one the old app wrote\n\nApp 0.3.19, Android 15 (API 35)",
            MoveReport.text("Not moved:", "state version 9 is not one the old app wrote", "0.3.19", "15 (API 35)"),
        )
    }
}
