package com.calmted.biblebyheart

import com.calmted.biblebyheart.StartRoute.Route
import org.junit.Assert.assertEquals
import org.junit.Test

class StartRouteTest {
    @Test
    fun aFoundRouteIsKept() {
        assertEquals(Route.Onboarding, StartRoute.of(Result.success(Route.Onboarding)))
        assertEquals(Route.MoveMissed("why"), StartRoute.of(Result.success(Route.MoveMissed("why"))))
    }

    @Test
    fun anUnreadableStoreOpensHomeNotOnboarding() {
        assertEquals(Route.Home, StartRoute.of(Result.failure(IllegalStateException("disk"))))
    }
}
