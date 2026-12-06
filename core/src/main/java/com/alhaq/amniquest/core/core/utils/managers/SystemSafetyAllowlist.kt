package com.alhaq.amniquest.core.core.utils.managers

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.provider.AlarmClock
import android.provider.ContactsContract
import android.provider.MediaStore
import android.provider.Settings
import android.provider.Telephony
import android.telecom.TelecomManager

enum class QuestBlockScope {
    DISTRACTIONS_ONLY,
    CUSTOM_LIST,
    ALL_NON_ESSENTIAL;

    companion object {
        fun fromString(raw: String?): QuestBlockScope {
            return entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: DISTRACTIONS_ONLY
        }
    }
}

/**
 * Immutable safety allowlist ensuring critical system, emergency, communication,
 * settings, and utility packages can NEVER be blocked by any Hard-Lock or Deep Focus policy.
 */
object SystemSafetyAllowlist {

    private val HARDCODED_ESSENTIAL_PACKAGES = setOf(
        "android",
        "com.android.systemui",
        "com.android.settings",
        "com.android.phone",
        "com.android.server.telecom",
        "com.android.dialer",
        "com.google.android.dialer",
        "com.samsung.android.dialer",
        "com.samsung.android.incallui",
        "com.android.mms",
        "com.google.android.apps.messaging",
        "com.samsung.android.messaging",
        "com.android.emergency",
        "com.android.cellbroadcastreceiver",
        "com.google.android.cellbroadcastreceiver",
        "com.google.android.apps.safetyhub",
        "com.android.deskclock",
        "com.google.android.deskclock",
        "com.sec.android.app.clockpackage",
        "com.android.contacts",
        "com.google.android.contacts",
        "com.samsung.android.app.contacts",
        "com.android.camera",
        "com.android.camera2",
        "com.sec.android.app.camera",
        "com.google.android.GoogleCamera",
        "com.android.permissioncontroller",
        "com.google.android.permissioncontroller",
        "com.android.packageinstaller",
        "com.google.android.packageinstaller"
    )

    private val ESSENTIAL_PREFIXES = listOf(
        "com.android.providers.",
        "com.android.inputmethod.",
        "com.google.android.inputmethod.",
        "com.samsung.android.honeyboard"
    )

    fun isKnownEssentialPackageName(packageName: String, ownPackageName: String = ""): Boolean {
        if (packageName.isBlank()) return true
        if (ownPackageName.isNotBlank() && packageName == ownPackageName) return true
        if (packageName in HARDCODED_ESSENTIAL_PACKAGES) return true
        if (ESSENTIAL_PREFIXES.any { packageName.startsWith(it) }) return true
        return false
    }

    fun getProtectedPackages(context: Context): Set<String> {
        val protectedSet = HashSet<String>(HARDCODED_ESSENTIAL_PACKAGES)
        protectedSet.add(context.packageName)

        // Default dialer & SMS
        runCatching {
            val telecom = context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
            telecom?.defaultDialerPackage?.let { if (it.isNotBlank()) protectedSet.add(it) }
        }
        runCatching {
            Telephony.Sms.getDefaultSmsPackage(context)?.let { if (it.isNotBlank()) protectedSet.add(it) }
        }

        // Enabled keyboards / IMEs
        runCatching {
            protectedSet.addAll(getKeyboards(context))
        }

        // Default system handlers for Settings, Dial, SMS, Alarms, Contacts, Camera
        val pm = context.packageManager
        val essentialIntents = listOf(
            Intent(Settings.ACTION_SETTINGS),
            Intent(Intent.ACTION_DIAL),
            Intent(AlarmClock.ACTION_SHOW_ALARMS),
            Intent(Intent.ACTION_VIEW, ContactsContract.Contacts.CONTENT_URI),
            Intent(MediaStore.ACTION_IMAGE_CAPTURE)
        )
        essentialIntents.forEach { intent ->
            runCatching {
                pm.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY).forEach { info ->
                    info.activityInfo?.packageName?.let { protectedSet.add(it) }
                }
            }
        }

        // System / preinstalled core apps
        runCatching {
            pm.getInstalledApplications(0).forEach { appInfo ->
                val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0 ||
                    (appInfo.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
                if (isSystem) {
                    protectedSet.add(appInfo.packageName)
                }
            }
        }

        return protectedSet
    }

    fun isProtectedPackage(context: Context, packageName: String): Boolean {
        if (isKnownEssentialPackageName(packageName, context.packageName)) return true
        val pm = context.packageManager
        val isSystemApp = runCatching {
            val appInfo = pm.getApplicationInfo(packageName, 0)
            (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0 ||
                (appInfo.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
        }.getOrDefault(false)
        if (isSystemApp) return true

        val defaultDialer = runCatching {
            (context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager)?.defaultDialerPackage
        }.getOrNull()
        if (packageName == defaultDialer) return true

        val defaultSms = runCatching { Telephony.Sms.getDefaultSmsPackage(context) }.getOrNull()
        if (packageName == defaultSms) return true

        val keyboards = runCatching { getKeyboards(context) }.getOrDefault(emptySet())
        return packageName in keyboards
    }

    /**
     * Pure helper computing the final effective blocked packages set for a quest scope,
     * strictly subtracting [protectedPackages] and any known essential packages.
     */
    fun computeBlockedPackagesForScope(
        scope: QuestBlockScope,
        globalDistractions: Set<String>,
        customBlockedPackages: Set<String>,
        installedPackages: Set<String>,
        protectedPackages: Set<String>,
        ownPackageName: String = ""
    ): Set<String> {
        val rawCandidates = when (scope) {
            QuestBlockScope.DISTRACTIONS_ONLY -> globalDistractions
            QuestBlockScope.CUSTOM_LIST -> customBlockedPackages
            QuestBlockScope.ALL_NON_ESSENTIAL -> installedPackages
        }
        return rawCandidates.filterNot { pkg ->
            pkg in protectedPackages || isKnownEssentialPackageName(pkg, ownPackageName)
        }.toSet()
    }
}
