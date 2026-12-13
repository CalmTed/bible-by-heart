package com.calmted.biblebyheart.account

import android.view.View
import com.calmted.biblebyheart.DeviceTestRunner
import com.calmted.biblebyheart.ui.kit.Input
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.theme.Theme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Each field of the form tells autofill what it takes, so a saved email never fills the user name. */
class RegisterScreenDeviceTest {
    private val context = DeviceTestRunner.appContext
    private val theme = Theme.of(context)

    @Test
    fun theUserNameEmailAndPasswordsAreHintedForAutofill() {
        val screen = RegisterScreen("register", { theme }, FrameClock({}, { 0L }), { _, _, _, _ -> }, {}, {}, {})
        screen.view(context)

        val fields = screen.parts().filterIsInstance<Input>()

        assertEquals(4, fields.size)
        assertEquals(listOf(View.AUTOFILL_HINT_USERNAME), fields[0].autofillHints?.toList())
        assertEquals(listOf(View.AUTOFILL_HINT_EMAIL_ADDRESS), fields[1].autofillHints?.toList())
        // The platform adds its own password hint to a password field, so the check is that ours is there.
        assertTrue(fields[2].autofillHints.orEmpty().contains(View.AUTOFILL_HINT_PASSWORD))
        assertTrue(fields[3].autofillHints.orEmpty().contains(View.AUTOFILL_HINT_PASSWORD))
    }
}
