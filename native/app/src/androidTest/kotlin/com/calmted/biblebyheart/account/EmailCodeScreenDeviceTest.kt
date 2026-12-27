package com.calmted.biblebyheart.account

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import com.calmted.biblebyheart.DeviceTestRunner
import com.calmted.biblebyheart.R
import com.calmted.biblebyheart.ui.kit.Button
import com.calmted.biblebyheart.ui.kit.Input
import com.calmted.biblebyheart.ui.kit.Label
import com.calmted.biblebyheart.ui.kit.TextLink
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.nav.Screen
import com.calmted.biblebyheart.ui.theme.Theme
import java.util.concurrent.ExecutionException
import java.util.concurrent.FutureTask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The two sign-in steps: the email asks for a code, and a whole code signs in by itself. */
class EmailCodeScreenDeviceTest {
    private val context = DeviceTestRunner.appContext
    private val theme = Theme.of(context)
    private val clock = FrameClock({}, { 0L })

    private val requested = mutableListOf<String>()
    private var requestEnded: (AccountResult<Unit>) -> Unit = {}
    private val tried = mutableListOf<Pair<String, String>>()
    private var signInEnded: (AccountResult<Unit>) -> Unit = {}
    private val opened = mutableListOf<String>()
    private var done = 0

    private val requestCode: (String, (AccountResult<Unit>) -> Unit) -> Unit = { email, onResult ->
        requested += email
        requestEnded = onResult
    }

    private val signIn = SignInScreen("sign_in", { theme }, clock, requestCode, { }, { opened += it }, { done++ })

    private val code = EmailCodeScreen(
        "email_code", { theme }, clock, "a@b.c",
        logIn = { email, typed, onResult ->
            tried += email to typed
            signInEnded = onResult
        },
        requestCode = requestCode,
        done = { done++ },
    )

    private fun input(screen: Screen): Input = screen.parts().filterIsInstance<Input>().single()

    private fun button(screen: Screen, text: Int): Button =
        screen.parts().filterIsInstance<Button>().single { it.text == context.getString(text) }

    private fun notices(screen: Screen): List<String> =
        screen.parts().filterIsInstance<Label>().filter { it.visibility == View.VISIBLE }.map { it.text.toString() }

    @Test
    fun theCodeIsAskedOnlyForAnEmailAndItsFormOpensOnceItWentOut() = onMain {
        signIn.view(context)
        val send = button(signIn, R.string.sign_in_send_code)
        input(signIn).setText("someone@example")
        assertFalse(send.isEnabled)

        input(signIn).setText(" someone@example.com ")
        send.performClick()
        send.performClick()
        assertEquals(listOf("someone@example.com"), requested)

        requestEnded(AccountResult.Done(Unit))
        assertEquals(listOf("someone@example.com"), opened)
        assertTrue(send.isEnabled)
    }

    @Test
    fun aCodeRequestTooSoonSaysToWaitAndOpensNothing() = onMain {
        signIn.view(context)
        input(signIn).setText("someone@example.com")
        button(signIn, R.string.sign_in_send_code).performClick()

        requestEnded(AccountResult.Refused(429, "A code was sent a moment ago"))

        assertTrue(notices(signIn).contains(context.getString(R.string.sign_in_wait)))
        assertTrue(opened.isEmpty())
    }

    @Test
    fun aWholeCodeSignsInByItselfOnceWithItsDigits() = onMain {
        code.view(context)
        input(code).setText("123 45")
        assertTrue(tried.isEmpty())

        input(code).setText("123 456")
        assertEquals(listOf("a@b.c" to "123456"), tried)

        signInEnded(AccountResult.Done(Unit))
        assertEquals(1, done)
    }

    @Test
    fun aWrongCodeSaysSoAndIsNotSentAgainUntilItChanges() = onMain {
        code.view(context)
        input(code).setText("111111")
        signInEnded(AccountResult.Refused(401, "Wrong or expired code"))

        assertTrue(notices(code).contains(context.getString(R.string.sign_in_code_wrong)))
        input(code).setText("111111")
        assertEquals(1, tried.size)

        input(code).setText("222222")
        assertEquals(2, tried.size)
        assertFalse(notices(code).contains(context.getString(R.string.sign_in_code_wrong)))
        assertEquals(0, done)
    }

    @Test
    fun aNewCodeIsAskedForTheSameEmailAndEmptiesTheField() = onMain {
        code.view(context)
        input(code).setText("12")
        code.parts().filterIsInstance<TextLink>().single().performClick()
        assertEquals(listOf("a@b.c"), requested)

        requestEnded(AccountResult.Done(Unit))
        assertEquals("", input(code).text.toString())
    }

    @Test
    fun aCodeFormBuiltAgainDoesNotSendTheCodeByItself() = onMain {
        code.view(context)
        input(code).setText("111111")
        signInEnded(AccountResult.Refused(401, "Wrong or expired code"))
        val views = code.viewState() ?: error("no view state")

        val again = EmailCodeScreen("email_code", { theme }, clock, "a@b.c", { e, c, _ -> tried += e to c }, requestCode, { })
        again.restoreViewState(views)
        again.view(context)

        assertEquals(1, tried.size)
    }

    @Test
    fun theCodeFormIsBuiltAgainForItsEmail() {
        val state = Bundle().also(code::save)
        assertEquals("a@b.c", EmailCodeScreen.emailOf(state))
        assertEquals(null, EmailCodeScreen.emailOf(Bundle()))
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
