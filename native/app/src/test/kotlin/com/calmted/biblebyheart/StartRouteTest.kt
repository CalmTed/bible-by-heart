package com.calmted.biblebyheart

import com.calmted.biblebyheart.StartRoute.Route
import org.junit.Assert.assertEquals
import org.junit.Test

class StartRouteTest {
    @Test
    fun aPersonWithPassagesOpensHome() {
        assertEquals(Route.HOME, StartRoute.of(Result.success(true)))
    }

    @Test
    fun aPersonWithoutPassagesOpensOnboarding() {
        assertEquals(Route.ONBOARDING, StartRoute.of(Result.success(false)))
    }

    @Test
    fun anUnreadableStoreOpensHomeNotOnboarding() {
        assertEquals(Route.HOME, StartRoute.of(Result.failure(IllegalStateException("disk"))))
    }
}
