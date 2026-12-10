package com.alhaq.amniquest.auth

import android.content.Context
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.alhaq.amniquest.R
import com.alhaq.amniquest.core.core.utils.AppDiagnosticLogger
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import java.security.MessageDigest
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PlayGoogleAuthProvider @Inject constructor() : GoogleAuthProvider {
    override val isSupported: Boolean = true

    override suspend fun requestGoogleIdToken(activityContext: Context): GoogleAuthResult {
        return try {
            val webClientId = activityContext.getString(R.string.default_web_client_id).trim()
            if (webClientId.isBlank()) {
                return GoogleAuthResult.Error("Google Sign-In is not configured for this build.")
            }

            val rawNonce = UUID.randomUUID().toString()
            val hashedNonce = sha256Hex(rawNonce)

            val googleIdOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(false)
                .setServerClientId(webClientId)
                .setAutoSelectEnabled(false)
                .setNonce(hashedNonce)
                .build()

            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()

            val credentialManager = CredentialManager.create(activityContext)
            val result = credentialManager.getCredential(
                request = request,
                context = activityContext
            )

            val credential = result.credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
                GoogleAuthResult.Success(
                    GoogleAccountCredential(
                        idToken = googleIdTokenCredential.idToken,
                        email = googleIdTokenCredential.id,
                        displayName = googleIdTokenCredential.displayName,
                        rawNonce = rawNonce
                    )
                )
            } else {
                GoogleAuthResult.Error("Unexpected credential type returned by Google Sign-In.")
            }
        } catch (_: GetCredentialCancellationException) {
            GoogleAuthResult.Cancelled
        } catch (_: NoCredentialException) {
            GoogleAuthResult.Error("No Google account found on this device. Add a Google account in Android Settings and try again.")
        } catch (e: GetCredentialException) {
            AppDiagnosticLogger.logError("PlayGoogleAuthProvider", "Credential Manager error: ${e.type}", e)
            GoogleAuthResult.Error(e.message ?: "Google Sign-In failed.")
        } catch (e: Exception) {
            AppDiagnosticLogger.logError("PlayGoogleAuthProvider", "Google Sign-In exception", e)
            GoogleAuthResult.Error(e.message ?: "Google Sign-In failed.")
        }
    }

    override suspend fun signOutGoogle(context: Context) {
        runCatching {
            CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
        }
    }

    private fun sha256Hex(input: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }
}
