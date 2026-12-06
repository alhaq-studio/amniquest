package com.alhaq.amniquest.backend

/**
 * Shared validation result container used by on-device AI (SigLIP 2 / Gemini Nano)
 * and direct user-configured Gemini API key validation.
 *
 * Remote cloud-server task validation has been removed to enforce Amni's
 * zero-knowledge, local-first architecture.
 */
object TaskValidationClient {
    data class ValidationResult(
        val isValid: Boolean,
        val reason: String
    )
}
