package com.alhaq.amniquest.core.utils.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import com.alhaq.amniquest.core.utils.reminder.NotificationScheduler
import com.alhaq.amniquest.backed.repositories.QuestRepository

/**
 * A BroadcastReceiver that listens for device boot completion and package replacement events.
 * Its purpose is to reschedule all previously set alarms, as alarms are cleared by the system
 * when the device restarts or the app is updated/reinstalled.
 *
 * Dependencies are resolved through a Hilt EntryPoint at receive time. Kotlin cannot call the
 * abstract BroadcastReceiver.onReceive via super, so field injection with @AndroidEntryPoint
 * left the repository uninitialized and crashed the app on every install/boot.
 */
class BootReceiver : BroadcastReceiver() {

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface BootReceiverEntryPoint {
        fun questRepository(): QuestRepository
    }

    override fun onReceive(context: Context?, intent: Intent?) {
        if (intent?.action == Intent.ACTION_BOOT_COMPLETED ||
            intent?.action == Intent.ACTION_MY_PACKAGE_REPLACED ||
            intent?.action == Intent.ACTION_TIME_CHANGED ||
            intent?.action == Intent.ACTION_TIMEZONE_CHANGED
        ) {
            context?.let {
                Log.d("BootReceiver", "Device booted or package replaced. Attempting to reschedule reminders...")
                val questRepository = EntryPointAccessors
                    .fromApplication(it.applicationContext, BootReceiverEntryPoint::class.java)
                    .questRepository()
                NotificationScheduler(it, questRepository).reloadAllReminders()
            }
        }
    }
}
