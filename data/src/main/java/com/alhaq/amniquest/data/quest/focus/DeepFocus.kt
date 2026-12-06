package com.alhaq.amniquest.data.quest.focus

import kotlinx.serialization.Serializable
import com.alhaq.amniquest.data.ExcludeFromReviewDialog


/**
 * The Deep Focus Quest blocks all apps except a few selected ones.
 *
 * @property focusTimeConfig
 * @property unrestrictedApps list of unrestricted apps during the focus session
 * @property nextFocusDurationInMillis
 */
@Serializable
data class DeepFocus(
    var focusTimeConfig: FocusTimeConfig = FocusTimeConfig(),
    var unrestrictedApps: Set<String> = emptySet(),
    @ExcludeFromReviewDialog
    var nextFocusDurationInMillis : Long = 0L
){
    fun incrementTime() {
        val delta = focusTimeConfig.incrementTimeInMs
        val target = focusTimeConfig.finalTimeInMs
        if (delta > 0L && nextFocusDurationInMillis < target) {
            nextFocusDurationInMillis = minOf(nextFocusDurationInMillis + delta, target)
        } else if (delta < 0L && nextFocusDurationInMillis > target) {
            val floorMs = maxOf(60_000L, target)
            nextFocusDurationInMillis = maxOf(nextFocusDurationInMillis + delta, floorMs)
        }
    }
}

