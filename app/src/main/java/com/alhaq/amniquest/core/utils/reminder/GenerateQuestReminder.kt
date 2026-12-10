package com.alhaq.amniquest.core.utils.reminder

import android.content.Context
import android.util.Log
import androidx.core.content.edit
import io.github.jan.supabase.auth.auth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import com.alhaq.amniquest.core.Supabase
import com.alhaq.amniquest.core.utils.managers.QuestHelper
import com.alhaq.amniquest.core.utils.reminder.streak.getLine
import com.alhaq.amniquest.data.CommonQuestInfo
import com.alhaq.amniquest.data.ReminderData
import com.alhaq.amniquest.data.ReminderDatabaseProvider
import com.alhaq.amniquest.core.core.utils.convertToDayOfWeek
import com.alhaq.amniquest.core.core.utils.getCurrentDate
import com.alhaq.amniquest.core.core.utils.unixToReadable
import java.io.BufferedReader
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.util.Calendar
import java.util.Locale
import kotlin.random.Random

private fun openingBody(quest: CommonQuestInfo): String =
    quest.instructions.trim().takeIf { it.isNotBlank() }?.take(120)
        ?: "Your scheduled window is open. Start with the 2-minute version."

private fun isReminderFaded(quest: CommonQuestInfo, context: Context): Boolean {
    val prefs = context.getSharedPreferences("reminder_prefs", Context.MODE_PRIVATE)
    return prefs.getBoolean("fade_reminders_${quest.id}", false)
}

private fun isInQuietHours(timeMillis: Long, context: Context): Boolean {
    val prefs = context.getSharedPreferences("reminder_prefs", Context.MODE_PRIVATE)
    if (!prefs.getBoolean("quiet_hours_enabled", true)) return false
    val quietStartMin = prefs.getInt("quiet_start_min", 22 * 60 + 30)
    val quietEndMin = prefs.getInt("quiet_end_min", 5 * 60)
    val cal = Calendar.getInstance().apply { this.timeInMillis = timeMillis }
    val minuteOfDay = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
    return if (quietStartMin < quietEndMin) {
        minuteOfDay in quietStartMin until quietEndMin
    } else {
        minuteOfDay >= quietStartMin || minuteOfDay < quietEndMin
    }
}

fun generateQuestReminder(context: Context, quest: CommonQuestInfo) {
    val dao = ReminderDatabaseProvider.getInstance(context).reminderDao()
    if (isReminderFaded(quest, context)) {
        CoroutineScope(Dispatchers.IO).launch {
            dao.deleteByQuestId(quest.id)
            NotificationScheduler(context).cancelReminder(quest.id.hashCode())
        }
        return
    }
    val userId = Supabase.supabase.auth.currentAccessTokenOrNull().toString()

    val sdf = SimpleDateFormat("yyyyMMdd", Locale.getDefault())
    val now = Calendar.getInstance()
    val today = sdf.format(now.time)

    fun getNextLine(): String? {
        val prefs = context.getSharedPreferences("quest_guilt_notif", Context.MODE_PRIVATE)
        val lastSent = prefs.getInt("last_sent", -1)
        var index = lastSent + 1
        var line = getLine(context, "quest_guilt.txt", index)
        if (line == null) { // restart from beginning
            index = 0
            line = getLine(context, "quest_guilt.txt", index)
        }
        prefs.edit(commit = true) { putInt("last_sent", index) }
        return line
    }

    fun isFuture(timeMillis: Long) = timeMillis > System.currentTimeMillis()
    suspend fun scheduleNextDayReminder() {
        val nextDayCal = Calendar.getInstance()

        // Keep adding days until we hit an allowed one
        do {
            nextDayCal.add(Calendar.DATE, 1)
            val nextDayEnum = nextDayCal.convertToDayOfWeek()
        } while (quest.selected_days.isNotEmpty() && nextDayEnum !in quest.selected_days)

        val nextDay = SimpleDateFormat("yyyyMMdd", Locale.getDefault()).format(nextDayCal.time)
        val nextLocalDate = LocalDate.of(
            nextDayCal.get(Calendar.YEAR),
            nextDayCal.get(Calendar.MONTH) + 1,
            nextDayCal.get(Calendar.DAY_OF_MONTH)
        )
        val (startMin, endMin) = QuestHelper.effectiveWindowMinutes(quest, nextLocalDate)
        val reminderTimeCal = Calendar.getInstance().apply {
            time = nextDayCal.time
            if (startMin == 0 && endMin >= 1440) {
                set(Calendar.HOUR_OF_DAY, Random.nextInt(7, 11))
                set(Calendar.MINUTE, Random.nextInt(0, 60))
            } else {
                set(Calendar.HOUR_OF_DAY, startMin / 60)
                set(Calendar.MINUTE, startMin % 60)
            }
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        val reminderTime = reminderTimeCal.timeInMillis

        val nextReminder = ReminderData(
            quest_id = quest.id,
            timeMillis = reminderTime,
            title = quest.title,
            description = openingBody(quest),
            date = nextDay,
            count = 1
        )

        dao.upsertReminder(nextReminder)
        NotificationScheduler(context).scheduleReminder(nextReminder)
        Log.d("Reminder", "Set for ${quest.id} next valid day ($nextDay) at ${unixToReadable(nextReminder.timeMillis)}")
    }

    CoroutineScope(Dispatchers.IO).launch {
        val existing = dao.getRemindersByQuestId(quest.id)
        val todayDayOfWeek = Calendar.getInstance().convertToDayOfWeek()
        if (quest.selected_days.isNotEmpty() && todayDayOfWeek !in quest.selected_days) {
            Log.d("Reminder", "Quest ${quest.id} not scheduled today ($todayDayOfWeek); scheduling next valid day.")
            scheduleNextDayReminder()
            return@launch
        }
        // Clear any reminders if quest already completed today
        if (quest.last_completed_on == getCurrentDate()) {
            // Clear any reminders for today
            if (existing != null && existing.date == today) {
                dao.deleteByQuestId(quest.id)
                Log.d("Reminder", "Cleared reminders for ${quest.id} since quest already completed today.")
            }

            // Schedule for next day
            scheduleNextDayReminder()
            return@launch
        }

        val currentCount = existing?.count ?: 0
        // If we already sent both reminders, schedule for next day and stop
        if (currentCount >= 2) {
            scheduleNextDayReminder()
            return@launch
        }
        quest.selected_days

        val (startMin, endMin) = QuestHelper.effectiveWindowMinutes(quest)
        val closingBody = getNextLine() ?: "Window closing soon. Start with the 2-minute step."
        var reminder: ReminderData? = null

        if (startMin == 0 && endMin >= 1440) {
            // --- All-day quest ---
            val morningTime = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, Random.nextInt(7, 11))
                set(Calendar.MINUTE, Random.nextInt(0, 60))
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis

            val eveningTime = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, Random.nextInt(21, 23))
                set(Calendar.MINUTE, Random.nextInt(0, 60))
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis

            when (currentCount) {
                0 -> {
                    reminder = if (isFuture(morningTime) && !isInQuietHours(morningTime, context)) {
                        ReminderData(
                            quest_id = quest.id,
                            timeMillis = morningTime,
                            title = quest.title,
                            description = openingBody(quest),
                            date = today,
                            count = 1
                        )
                    } else if (isFuture(eveningTime) && !isInQuietHours(eveningTime, context)) {
                        // First reminder already missed -> schedule second directly
                        ReminderData(
                            quest_id = quest.id,
                            timeMillis = eveningTime,
                            title = quest.title,
                            description = closingBody,
                            date = today,
                            count = 2
                        )
                    } else {
                        // Both times have passed or fall in quiet hours, schedule for next day
                        scheduleNextDayReminder()
                        null
                    }
                }
                1 -> {
                    if (isFuture(eveningTime) && !isInQuietHours(eveningTime, context)) {
                        reminder = ReminderData(
                            quest_id = quest.id,
                            timeMillis = eveningTime,
                            title = quest.title,
                            description = closingBody,
                            date = today,
                            count = 2
                        )
                    } else {
                        // Evening time has passed or falls in quiet hours, schedule for next day
                        scheduleNextDayReminder()
                    }
                }
            }
        } else {
            // --- Time-bound quest (minute precision + overnight support) ---
            val startTime = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, startMin / 60)
                set(Calendar.MINUTE, startMin % 60)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis

            val endTime = Calendar.getInstance().apply {
                if (endMin < startMin) {
                    add(Calendar.DATE, 1)
                }
                set(Calendar.HOUR_OF_DAY, endMin / 60)
                set(Calendar.MINUTE, endMin % 60)
                add(Calendar.MINUTE, -15)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis

            when (currentCount) {
                0 -> {
                    reminder = if (isFuture(startTime)) {
                        ReminderData(
                            quest_id = quest.id,
                            timeMillis = startTime,
                            title = quest.title,
                            description = openingBody(quest),
                            date = today,
                            count = 1
                        )
                    } else if (isFuture(endTime)) {
                        // First reminder missed -> schedule second
                        ReminderData(
                            quest_id = quest.id,
                            timeMillis = endTime,
                            title = quest.title,
                            description = closingBody,
                            date = today,
                            count = 2
                        )
                    } else {
                        // Both times have passed, schedule for next day
                        scheduleNextDayReminder()
                        null
                    }
                }
                1 -> {
                    if (isFuture(endTime)) {
                        reminder = ReminderData(
                            quest_id = quest.id,
                            timeMillis = endTime,
                            title = quest.title,
                            description = closingBody,
                            date = today,
                            count = 2
                        )
                    } else {
                        // End time has passed, schedule for next day
                        scheduleNextDayReminder()
                    }
                }
            }
        }

        if (reminder != null) {
            dao.upsertReminder(reminder)
            NotificationScheduler(context).scheduleReminder(reminder)
            Log.d("Reminder", "Set for $userId at ${unixToReadable(reminder.timeMillis)}")
        }
    }
}
fun getAQuote(context: Context): String? {
    return try {
        val inputStream = context.assets.open("reminders.csv")
        val reader = BufferedReader(inputStream.reader())
        val lines = reader.readLines()

        if (lines.isNotEmpty()) {
            lines[Random.nextInt(lines.size)]
        } else {
            null // File is empty
        }
    } catch (e: Exception) {
        e.printStackTrace()
        null
    }
}

fun isFuture(timeMillis: Long) = timeMillis > System.currentTimeMillis()
