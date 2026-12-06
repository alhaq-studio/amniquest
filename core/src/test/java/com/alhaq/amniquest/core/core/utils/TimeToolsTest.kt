package com.alhaq.amniquest.core.core.utils

import org.junit.Assert.assertEquals
import org.junit.Test

class TimeToolsTest {

    @Test
    fun formatHour_12HourMode_formatsBoundariesCorrectly() {
        assertEquals("12 AM", formatHour(0, is24Hr = false))
        assertEquals("1 AM", formatHour(1, is24Hr = false))
        assertEquals("12 PM", formatHour(12, is24Hr = false))
        assertEquals("1 PM", formatHour(13, is24Hr = false))
        assertEquals("11 PM", formatHour(23, is24Hr = false))
        assertEquals("End Of Day", formatHour(24, is24Hr = false))
        assertEquals("12 AM", formatHour(24, is24Hr = false, compactEndOfDay = true))
    }

    @Test
    fun formatHour_24HourMode_formatsBoundariesCorrectly() {
        assertEquals("00:00", formatHour(0, is24Hr = true))
        assertEquals("07:00", formatHour(7, is24Hr = true))
        assertEquals("12:00", formatHour(12, is24Hr = true))
        assertEquals("23:00", formatHour(23, is24Hr = true))
        assertEquals("End of Day (24:00)", formatHour(24, is24Hr = true))
        assertEquals("24:00", formatHour(24, is24Hr = true, compactEndOfDay = true))
    }

    @Test
    fun readableTimeRange_formatsFullDaySameDayAndOvernight() {
        assertEquals("Full Day", readableTimeRange(listOf(0, 24), is24Hr = false))
        assertEquals("Full Day", readableTimeRange(listOf(0, 24), is24Hr = true))

        assertEquals("9 AM - 5 PM", readableTimeRange(listOf(9, 17), is24Hr = false))
        assertEquals("09:00 - 17:00", readableTimeRange(listOf(9, 17), is24Hr = true))

        assertEquals("10 PM - 6 AM (Next Day)", readableTimeRange(listOf(22, 6), is24Hr = false))
        assertEquals("22:00 - 06:00 (Next Day)", readableTimeRange(listOf(22, 6), is24Hr = true))
    }

    @Test
    fun readableMinuteRange_formatsFiveMinutePrecisionAndOvernight() {
        assertEquals("Full Day", readableMinuteRange(0, 1440, is24Hr = false))
        assertEquals("Full Day", readableMinuteRange(0, 1440, is24Hr = true))

        assertEquals("4:45 AM - 6:15 AM", readableMinuteRange(4 * 60 + 45, 6 * 60 + 15, is24Hr = false))
        assertEquals("04:45 - 06:15", readableMinuteRange(4 * 60 + 45, 6 * 60 + 15, is24Hr = true))

        assertEquals("10:30 PM - 6 AM (Next Day)", readableMinuteRange(22 * 60 + 30, 6 * 60, is24Hr = false))
        assertEquals("22:30 - 06:00 (Next Day)", readableMinuteRange(22 * 60 + 30, 6 * 60, is24Hr = true))
    }
}
