package com.alhaq.amniquest.core.utils.managers

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.alhaq.amniquest.core.core.utils.getCurrentDate
import com.alhaq.amniquest.core.core.utils.getCurrentDay
import com.alhaq.amniquest.core.core.utils.readableMinuteRange
import com.alhaq.amniquest.data.CommonQuestInfo
import com.alhaq.amniquest.data.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Calendar

class QuestHelper(val context: Context) {
    val sharedPreferences: SharedPreferences = context.getSharedPreferences(
        PREF_NAME,
        Context.MODE_PRIVATE
    )

    fun isQuestRunning(title: String): Boolean {
        return sharedPreferences.getBoolean(QUEST_IS_RUNNING_SUFFIX + title, false)
    }

    fun setQuestRunning(title: String, isRunning: Boolean) {
        sharedPreferences.edit { putBoolean(QUEST_IS_RUNNING_SUFFIX + title, isRunning) }
    }

    companion object {
        private const val PREF_NAME = "all_quest_preferences"
        private const val QUEST_IS_RUNNING_SUFFIX = "quest_state_"

        private fun currentMinuteOfDayNow(): Int {
            val cal = Calendar.getInstance()
            return cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        }

        private fun rawBaseWindowMinutes(baseData: CommonQuestInfo): Pair<Int, Int> {
            val fallbackStart = baseData.time_range.getOrElse(0) { 0 }.coerceIn(0, 23) * 60
            val fallbackEnd = baseData.time_range.getOrElse(1) { 24 }.coerceIn(1, 24) * 60
            val start = (baseData.startMinuteOfDay ?: fallbackStart).coerceIn(0, 1439)
            val end = (baseData.endMinuteOfDay ?: fallbackEnd).coerceIn(1, 1440)
            return start to end
        }

        fun isFullDay(baseData: CommonQuestInfo): Boolean {
            val (start, end) = rawBaseWindowMinutes(baseData)
            return start == 0 && end == 1440
        }

        /**
         * Computes the effective (startMinuteOfDay, endMinuteOfDay) after applying
         * deterministic calendar-day window shifting, clamped to [CommonQuestInfo.targetStartMinuteOfDay]
         * when configured.
         */
        fun effectiveWindowMinutes(
            baseData: CommonQuestInfo,
            todayDate: LocalDate = LocalDate.now()
        ): Pair<Int, Int> {
            val (baseStart, baseEnd) = rawBaseWindowMinutes(baseData)
            if (baseStart == 0 && baseEnd == 1440) return 0 to 1440

            val shiftPerDay = baseData.dailyWindowShiftMinutes
            if (shiftPerDay == 0) return baseStart to baseEnd

            val createdDate = runCatching { LocalDate.parse(baseData.created_on) }.getOrNull() ?: todayDate
            val daysElapsed = ChronoUnit.DAYS.between(createdDate, todayDate).coerceAtLeast(0L)
            if (daysElapsed == 0L) return baseStart to baseEnd

            val duration = if (baseEnd > baseStart) {
                baseEnd - baseStart
            } else {
                (1440 - baseStart) + baseEnd
            }.coerceIn(5, 1440)

            var desiredStart = baseStart + (daysElapsed * shiftPerDay).toInt()
            val targetStart = baseData.targetStartMinuteOfDay
            if (targetStart != null) {
                desiredStart = if (shiftPerDay > 0) {
                    minOf(desiredStart, targetStart)
                } else {
                    maxOf(desiredStart, targetStart)
                }
            }

            val shiftedStart = ((desiredStart % 1440) + 1440) % 1440
            val rawEnd = shiftedStart + duration
            val shiftedEnd = if (rawEnd == 1440) 1440 else rawEnd % 1440
            return shiftedStart to shiftedEnd
        }

        /**
         * Computes effective timed focus duration (in minutes) for a quest with composable
         * Deep Focus daily increment/decrement progression.
         */
        fun effectiveFocusDurationMinutes(
            baseData: CommonQuestInfo,
            todayDate: LocalDate = LocalDate.now()
        ): Int {
            val initial = baseData.focusDurationMinutes
            if (initial <= 0) return 0
            val delta = baseData.focusDailyDeltaMinutes
            if (delta == 0) return initial

            val createdDate = runCatching { LocalDate.parse(baseData.created_on) }.getOrNull() ?: todayDate
            val daysElapsed = ChronoUnit.DAYS.between(createdDate, todayDate).coerceAtLeast(0L)
            val progressed = initial + (daysElapsed * delta).toInt()
            val target = baseData.focusTargetMinutes
            return when {
                delta > 0 && target > 0 -> minOf(progressed, maxOf(initial, target))
                delta < 0 && target > 0 -> maxOf(progressed, minOf(initial, target)).coerceAtLeast(1)
                else -> progressed.coerceAtLeast(1)
            }
        }

        fun formatQuestWindow(
            baseData: CommonQuestInfo,
            is24Hr: Boolean,
            todayDate: LocalDate = LocalDate.now()
        ): String {
            val (start, end) = effectiveWindowMinutes(baseData, todayDate)
            return readableMinuteRange(start, end, is24Hr)
        }

        fun isInTimeRangeMinutes(
            baseData: CommonQuestInfo,
            currentMinuteOfDay: Int = currentMinuteOfDayNow(),
            todayDate: LocalDate = LocalDate.now()
        ): Boolean {
            val (start, end) = effectiveWindowMinutes(baseData, todayDate)
            if (start == 0 && end == 1440) return true
            return if (start < end) {
                currentMinuteOfDay in start until end
            } else {
                currentMinuteOfDay >= start || currentMinuteOfDay < end
            }
        }

        fun isTimeOverMinutes(
            baseData: CommonQuestInfo,
            currentMinuteOfDay: Int = currentMinuteOfDayNow(),
            todayDate: LocalDate = LocalDate.now()
        ): Boolean {
            val (start, end) = effectiveWindowMinutes(baseData, todayDate)
            if (start == 0 && end == 1440) return false
            return if (start < end) {
                currentMinuteOfDay >= end
            } else {
                currentMinuteOfDay in end until start
            }
        }

        fun isInTimeRange(
            baseData: CommonQuestInfo,
            currentHour: Int? = null
        ): Boolean {
            val minuteOfDay = if (currentHour != null) currentHour * 60 else currentMinuteOfDayNow()
            return isInTimeRangeMinutes(baseData, minuteOfDay)
        }

        fun isNeedAutoDestruction(baseData: CommonQuestInfo): Boolean {
            val formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")
            val today = LocalDate.now()
            val autoDestruct = LocalDate.parse(baseData.auto_destruct, formatter)
            return today >= autoDestruct
        }

        fun isTimeOver(
            baseData: CommonQuestInfo,
            currentHour: Int? = null
        ): Boolean {
            val minuteOfDay = if (currentHour != null) currentHour * 60 else currentMinuteOfDayNow()
            return isTimeOverMinutes(baseData, minuteOfDay)
        }

        fun isHardLockActive(
            quest: CommonQuestInfo,
            todayDay: DayOfWeek = getCurrentDay(),
            todayDate: String = getCurrentDate(),
            currentHour: Int? = null,
            currentMinuteOfDay: Int? = null
        ): Boolean {
            if (!quest.isHardLock || quest.is_destroyed) return false
            if (!quest.selected_days.contains(todayDay)) return false
            if (quest.last_completed_on == todayDate) return false
            val minute = currentMinuteOfDay ?: (currentHour?.times(60) ?: currentMinuteOfDayNow())
            val localDate = runCatching { LocalDate.parse(todayDate) }.getOrElse { LocalDate.now() }
            return isInTimeRangeMinutes(quest, minute, localDate)
        }

        fun sortQuestsBySchedule(
            quests: List<CommonQuestInfo>,
            completedIds: Set<String> = emptySet(),
            todayDate: LocalDate = LocalDate.now()
        ): List<CommonQuestInfo> {
            return quests.sortedWith(
                compareBy<CommonQuestInfo> { it.is_destroyed }
                    .thenBy { it.id in completedIds }
                    .thenBy { isFullDay(it) } // Time-windowed (false) prioritized before full-day (true)
                    .thenBy { effectiveWindowMinutes(it, todayDate).first }
                    .thenBy { effectiveWindowMinutes(it, todayDate).second }
                    .thenBy { it.title.lowercase() }
            )
        }
    }
}
