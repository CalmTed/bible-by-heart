package com.calmted.biblebyheart.account

import android.app.Activity
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.credentials.Credential
import androidx.credentials.CredentialManager
import androidx.credentials.CredentialManagerCallback
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.GetCredentialResponse
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException

/**
 * Google's own sign-in sheet, over [activity]. The only class that knows Credential Manager and
 * Google's library; the app sees a token or a [GoogleOutcome].
 */
class GoogleSignIn(private val activity: Activity) {
    /** What the sheet gave. */
    sealed interface Answer {
        /** The person chose an account: [idToken] proves it to the server, and only to it. */
        class Token(val idToken: String) : Answer

        data class Ended(val outcome: GoogleOutcome) : Answer
    }

    /** Opens the sheet; [onAnswer] hears how it ended on the main thread, once. */
    fun ask(onAnswer: (Answer) -> Unit) {
        val main = Handler(Looper.getMainLooper())
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(GetSignInWithGoogleOption.Builder(WEB_CLIENT_ID).build())
            .build()
        CredentialManager.create(activity).getCredentialAsync(
            activity, request, null, main::post,
            object : CredentialManagerCallback<GetCredentialResponse, GetCredentialException> {
                override fun onResult(result: GetCredentialResponse) = onAnswer(answerTo(result.credential))

                override fun onError(e: GetCredentialException) {
                    // The kind only: the message can name the account.
                    Log.w(LOG_TAG, "Google gave no token: ${e.type}")
                    onAnswer(Answer.Ended(outcomeOf(e)))
                }
            },
        )
    }

    companion object {
        private const val LOG_TAG = "GoogleSignIn"

        /** The server's id at Google, public: a token made for it is the only one the server takes. */
        private const val WEB_CLIENT_ID = "757662665848-elg8k8ltvtdo1veei10nsbk2aj6ukenc.apps.googleusercontent.com"

        private fun answerTo(credential: Credential): Answer {
            if (credential !is CustomCredential || credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                return Answer.Ended(GoogleOutcome.NO_TOKEN)
            }
            return try {
                Answer.Token(GoogleIdTokenCredential.createFrom(credential.data).idToken)
            } catch (unreadable: GoogleIdTokenParsingException) {
                Answer.Ended(GoogleOutcome.NO_TOKEN)
            }
        }

        /** What the form says when the sheet ended with [error]. */
        fun outcomeOf(error: GetCredentialException): GoogleOutcome = when (error) {
            is GetCredentialCancellationException -> GoogleOutcome.CANCELLED
            is NoCredentialException -> GoogleOutcome.NO_ACCOUNT
            is GetCredentialProviderConfigurationException, is GetCredentialUnsupportedException -> GoogleOutcome.NOT_ON_PHONE
            else -> GoogleOutcome.NO_TOKEN
        }
    }
}
