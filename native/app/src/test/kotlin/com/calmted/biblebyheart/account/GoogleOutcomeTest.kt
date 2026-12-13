package com.calmted.biblebyheart.account

import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialInterruptedException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.GetCredentialUnknownException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class GoogleOutcomeTest {
    @Test
    fun closingGooglesSheetSaysNothing() {
        val outcome = GoogleSignIn.outcomeOf(GetCredentialCancellationException())

        assertEquals(GoogleOutcome.CANCELLED, outcome)
        assertNull(outcome.notice)
    }

    @Test
    fun aPhoneWithoutAGoogleAccountOrGoogleItselfIsToldSo() {
        assertEquals(GoogleOutcome.NO_ACCOUNT, GoogleSignIn.outcomeOf(NoCredentialException()))
        assertEquals(GoogleOutcome.NOT_ON_PHONE, GoogleSignIn.outcomeOf(GetCredentialProviderConfigurationException()))
        assertEquals(GoogleOutcome.NOT_ON_PHONE, GoogleSignIn.outcomeOf(GetCredentialUnsupportedException()))
    }

    @Test
    fun anyOtherFailureOfTheSheetIsNoToken() {
        assertEquals(GoogleOutcome.NO_TOKEN, GoogleSignIn.outcomeOf(GetCredentialUnknownException()))
        assertEquals(GoogleOutcome.NO_TOKEN, GoogleSignIn.outcomeOf(GetCredentialInterruptedException()))
    }

    @Test
    fun theServersPartEndsInItsOwnNotice() {
        assertEquals(GoogleOutcome.SIGNED_IN, GoogleOutcome.of(AccountResult.Done(Unit)))
        listOf(400, 401, 500, 502, 503).forEach {
            assertEquals(GoogleOutcome.REFUSED, GoogleOutcome.of(AccountResult.Refused(it, "")))
        }
        assertEquals(GoogleOutcome.LIMITED, GoogleOutcome.of(AccountResult.Refused(429, "")))
        assertEquals(GoogleOutcome.NO_ANSWER, GoogleOutcome.of(AccountResult.Unavailable("offline")))
    }

    @Test
    fun everyFailureButAClosedSheetIsExplained() {
        GoogleOutcome.entries
            .filter { it != GoogleOutcome.SIGNED_IN && it != GoogleOutcome.CANCELLED }
            .forEach { assertNotNull(it.name, it.notice) }
    }
}
