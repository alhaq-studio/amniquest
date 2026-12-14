package com.alhaq.amniquest.core.utils

import com.alhaq.amniquest.testutil.InMemorySharedPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SupervisionManagerTest {

    @Test
    fun `pin hash uses v3 PBKDF2 600000 format and verifies accurately`() {
        val prefs = InMemorySharedPreferences()
        val store = SupervisionStore(prefs)

        store.setPin("258914")
        val raw = prefs.getString("pin_hash", null) ?: error("pin_hash missing")
        val parts = raw.split('$')
        assertEquals(4, parts.size)
        assertEquals("v3", parts[0])
        assertEquals("600000", parts[1])
        assertTrue(parts[2].isNotBlank())
        assertTrue(parts[3].isNotBlank())

        assertEquals(PinVerifyResult.Verified, store.verifyPin("258914"))
        assertTrue(store.verifyPin("000000") is PinVerifyResult.InvalidPin)
    }

    @Test
    fun `five failed pin attempts trigger exponential lockout`() {
        var nowMs = 1_000_000L
        val prefs = InMemorySharedPreferences()
        // Use smaller iteration count here so repeated test invocations stay fast; format is tested above.
        val store = SupervisionStore(prefs, clockMs = { nowMs }, iterations = 1_000)

        store.setPin("123456")

        for (attempt in 1..4) {
            val res = store.verifyPin("999999")
            assertEquals(PinVerifyResult.InvalidPin(5 - attempt), res)
        }

        // 5th failure triggers 30s lockout
        val fifth = store.verifyPin("999999")
        assertEquals(PinVerifyResult.LockedOut(30L), fifth)

        // Even the right PIN is blocked while locked out
        nowMs += 10_000L
        val duringLockout = store.verifyPin("123456")
        assertEquals(PinVerifyResult.LockedOut(20L), duringLockout)

        // After 30s passes, a 6th wrong attempt doubles lockout to 60s
        nowMs += 25_000L
        val sixthWrong = store.verifyPin("888888")
        assertEquals(PinVerifyResult.LockedOut(60L), sixthWrong)

        // After 60s passes, valid PIN unlocks and resets attempts
        nowMs += 61_000L
        assertEquals(PinVerifyResult.Verified, store.verifyPin("123456"))
        assertFalse(store.getState().isLockedOut)
    }

    @Test
    fun `under consent age or supervised mode forces username invites off and blocks cloud hub`() {
        val prefs = InMemorySharedPreferences()
        val store = SupervisionStore(prefs)

        assertFalse(store.getState().allowUsernameInvites)
        store.setAllowUsernameInvites(true)
        assertTrue(store.getState().allowUsernameInvites)
        assertFalse(store.isCloudCommunityBlocked())

        store.recordAgeGate(isUnderConsentAge = true)
        val underAgeState = store.getState()
        assertTrue(underAgeState.ageGateCompleted)
        assertTrue(underAgeState.isUnderConsentAge)
        assertTrue(underAgeState.isSupervised)
        assertFalse(underAgeState.allowUsernameInvites)
        assertTrue(underAgeState.isCloudCommunityBlocked)

        // Attempting to re-enable username invites stays blocked
        store.setAllowUsernameInvites(true)
        assertFalse(store.getState().allowUsernameInvites)
    }

    @Test
    fun `global community notifications mute defaults false and persists`() {
        val prefs = InMemorySharedPreferences()
        val store = SupervisionStore(prefs)

        assertFalse(store.getState().globalCommunityNotificationsMuted)
        store.setGlobalCommunityNotificationsMuted(true)
        assertTrue(store.getState().globalCommunityNotificationsMuted)
        store.setGlobalCommunityNotificationsMuted(false)
        assertFalse(store.getState().globalCommunityNotificationsMuted)
    }

    @Test
    fun `allow official circles defaults true even when supervised and persists`() {
        val prefs = InMemorySharedPreferences()
        val store = SupervisionStore(prefs)

        assertTrue(store.getState().allowOfficialCircles)

        store.recordAgeGate(isUnderConsentAge = true)
        assertTrue(store.getState().isCloudCommunityBlocked)
        assertTrue(store.getState().allowOfficialCircles)

        store.setAllowOfficialCircles(false)
        assertFalse(store.getState().allowOfficialCircles)
        assertTrue(store.getState().isCloudCommunityBlocked)

        store.setAllowOfficialCircles(true)
        assertTrue(store.getState().allowOfficialCircles)
        assertTrue(store.getState().isCloudCommunityBlocked)
    }
}
