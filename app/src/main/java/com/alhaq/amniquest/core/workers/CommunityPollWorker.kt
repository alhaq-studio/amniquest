package com.alhaq.amniquest.core.workers

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.alhaq.amniquest.MainActivity
import com.alhaq.amniquest.R
import com.alhaq.amniquest.backed.repositories.CommunityRepositoryEntryPoint
import com.alhaq.amniquest.core.utils.SupervisionManager
import dagger.hilt.android.EntryPointAccessors

/**
 * 100% FOSS periodic WorkManager worker (no GMS/FCM) that flushes queued quest check-ins
 * and posts local notifications for unseen accountability nudges, invitations, and quest
 * recommendations when not muted globally or per group.
 */
class CommunityPollWorker(
    context: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(context, workerParams) {

    companion object {
        private const val POLL_PREFS = "community_poll_prefs"
        private const val KEY_LAST_SEEN_NUDGE_ISO = "last_seen_nudge_iso"
        private const val KEY_LAST_SEEN_REC_ISO = "last_seen_rec_iso"
        private const val CHANNEL_ID = "community_hub_alerts"
        private const val NOTIFICATION_ID = 48193
    }

    override suspend fun doWork(): Result {
        return try {
            val repo = EntryPointAccessors.fromApplication(
                applicationContext,
                CommunityRepositoryEntryPoint::class.java
            ).communityRepository()

            if (!repo.isCloudCommunityReady(applicationContext)) {
                return Result.success()
            }

            repo.flushPendingOutbox(applicationContext)

            val sup = SupervisionManager.getState(applicationContext)
            if (sup.globalCommunityNotificationsMuted) {
                return Result.success()
            }

            val prefs = applicationContext.getSharedPreferences(POLL_PREFS, Context.MODE_PRIVATE)
            val lastNudgeIso = prefs.getString(KEY_LAST_SEEN_NUDGE_ISO, null)
            val lastRecIso = prefs.getString(KEY_LAST_SEEN_REC_ISO, null)

            val summary = repo.pollUnseenNotifications(
                context = applicationContext,
                lastSeenNudgeIso = lastNudgeIso,
                lastSeenRecIso = lastRecIso
            ).getOrElse {
                Log.w("CommunityPollWorker", "Poll skipped: ${it.message}")
                return Result.success()
            }

            if (summary.unseenNudgeCount > 0 ||
                summary.unseenRecommendationCount > 0 ||
                summary.pendingInvitationCount > 0
            ) {
                postLocalNotification(
                    nudgeCount = summary.unseenNudgeCount,
                    recCount = summary.unseenRecommendationCount,
                    inviteCount = summary.pendingInvitationCount
                )
            }

            prefs.edit().apply {
                summary.latestNudgeAt?.let { putString(KEY_LAST_SEEN_NUDGE_ISO, it) }
                summary.latestRecAt?.let { putString(KEY_LAST_SEEN_REC_ISO, it) }
                apply()
            }

            Result.success()
        } catch (e: Exception) {
            Log.w("CommunityPollWorker", "Community poll failed: ${e.message}")
            Result.retry()
        }
    }

    private fun postLocalNotification(
        nudgeCount: Int,
        recCount: Int,
        inviteCount: Int
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                applicationContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Community Hub Alerts",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Notifications for accountability nudges, invitations, and quest recommendations."
        }
        manager.createNotificationChannel(channel)

        val parts = mutableListOf<String>()
        if (inviteCount > 0) parts += "$inviteCount group invitation(s)"
        if (nudgeCount > 0) parts += "$nudgeCount encouragement nudge(s)"
        if (recCount > 0) parts += "$recCount recommended quest(s)"
        val body = "You have ${parts.joinToString(", ")} in Community Hub."

        val openIntent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            applicationContext,
            NOTIFICATION_ID,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_streak)
            .setContentTitle("AmniQuest Community Hub")
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()

        manager.notify(NOTIFICATION_ID, notification)
    }
}
