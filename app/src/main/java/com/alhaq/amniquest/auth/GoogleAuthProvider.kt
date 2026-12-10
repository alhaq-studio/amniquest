package com.alhaq.amniquest.auth

import android.content.Context

data class GoogleAccountCredential(
    val idToken: String,
    val email: String,
    val displayName: String? = null,
    val rawNonce: String? = null
)

sealed class GoogleAuthResult {
    data class Success(val credential: GoogleAccountCredential) : GoogleAuthResult()
    data object Cancelled : GoogleAuthResult()
    data class Error(val message: String) : GoogleAuthResult()
}

interface GoogleAuthProvider {
    val isSupported: Boolean
    suspend fun requestGoogleIdToken(activityContext: Context): GoogleAuthResult
    suspend fun signOutGoogle(context: Context)
}
