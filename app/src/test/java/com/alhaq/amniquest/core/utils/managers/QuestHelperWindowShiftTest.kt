package com.alhaq.amniquest.core.utils.managers

import com.alhaq.amniquest.data.CommonQuestInfo
import com.alhaq.amniquest.data.DayOfWeek
import com.alhaq.amniquest.data.json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class QuestHelperWindowShiftTest {

    @Test
    fun minutePrecisionWindow_sameDayAndOvernightBoundaries() {
        val fajr = CommonQuestInfo(
            id = "fajr",
            title = "Fajr Prayer",
            startMinuteOfDay = 4 * 60 + 45, // 04:45
            endMinuteOfDay = 6 * 60 + 15,   // 06:15
            time_range = listOf(4, 7),
            created_on = "2026-12-01"
        )

        val today = LocalDate.of(2026, 12, 1)
        assertFalse(QuestHelper.isInTimeRangeMinutes(fajr, 4 * 60 + 44, today))
        assertFalse(QuestHelper.isTimeOverMinutes(fajr, 4 * 60 + 44, today))

        assertTrue(QuestHelper.isInTimeRangeMinutes(fajr, 4 * 60 + 45, today))
        assertTrue(QuestHelper.isInTimeRangeMinutes(fajr, 6 * 60 + 14, today))

        assertFalse(QuestHelper.isInTimeRangeMinutes(fajr, 6 * 60 + 15, today))
        assertTrue(QuestHelper.isTimeOverMinutes(fajr, 6 * 60 + 15, today))

        val bedtime = CommonQuestInfo(
            id = "bedtime",
            title = "Bedtime Wind-Down",
            startMinuteOfDay = 22 * 60 + 30, // 22:30
            endMinuteOfDay = 6 * 60 + 15,    // 06:15 next day
            time_range = listOf(22, 6),
            created_on = "2026-12-01"
        )
        assertFalse(QuestHelper.isInTimeRangeMinutes(bedtime, 22 * 60 + 25, today))
        assertTrue(QuestHelper.isInTimeRangeMinutes(bedtime, 22 * 60 + 30, today))
        assertTrue(QuestHelper.isInTimeRangeMinutes(bedtime, 0, today))
        assertTrue(QuestHelper.isInTimeRangeMinutes(bedtime, 6 * 60 + 10, today))
        assertFalse(QuestHelper.isInTimeRangeMinutes(bedtime, 6 * 60 + 15, today))
    }

    @Test
    fun dailyCalendarShift_shiftsEarlierAndLaterAndClampsAtTarget() {
        val wakingEarlier = CommonQuestInfo(
            id = "wake",
            title = "Wake Up Early",
            startMinuteOfDay = 7 * 60, // 07:00
            endMinuteOfDay = 8 * 60,   // 08:00 (60 min window)
            dailyWindowShiftMinutes = -10,
            targetStartMinuteOfDay = 6 * 60 + 30, // stop at 06:30
            created_on = "2026-12-01"
        )

        // Day 0 -> 07:00 - 08:00
        assertEquals(420 to 480, QuestHelper.effectiveWindowMinutes(wakingEarlier, LocalDate.of(2026, 12, 1)))
        // Day 2 -> -20 min -> 06:40 - 07:40
        assertEquals(400 to 460, QuestHelper.effectiveWindowMinutes(wakingEarlier, LocalDate.of(2026, 12, 3)))
        // Day 5 -> raw -50 min, clamped to target 06:30 -> 06:30 - 07:30
        assertEquals(390 to 450, QuestHelper.effectiveWindowMinutes(wakingEarlier, LocalDate.of(2026, 12, 6)))

        val shiftingLater = CommonQuestInfo(
            id = "later",
            title = "Sunset Prayer",
            startMinuteOfDay = 17 * 60, // 17:00
            endMinuteOfDay = 18 * 60,   // 18:00
            dailyWindowShiftMinutes = 5,
            targetStartMinuteOfDay = 17 * 60 + 15, // stop at 17:15
            created_on = "2026-12-01"
        )
        assertEquals(1030 to 1090, QuestHelper.effectiveWindowMinutes(shiftingLater, LocalDate.of(2026, 12, 3)))
        assertEquals(1035 to 1095, QuestHelper.effectiveWindowMinutes(shiftingLater, LocalDate.of(2026, 12, 10)))
    }

    @Test
    fun effectiveFocusDuration_supportsIncrementDecrementAndTargetCap() {
        val increasing = CommonQuestInfo(
            id = "inc",
            title = "Study",
            focusDurationMinutes = 20,
            focusDailyDeltaMinutes = 5,
            focusTargetMinutes = 35,
            created_on = "2026-12-01"
        )
        assertEquals(20, QuestHelper.effectiveFocusDurationMinutes(increasing, LocalDate.of(2026, 12, 1)))
        assertEquals(30, QuestHelper.effectiveFocusDurationMinutes(increasing, LocalDate.of(2026, 12, 3)))
        assertEquals(35, QuestHelper.effectiveFocusDurationMinutes(increasing, LocalDate.of(2026, 12, 10)))

        val tapering = CommonQuestInfo(
            id = "dec",
            title = "Screen Taper",
            focusDurationMinutes = 30,
            focusDailyDeltaMinutes = -5,
            focusTargetMinutes = 15,
            created_on = "2026-12-01"
        )
        assertEquals(25, QuestHelper.effectiveFocusDurationMinutes(tapering, LocalDate.of(2026, 12, 2)))
        assertEquals(15, QuestHelper.effectiveFocusDurationMinutes(tapering, LocalDate.of(2026, 12, 10)))
    }

    @Test
    fun sortQuestsBySchedule_sortsByExactStartMinuteWithinSameHour() {
        val q445 = CommonQuestInfo(
            id = "q445",
            title = "Fajr Late",
            startMinuteOfDay = 4 * 60 + 45,
            endMinuteOfDay = 6 * 60,
            selected_days = setOf(DayOfWeek.MON)
        )
        val q415 = CommonQuestInfo(
            id = "q415",
            title = "Fajr Early",
            startMinuteOfDay = 4 * 60 + 15,
            endMinuteOfDay = 5 * 60 + 30,
            selected_days = setOf(DayOfWeek.MON)
        )

        val sorted = QuestHelper.sortQuestsBySchedule(listOf(q445, q415))
        assertEquals(listOf("q415", "q445"), sorted.map { it.id })
    }

    @Test
    fun legacyBackupQuestJson_deserializesCleanlyWithSafeDefaults() {
        val legacyJson = """
            {
              "id": "legacy-1",
              "title": "Legacy Morning Quest",
              "time_range": [6, 8],
              "isHardLock": true
            }
        """.trimIndent()

        val decoded = json.decodeFromString<CommonQuestInfo>(legacyJson)
        assertEquals("legacy-1", decoded.id)
        assertEquals(listOf(6, 8), decoded.time_range)
        assertEquals(null, decoded.startMinuteOfDay)
        assertEquals(null, decoded.endMinuteOfDay)
        assertEquals(0, decoded.dailyWindowShiftMinutes)
        assertEquals("DISTRACTIONS_ONLY", decoded.blockScope)
        assertEquals(emptySet<String>(), decoded.customBlockedPackages)
        assertEquals(0, decoded.focusDurationMinutes)
        assertEquals(360 to 480, QuestHelper.effectiveWindowMinutes(decoded, LocalDate.of(2026, 12, 3)))
    }
}
