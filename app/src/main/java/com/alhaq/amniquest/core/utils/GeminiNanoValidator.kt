package com.alhaq.amniquest.core.utils

import com.alhaq.amniquest.backend.TaskValidationClient

/**
 * Flavor-agnostic contract for optional on-device Gemini Nano quest validation.
 * Play builds bind AICore via Hilt; F-Droid builds bind a FOSS no-op stub.
 */
interface GeminiNanoValidator {
    fun isAvailable(): Boolean

    suspend fun validateTaskLocally(
        taskDescription: String,
        detectedFeatures: List<String>
    ): TaskValidationClient.ValidationResult
}

object NoOpGeminiNanoValidator : GeminiNanoValidator {
    override fun isAvailable(): Boolean = false

    override suspend fun validateTaskLocally(
        taskDescription: String,
        detectedFeatures: List<String>
    ): TaskValidationClient.ValidationResult {
        return TaskValidationClient.ValidationResult(
            isValid = false,
            reason = "Local Gemini Nano is unavailable."
        )
    }
}
