package com.alhaq.amniquest.auth

import android.content.Context
import com.alhaq.amniquest.app.screens.account.formatAuthErrorMessage
import com.alhaq.amniquest.backed.repositories.UserRepository
import com.alhaq.amniquest.backed.triggerProfileSync
import com.alhaq.amniquest.core.Supabase
import com.alhaq.amniquest.core.core.utils.AppDiagnosticLogger
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.Google
import io.github.jan.supabase.auth.providers.builtin.IDToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object GoogleSupabaseAuthHelper {

    /**
     * Enforces email consistency when linking a Google Account to an existing signed-in Amni Account.
     * Returns null if consistent, or a user-facing error message if mismatched.
     */
    fun validateGoogleLinkEmailConsistency(signedInEmail: String?, googleEmail: String): String? {
        val existing = signedInEmail?.trim().orEmpty()
        val chosen = googleEmail.trim()
        if (chosen.isBlank()) {
            return "Google account did not return an email address."
        }
        if (existing.isNotBlank() && !existing.equals(chosen, ignoreCase = true)) {
            return "Please select the Google account matching your signed-in email ($existing)."
        }
        return null
    }

    suspend fun signInWithGoogle(
        activityContext: Context,
        provider: GoogleAuthProvider,
        userRepository: UserRepository
    ): Result<String> {
        if (!provider.isSupported) {
            return Result.failure(UnsupportedOperationException("Google Sign-In is only available on Google Play."))
        }
        return when (val credResult = provider.requestGoogleIdToken(activityContext)) {
            is GoogleAuthResult.Cancelled -> Result.failure(CancellationError())
            is GoogleAuthResult.Error -> Result.failure(IllegalStateException(credResult.message))
            is GoogleAuthResult.Success -> {
                val cred = credResult.credential
                try {
                    withContext(Dispatchers.IO) {
                        Supabase.supabase.auth.signInWith(IDToken) {
                            this.provider = Google
                            this.idToken = cred.idToken
                            this.nonce = cred.rawNonce
                        }
                        val user = Supabase.supabase.auth.currentUserOrNull()
                        val userId = user?.id.orEmpty()
                        if (userId.isBlank()) {
                            error("Failed to retrieve user identifier after Google sign-in")
                        }
                        val resolvedEmail = user?.email?.takeIf { it.isNotBlank() } ?: cred.email
                        if (userRepository.userInfo.full_name.isBlank() && !cred.displayName.isNullOrBlank()) {
                            userRepository.userInfo.full_name = cred.displayName
                        }
                        userRepository.onAuthenticationSuccess(userId, resolvedEmail)
                        userRepository.setLinkedGoogleEmail(resolvedEmail)
                        Result.success(resolvedEmail)
                    }
                } catch (e: Exception) {
                    AppDiagnosticLogger.logError("GoogleAuth", "Supabase Google sign-in failed", e)
                    Result.failure(IllegalStateException(formatAuthErrorMessage(e)))
                }
            }
        }
    }

    suspend fun linkWithGoogle(
        activityContext: Context,
        provider: GoogleAuthProvider,
        userRepository: UserRepository
    ): Result<String> {
        if (!provider.isSupported) {
            return Result.failure(UnsupportedOperationException("Google Account linking is only available on Google Play."))
        }
        val sessionId = withContext(Dispatchers.IO) { Supabase.awaitSession() }
        if (userRepository.userInfo.isAnonymous || sessionId.isNullOrBlank()) {
            return Result.failure(IllegalStateException("Please sign in to your Amni Account first."))
        }
        val signedInEmail = Supabase.supabase.auth.currentUserOrNull()?.email

        return when (val credResult = provider.requestGoogleIdToken(activityContext)) {
            is GoogleAuthResult.Cancelled -> Result.failure(CancellationError())
            is GoogleAuthResult.Error -> Result.failure(IllegalStateException(credResult.message))
            is GoogleAuthResult.Success -> {
                val cred = credResult.credential
                val mismatch = validateGoogleLinkEmailConsistency(signedInEmail, cred.email)
                if (mismatch != null) {
                    provider.signOutGoogle(activityContext)
                    return Result.failure(IllegalArgumentException(mismatch))
                }
                try {
                    withContext(Dispatchers.IO) {
                        Supabase.supabase.auth.signInWith(IDToken) {
                            this.provider = Google
                            this.idToken = cred.idToken
                            this.nonce = cred.rawNonce
                        }
                        val resolvedEmail = Supabase.supabase.auth.currentUserOrNull()?.email?.takeIf { it.isNotBlank() }
                            ?: cred.email
                        if (userRepository.userInfo.full_name.isBlank() && !cred.displayName.isNullOrBlank()) {
                            userRepository.userInfo.full_name = cred.displayName
                            userRepository.saveUserInfo(isSetLastUpdated = true)
                        }
                        userRepository.setLinkedGoogleEmail(resolvedEmail)
                        triggerProfileSync(activityContext.applicationContext, isFirstLoginSync = false)
                        Result.success(resolvedEmail)
                    }
                } catch (e: Exception) {
                    AppDiagnosticLogger.logError("GoogleAuth", "Supabase Google link failed", e)
                    Result.failure(IllegalStateException(formatAuthErrorMessage(e)))
                }
            }
        }
    }

    class CancellationError : Exception("Cancelled")
}
