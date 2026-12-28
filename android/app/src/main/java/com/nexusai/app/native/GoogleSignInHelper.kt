package com.nexusai.app.native

import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.nexusai.app.BuildConfig

object GoogleSignInHelper {
    fun isConfigured(): Boolean = BuildConfig.GOOGLE_WEB_CLIENT_ID.isNotBlank()

    suspend fun getGoogleIdToken(activityContext: Context): String {
        val clientId = BuildConfig.GOOGLE_WEB_CLIENT_ID
        if (clientId.isBlank()) {
            throw IllegalStateException(
                "Add GOOGLE_WEB_CLIENT_ID to android/local.properties (or use Email sign-in)."
            )
        }
        val credentialManager = CredentialManager.create(activityContext)
        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(false)
            .setServerClientId(clientId)
            .build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()
        val result = credentialManager.getCredential(activityContext, request)
        val googleCred = GoogleIdTokenCredential.createFrom(result.credential.data)
        return googleCred.idToken
    }
}
