package com.alhaq.amniquest.core.utils.reminder


import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.annotation.CallSuper
import androidx.core.app.NotificationCompat
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.alhaq.amniquest.MainActivity
import com.alhaq.amniquest.R
import com.alhaq.amniquest.backed.repositories.QuestRepository
import com.alhaq.amniquest.backed.repositories.StatsRepository
import com.alhaq.amniquest.backed.repositories.UserRepository
import com.alhaq.amniquest.core.core.utils.getCurrentDate
import com.alhaq.amniquest.data.BaseIntegrationId
import com.alhaq.amniquest.data.ReminderData
import com.alhaq.amniquest.data.StatsInfo
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import javax.inject.Inject

/**
 * A BroadcastReceiver that receives intents from AlarmManager when a scheduled reminder fires.
 * It's responsible for building and displaying the notification.
 */
abstract class HiltBroadcastReceiver : BroadcastReceiver() {
    @CallSuper
    override fun onReceive(context: Context, intent: Intent) {}
}

@AndroidEntryPoint(BroadcastReceiver::class)
class ReminderBroadcastReceiver : HiltBroadcastReceiver() {
    @Inject lateinit var questRepository: QuestRepository
    @Inject lateinit var statsRepository: StatsRepository
    @Inject lateinit var userRepository: UserRepository

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val reminderId = intent.getStringExtra(NotificationScheduler.EXTRA_REMINDER_ID) ?: ""
        val title = intent.getStringExtra(NotificationScheduler.EXTRA_REMINDER_TITLE) ?: "Reminder"
        val description = intent.getStringExtra(NotificationScheduler.EXTRA_REMINDER_DESCRIPTION)
            ?: "You have a new reminder."
        val action = intent.action

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                if (reminderId.isBlank()) {
                    Log.e("ReminderBroadcastReceiver", "Received intent with an invalid reminder ID.")
                    return@launch
                }
                val notificationManager =
                    context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                val notifId = NotificationScheduler.REMINDER_NOTIFICATION_ID_PREFIX + reminderId.hashCode()
                val scheduler = NotificationScheduler(context, questRepository)

                when (action) {
                    NotificationScheduler.ACTION_MARK_DONE -> {
                        val quest = questRepository.getQuestById(reminderId)
                        if (quest != null &&
                            quest.integration_id == BaseIntegrationId.SWIFT_MARK &&
                            quest.last_completed_on != getCurrentDate()
                        ) {
                            val updated = quest.copy(
                                last_completed_on = getCurrentDate(),
                                synced = false,
                                last_updated = System.currentTimeMillis()
                            )
                            questRepository.upsertQuest(updated)
                            statsRepository.upsertStats(
                                StatsInfo(
                                    id = UUID.randomUUID().toString(),
                                    quest_id = updated.id,
                                    user_id = userRepository.getUserId()
                                )
                            )
                            scheduler.cancelReminder(reminderId.hashCode())
                            generateQuestReminder(context, updated)
                        }
                        notificationManager.cancel(notifId)
                    }
                    NotificationScheduler.ACTION_SNOOZE_15M -> {
                        notificationManager.cancel(notifId)
                        val snoozeMillis = System.currentTimeMillis() + 15 * 60_000L
                        val snoozeDate = SimpleDateFormat("yyyyMMdd", Locale.getDefault()).format(Date(snoozeMillis))
                        scheduler.scheduleReminder(
                            ReminderData(
                                quest_id = reminderId,
                                timeMillis = snoozeMillis,
                                title = title,
                                description = description,
                                date = snoozeDate,
                                count = 1
                            )
                        )
                    }
                    else -> {
                        val quest = questRepository.getQuestById(reminderId)
                        withContext(Dispatchers.Main) {
                            if (quest != null) {
                                val isNotCompleted = quest.last_completed_on != getCurrentDate()
                                generateQuestReminder(context, quest)
                                if (isNotCompleted) {
                                    showNotification(
                                        context = context,
                                        reminderId = reminderId,
                                        title = title,
                                        description = description,
                                        isSwiftMark = quest.integration_id == BaseIntegrationId.SWIFT_MARK
                                    )
                                    Log.d("ReminderBroadcastReceiver", "Received alarm for reminder ID: $reminderId, Title: '$title'")
                                }
                            }
                        }
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    /**
     * Builds and displays the actual notification.
     * @param context The application context.
     * @param reminderId The unique ID of the reminder.
     * @param title The title of the notification.
     * @param description The body text of the notification.
     */
    private fun showNotification(
        context: Context,
        reminderId: String,
        title: String,
        description: String,
        isSwiftMark: Boolean = false
    ) {
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager


        val mainActivityIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }.putExtra("quest_id", reminderId)
        val pendingIntent = PendingIntent.getActivity(
            context,
            reminderId.hashCode(),
            mainActivityIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val snoozeIntent = Intent(context, ReminderBroadcastReceiver::class.java).apply {
            action = NotificationScheduler.ACTION_SNOOZE_15M
            putExtra(NotificationScheduler.EXTRA_REMINDER_ID, reminderId)
            putExtra(NotificationScheduler.EXTRA_REMINDER_TITLE, title)
            putExtra(NotificationScheduler.EXTRA_REMINDER_DESCRIPTION, description)
        }
        val snoozePendingIntent = PendingIntent.getBroadcast(
            context,
            (reminderId + "_snooze").hashCode(),
            snoozeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, NotificationScheduler.REMINDER_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(description)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setContentIntent(pendingIntent)
            .setGroup(null)
            .setGroupSummary(false)
            .setAutoCancel(true)
            .addAction(0, "Snooze 15m", snoozePendingIntent)

        if (isSwiftMark) {
            val doneIntent = Intent(context, ReminderBroadcastReceiver::class.java).apply {
                action = NotificationScheduler.ACTION_MARK_DONE
                putExtra(NotificationScheduler.EXTRA_REMINDER_ID, reminderId)
                putExtra(NotificationScheduler.EXTRA_REMINDER_TITLE, title)
                putExtra(NotificationScheduler.EXTRA_REMINDER_DESCRIPTION, description)
            }
            val donePendingIntent = PendingIntent.getBroadcast(
                context,
                (reminderId + "_done").hashCode(),
                doneIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(0, "Mark Done", donePendingIntent)
        }

        notificationManager.notify(
            NotificationScheduler.REMINDER_NOTIFICATION_ID_PREFIX + reminderId.hashCode(),
            builder.build()
        )
        Log.d("ReminderBroadcastReceiver", "Notification displayed for ID: $reminderId.")
    }
}