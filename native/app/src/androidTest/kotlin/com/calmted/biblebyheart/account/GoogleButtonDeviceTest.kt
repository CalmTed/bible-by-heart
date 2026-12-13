package com.calmted.biblebyheart.account

import android.os.Handler
import android.os.Looper
import android.view.View
import com.calmted.biblebyheart.DeviceTestRunner
import com.calmted.biblebyheart.R
import com.calmted.biblebyheart.ui.kit.Button
import com.calmted.biblebyheart.ui.kit.Label
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.nav.Screen
import com.calmted.biblebyheart.ui.theme.Theme
import java.util.concurrent.ExecutionException
import java.util.concurrent.FutureTask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Sign in with Google on the two account forms: what it waits for and what each end shows. */
class GoogleButtonDeviceTest {
    private val context = DeviceTestRunner.appContext
    private val theme = Theme.of(context)
    private val clock = FrameClock({}, { 0L })

    private var asked = 0
    private var ended: (GoogleOutcome) -> Unit = {}
    private var done = 0
    private val logIn: ((GoogleOutcome) -> Unit) -> Unit = { asked++; ended = it }

    private val signIn = SignInScreen("sign-in", { theme }, clock, { _, _, _ -> }, logIn, {}, {}, { done++ })
    private val register = RegisterScreen("register", { theme }, clock, { _, _, _, _ -> }, logIn, {}, { done++ })

    private fun Screen.google(): Button =
        parts().filterIsInstance<Button>().single { it.text == context.getString(R.string.google_sign_in) }

    private fun Screen.notices(): List<String> =
        parts().filterIsInstance<Label>().filter { it.visibility == View.VISIBLE }.map { it.text.toString() }

    @Test
    fun aClosedSheetLeavesTheFormAsItWas() = onMain {
        signIn.view(context)
        val before = signIn.notices()

        signIn.google().performClick()
        assertFalse(signIn.google().isEnabled)
        ended(GoogleOutcome.CANCELLED)

        assertEquals(before, signIn.notices())
        assertTrue(signIn.google().isEnabled)
        assertEquals(0, done)
    }

    @Test
    fun aFailureIsExplainedAndTheNextTryIsPossible() = onMain {
        signIn.view(context)
        signIn.google().performClick()
        ended(GoogleOutcome.NO_ACCOUNT)

        assertTrue(signIn.notices().contains(context.getString(R.string.google_no_account)))
        assertTrue(signIn.google().isEnabled)

        signIn.google().performClick()
        assertFalse(signIn.notices().contains(context.getString(R.string.google_no_account)))
        ended(GoogleOutcome.SIGNED_IN)
        assertEquals(1, done)
    }

    @Test
    fun theRegisterFormAsksGoogleOnlyOnceTheAgreementIsOn() = onMain {
        register.view(context)
        assertFalse(register.google().isEnabled)

        register.parts().filterIsInstance<AgreeRow>().single().performClick()
        assertTrue(register.google().isEnabled)
        register.google().performClick()
        register.google().performClick()
        assertEquals(1, asked)

        ended(GoogleOutcome.SIGNED_IN)
        assertEquals(1, done)
    }

    /** Runs [test] on the main thread, where a click and its notices belong, and waits for it. */
    private fun onMain(test: () -> Unit) {
        val run = FutureTask { test() }
        Handler(Looper.getMainLooper()).post(run)
        try {
            run.get()
        } catch (failed: ExecutionException) {
            throw failed.cause ?: failed
        }
    }
}
