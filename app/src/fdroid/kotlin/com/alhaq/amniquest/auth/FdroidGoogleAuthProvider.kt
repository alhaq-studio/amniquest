package com.alhaq.amniquest.auth

import android.content.Context
import javax.inject.Inject
import javax.inject.Singleton

/**
 * FOSS clean-room stub for F-Droid builds: zero Google Play Services dependencies.
 */
@Singleton
class FdroidGoogleAuthProvider @Inject constructor() : GoogleAuthProvider {
    override val isSupported: Boolean = false

    override suspend fun requestGoogleIdToken(activityContext: Context): GoogleAuthResult {
        return GoogleAuthResult.Error("Google Sign-In is only available in the Google Play edition.")
    }

    override suspend fun signOutGoogle(context: Context) {
        // No-op in F-Droid build
    }
}
