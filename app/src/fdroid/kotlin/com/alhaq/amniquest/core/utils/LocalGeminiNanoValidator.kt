package com.alhaq.amniquest.core.utils

import android.content.Context
import com.alhaq.amniquest.backend.TaskValidationClient

/**
 * FOSS stub for F-Droid builds where proprietary Google AICore dependencies are excluded.
 * Callers automatically fall back to local on-device SigLIP 2 ONNX vision classification.
 */
class LocalGeminiNanoValidator(@Suppress("UNUSED_PARAMETER") private val context: Context) {

    fun isAvailable(): Boolean = false

    suspend fun validateTaskLocally(
        taskDescription: String,
        detectedFeatures: List<String>
    ): TaskValidationClient.ValidationResult {
        return TaskValidationClient.ValidationResult(
            isValid = false,
            reason = "Google AICore is excluded in F-Droid FOSS builds; using local SigLIP 2 ONNX."
        )
    }
}
