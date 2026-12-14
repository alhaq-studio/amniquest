package com.alhaq.amniquest.core.utils

import com.alhaq.amniquest.backend.TaskValidationClient
import javax.inject.Inject
import javax.inject.Singleton

/**
 * FOSS stub for F-Droid builds where proprietary Google AICore dependencies are excluded.
 * Callers automatically fall back to local on-device SigLIP 2 ONNX vision classification.
 */
@Singleton
class FdroidGeminiNanoValidatorProvider @Inject constructor() : GeminiNanoValidator {

    override fun isAvailable(): Boolean = false

    override suspend fun validateTaskLocally(
        taskDescription: String,
        detectedFeatures: List<String>
    ): TaskValidationClient.ValidationResult {
        return TaskValidationClient.ValidationResult(
            isValid = false,
            reason = "Google AICore is excluded in F-Droid FOSS builds; using local SigLIP 2 ONNX."
        )
    }
}
