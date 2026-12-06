package com.alhaq.amniquest.data.quest.writing

import kotlinx.serialization.Serializable

/**
 * Configuration for Writing-Based Reflection verification quests.
 * User reflections are stored 100% locally on-device.
 */
@Serializable
data class WritingReflectionConfig(
    var prompt: String = "Write a brief reflection on today's habit or intention.",
    var minWordCount: Int = 15
) {
    companion object {
        fun countWords(text: String): Int {
            val trimmed = text.trim()
            if (trimmed.isEmpty()) return 0
            return trimmed.split(Regex("\\s+")).count { token ->
                token.any { it.isLetterOrDigit() }
            }
        }
    }
}
