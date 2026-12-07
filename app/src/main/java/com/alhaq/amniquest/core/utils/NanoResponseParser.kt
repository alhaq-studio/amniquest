package com.alhaq.amniquest.core.utils

import com.alhaq.amniquest.backend.TaskValidationClient

internal fun parseNanoValidationResponse(responseText: String): TaskValidationClient.ValidationResult {
    val isValidMatch = "\"is_valid\"\\s*:\\s*(true|false)".toRegex(RegexOption.IGNORE_CASE).find(responseText)
        ?: return TaskValidationClient.ValidationResult(
            isValid = false,
            reason = "On-device AI reasoning error: Malformed response from Gemini Nano"
        )

    val isValid = isValidMatch.groupValues[1].equals("true", ignoreCase = true)

    val quotedReasonRegex = "\"reason\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"".toRegex(RegexOption.DOT_MATCHES_ALL)
    val quotedMatch = quotedReasonRegex.find(responseText)
    val parsedReason = if (quotedMatch != null) {
        quotedMatch.groupValues[1]
            .replace("\\\"", "\"")
            .replace("\\n", "\n")
            .replace("\\r", "\r")
            .replace("\\\\", "\\")
            .trim()
    } else {
        val reasonStart = responseText.indexOf("\"reason\"")
        if (reasonStart != -1) {
            responseText.substring(reasonStart + 8)
                .substringAfter(":")
                .substringBefore(",")
                .substringBefore("}")
                .trim('"', ' ', '\n', '\r', ',')
        } else {
            ""
        }
    }

    val reason = parsedReason.ifBlank {
        if (isValid) {
            "Goal validated successfully!"
        } else {
            "Could not verify goal from detected environment features."
        }
    }
    return TaskValidationClient.ValidationResult(isValid, reason)
}
