package com.alhaq.amniquest.core.utils.managers

import com.alhaq.amniquest.data.CommonQuestInfo
import com.alhaq.amniquest.data.DayOfWeek
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QuestHelperTest {

    private fun quest(
        id: String,
        title: String,
        range: List<Int> = listOf(0, 24),
        isHardLock: Boolean = false,
        isDestroyed: Boolean = false,
        lastCompletedOn: String = "0001-01-01",
        days: Set<DayOfWeek> = setOf(DayOfWeek.MON)
    ) = CommonQuestInfo(
        id = id,
        title = title,
        time_range = range,
        isHardLock = isHardLock,
        is_destroyed = isDestroyed,
        last_completed_on = lastCompletedOn,
        selected_days = days
    )

    @Test
    fun sameDayWindow_respectsHalfOpenBoundaries() {
        val q = quest("1", "Morning Run", range = listOf(9, 11))

        assertFalse(QuestHelper.isInTimeRange(q, currentHour = 8))
        assertFalse(QuestHelper.isTimeOver(q, currentHour = 8))

        assertTrue(QuestHelper.isInTimeRange(q, currentHour = 9))
        assertFalse(QuestHelper.isTimeOver(q, currentHour = 9))

        assertTrue(QuestHelper.isInTimeRange(q, currentHour = 10))
        assertFalse(QuestHelper.isTimeOver(q, currentHour = 10))

        assertFalse(QuestHelper.isInTimeRange(q, currentHour = 11))
        assertTrue(QuestHelper.isTimeOver(q, currentHour = 11))
    }

    @Test
    fun overnightWindow_handlesMidnightCrossing() {
        val q = quest("2", "Night Wind Down", range = listOf(22, 6))

        assertFalse(QuestHelper.isInTimeRange(q, currentHour = 21))
        assertTrue(QuestHelper.isTimeOver(q, currentHour = 21))

        assertTrue(QuestHelper.isInTimeRange(q, currentHour = 22))
        assertFalse(QuestHelper.isTimeOver(q, currentHour = 22))

        assertTrue(QuestHelper.isInTimeRange(q, currentHour = 0))
        assertTrue(QuestHelper.isInTimeRange(q, currentHour = 5))

        assertFalse(QuestHelper.isInTimeRange(q, currentHour = 6))
        assertTrue(QuestHelper.isTimeOver(q, currentHour = 6))
    }

    @Test
    fun hardLockActive_onlyBlocksInsideWindowAndWhileUncompleted() {
        val q = quest(
            id = "3",
            title = "Evening Study",
            range = listOf(18, 20),
            isHardLock = true,
            days = setOf(DayOfWeek.MON)
        )

        // Before window starts -> MUST NOT block
        assertFalse(
            QuestHelper.isHardLockActive(q, todayDay = DayOfWeek.MON, todayDate = "2026-12-03", currentHour = 10)
        )
        assertFalse(
            QuestHelper.isHardLockActive(q, todayDay = DayOfWeek.MON, todayDate = "2026-12-03", currentHour = 17)
        )

        // Inside window -> MUST block
        assertTrue(
            QuestHelper.isHardLockActive(q, todayDay = DayOfWeek.MON, todayDate = "2026-12-03", currentHour = 18)
        )
        assertTrue(
            QuestHelper.isHardLockActive(q, todayDay = DayOfWeek.MON, todayDate = "2026-12-03", currentHour = 19)
        )

        // After window ends -> MUST NOT block
        assertFalse(
            QuestHelper.isHardLockActive(q, todayDay = DayOfWeek.MON, todayDate = "2026-12-03", currentHour = 20)
        )

        // Completed today -> MUST NOT block
        val completed = q.copy(last_completed_on = "2026-12-03")
        assertFalse(
            QuestHelper.isHardLockActive(completed, todayDay = DayOfWeek.MON, todayDate = "2026-12-03", currentHour = 18)
        )

        // Different day -> MUST NOT block
        assertFalse(
            QuestHelper.isHardLockActive(q, todayDay = DayOfWeek.TUE, todayDate = "2026-12-03", currentHour = 18)
        )
    }

    @Test
    fun sortQuestsBySchedule_prioritizesTimeWindowedByStartTimeThenFullDay() {
        val fullDayB = quest("fd_b", "Zeta Full Day", range = listOf(0, 24))
        val fullDayA = quest("fd_a", "Alpha Full Day", range = listOf(0, 24))
        val afternoon = quest("pm", "Afternoon Walk", range = listOf(15, 17))
        val morning = quest("am", "Morning Gym", range = listOf(7, 9))
        val completedMorning = quest("done", "Early Meditation", range = listOf(5, 6))
        val destroyed = quest("del", "Old Quest", range = listOf(6, 7), isDestroyed = true)

        val sorted = QuestHelper.sortQuestsBySchedule(
            quests = listOf(destroyed, fullDayB, afternoon, completedMorning, fullDayA, morning),
            completedIds = setOf("done")
        )

        assertEquals(
            listOf("am", "pm", "fd_a", "fd_b", "done", "del"),
            sorted.map { it.id }
        )
    }
}
