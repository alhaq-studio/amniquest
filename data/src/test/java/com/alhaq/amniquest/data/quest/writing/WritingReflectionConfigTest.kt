package com.alhaq.amniquest.data.quest.writing

import com.alhaq.amniquest.data.quest.focus.DeepFocus
import com.alhaq.amniquest.data.quest.focus.FocusTimeConfig
import org.junit.Assert.assertEquals
import org.junit.Test

class WritingReflectionConfigTest {

    @Test
    fun countWords_handlesBlankWhitespaceNewlinesAndMultilingualText() {
        assertEquals(0, WritingReflectionConfig.countWords(""))
        assertEquals(0, WritingReflectionConfig.countWords("   \n\t  "))
        assertEquals(1, WritingReflectionConfig.countWords("Gratitude"))
        assertEquals(5, WritingReflectionConfig.countWords("  One   two,\nthree\tfour  five! "))
        assertEquals(4, WritingReflectionConfig.countWords("Alhamdulillah for peaceful morning"))
    }

    @Test
    fun deepFocusIncrementTime_supportsPositiveIncrementCappedAtTarget() {
        val df = DeepFocus(
            focusTimeConfig = FocusTimeConfig(
                initialTime = "20",
                initialUnit = "m",
                incrementTime = "5",
                incrementUnit = "m",
                finalTime = "30",
                finalUnit = "m"
            ),
            nextFocusDurationInMillis = 20L * 60_000L
        )

        df.incrementTime()
        assertEquals(25L * 60_000L, df.nextFocusDurationInMillis)

        df.incrementTime()
        assertEquals(30L * 60_000L, df.nextFocusDurationInMillis)

        // Further calls stay clamped at target
        df.incrementTime()
        assertEquals(30L * 60_000L, df.nextFocusDurationInMillis)
    }

    @Test
    fun deepFocusIncrementTime_supportsNegativeDecrementClampedAtTargetAndFloor() {
        val df = DeepFocus(
            focusTimeConfig = FocusTimeConfig(
                initialTime = "30",
                initialUnit = "m",
                incrementTime = "-10",
                incrementUnit = "m",
                finalTime = "15",
                finalUnit = "m"
            ),
            nextFocusDurationInMillis = 30L * 60_000L
        )

        df.incrementTime()
        assertEquals(20L * 60_000L, df.nextFocusDurationInMillis)

        df.incrementTime()
        assertEquals(15L * 60_000L, df.nextFocusDurationInMillis)

        // Clamped at target floor
        df.incrementTime()
        assertEquals(15L * 60_000L, df.nextFocusDurationInMillis)
    }
}
