package com.nexusai.app.native

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.nexusai.app.BuildConfig

object GoogleSignInHelper {
    fun isConfigured(): Boolean = BuildConfig.GOOGLE_WEB_CLIENT_ID.isNotBlank()

    private fun Context.findActivity(): Activity? {
        var ctx: Context? = this
        while (ctx is ContextWrapper) {
            if (ctx is Activity) return ctx
            ctx = ctx.baseContext
        }
        return null
    }

    private fun formatCancelError(e: GetCredentialCancellationException): String {
        val raw = (e.errorMessage?.toString() ?: e.message.orEmpty()).trim()
        // Play Services often reports SHA-1 / OAuth DEVELOPER_ERROR as CancellationException.
        return if (raw.isNotBlank() && !raw.equals("activity is cancelled by the user.", true)) {
            "Google sign-in failed: $raw"
        } else {
            "Google sign-in was cancelled. (If you didn't cancel, verify this APK's SHA-1 is added in Firebase Console.)"
        }
    }

    suspend fun getGoogleIdToken(context: Context): String {
        val clientId = BuildConfig.GOOGLE_WEB_CLIENT_ID
        if (clientId.isBlank()) {
            throw IllegalStateException(
                "Add GOOGLE_WEB_CLIENT_ID to android/local.properties (or use Email sign-in)."
            )
        }
        val activity = context.findActivity()
            ?: throw IllegalStateException("Could not open Google sign-in from this screen.")
        val credentialManager = CredentialManager.create(activity)

        val signInWithGoogle = GetSignInWithGoogleOption.Builder(clientId).build()
        val primaryRequest = GetCredentialRequest.Builder()
            .addCredentialOption(signInWithGoogle)
            .build()

        return try {
            val result = credentialManager.getCredential(activity, primaryRequest)
            GoogleIdTokenCredential.createFrom(result.credential.data).idToken
        } catch (e: GetCredentialCancellationException) {
            throw IllegalStateException(formatCancelError(e))
        } catch (_: NoCredentialException) {
            val fallbackOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(false)
                .setServerClientId(clientId)
                .build()
            val fallbackRequest = GetCredentialRequest.Builder()
                .addCredentialOption(fallbackOption)
                .build()
            try {
                val result = credentialManager.getCredential(activity, fallbackRequest)
                GoogleIdTokenCredential.createFrom(result.credential.data).idToken
            } catch (cancel: GetCredentialCancellationException) {
                throw IllegalStateException(formatCancelError(cancel))
            } catch (_: NoCredentialException) {
                throw IllegalStateException(
                    "Google account unavailable. Make sure a Google account is signed in on this phone and this APK's SHA-1 is added in Firebase Console (com.nexusai.app), or use Email sign-in."
                )
            }
        }
    }
}
