package com.alhaq.amniquest.core.core.utils.managers

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SystemSafetyAllowlistTest {

    private val installedApps = setOf(
        "com.alhaq.amniquest",
        "android",
        "com.android.settings",
        "com.android.systemui",
        "com.android.emergency",
        "com.google.android.apps.safetyhub",
        "com.google.android.dialer",
        "com.google.android.apps.messaging",
        "com.google.android.deskclock",
        "com.google.android.inputmethod.latin",
        "com.instagram.android",
        "com.zhiliaoapp.musically",
        "com.google.android.youtube",
        "com.reddit.frontpage",
        "com.spotify.music"
    )

    private val protectedApps = setOf(
        "com.alhaq.amniquest",
        "android",
        "com.android.settings",
        "com.android.systemui",
        "com.android.emergency",
        "com.google.android.apps.safetyhub",
        "com.google.android.dialer",
        "com.google.android.apps.messaging",
        "com.google.android.deskclock",
        "com.google.android.inputmethod.latin"
    )

    @Test
    fun blockScope_fromString_handlesValidAndLegacyStrings() {
        assertEquals(QuestBlockScope.DISTRACTIONS_ONLY, QuestBlockScope.fromString(null))
        assertEquals(QuestBlockScope.DISTRACTIONS_ONLY, QuestBlockScope.fromString("unknown"))
        assertEquals(QuestBlockScope.CUSTOM_LIST, QuestBlockScope.fromString("CUSTOM_LIST"))
        assertEquals(QuestBlockScope.ALL_NON_ESSENTIAL, QuestBlockScope.fromString("all_non_essential"))
    }

    @Test
    fun knownEssentialPackages_alwaysRecognizedAsProtected() {
        assertTrue(SystemSafetyAllowlist.isKnownEssentialPackageName("android"))
        assertTrue(SystemSafetyAllowlist.isKnownEssentialPackageName("com.android.settings"))
        assertTrue(SystemSafetyAllowlist.isKnownEssentialPackageName("com.android.systemui"))
        assertTrue(SystemSafetyAllowlist.isKnownEssentialPackageName("com.android.emergency"))
        assertTrue(SystemSafetyAllowlist.isKnownEssentialPackageName("com.google.android.dialer"))
        assertTrue(SystemSafetyAllowlist.isKnownEssentialPackageName("com.google.android.apps.messaging"))
        assertTrue(SystemSafetyAllowlist.isKnownEssentialPackageName("com.samsung.android.dialer"))
        assertTrue(SystemSafetyAllowlist.isKnownEssentialPackageName("com.alhaq.amniquest", ownPackageName = "com.alhaq.amniquest"))

        assertFalse(SystemSafetyAllowlist.isKnownEssentialPackageName("com.instagram.android"))
        assertFalse(SystemSafetyAllowlist.isKnownEssentialPackageName("com.google.android.youtube"))
    }

    @Test
    fun allNonEssentialScope_blocksOnlyUserAppsAndNeverEssentialPackages() {
        val blocked = SystemSafetyAllowlist.computeBlockedPackagesForScope(
            scope = QuestBlockScope.ALL_NON_ESSENTIAL,
            globalDistractions = setOf("com.instagram.android"),
            customBlockedPackages = emptySet(),
            installedPackages = installedApps,
            protectedPackages = protectedApps
        )

        assertEquals(
            setOf(
                "com.instagram.android",
                "com.zhiliaoapp.musically",
                "com.google.android.youtube",
                "com.reddit.frontpage",
                "com.spotify.music"
            ),
            blocked
        )
        protectedApps.forEach { essential ->
            assertFalse("Essential package $essential must never be blocked", essential in blocked)
        }
    }

    @Test
    fun customListAndDistractionsOnly_stripProtectedPackagesEvenIfExplicitlyListed() {
        val maliciousCustomList = setOf(
            "com.instagram.android",
            "com.android.settings",
            "com.google.android.dialer",
            "com.android.emergency",
            "com.alhaq.amniquest"
        )

        val customBlocked = SystemSafetyAllowlist.computeBlockedPackagesForScope(
            scope = QuestBlockScope.CUSTOM_LIST,
            globalDistractions = setOf("com.google.android.youtube"),
            customBlockedPackages = maliciousCustomList,
            installedPackages = installedApps,
            protectedPackages = protectedApps
        )
        assertEquals(setOf("com.instagram.android"), customBlocked)

        val distractionBlocked = SystemSafetyAllowlist.computeBlockedPackagesForScope(
            scope = QuestBlockScope.DISTRACTIONS_ONLY,
            globalDistractions = maliciousCustomList + "com.reddit.frontpage",
            customBlockedPackages = emptySet(),
            installedPackages = installedApps,
            protectedPackages = protectedApps
        )
        assertEquals(setOf("com.instagram.android", "com.reddit.frontpage"), distractionBlocked)
    }
}
