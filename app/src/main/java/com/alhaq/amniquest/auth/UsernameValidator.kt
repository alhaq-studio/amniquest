package com.alhaq.amniquest.auth

object UsernameValidator {
    private val usernameRegex = Regex("^[a-z0-9_]{3,24}$")
    private val reservedUsernames = setOf(
        "admin", "support", "amni", "amniquest", "amnishield", "amniblur", "system", "root"
    )

    fun normalize(raw: String): String = raw.trim().lowercase()

    fun validate(raw: String): String? {
        val normalized = normalize(raw)
        if (normalized.length < 3) {
            return "Username must be at least 3 characters"
        }
        if (normalized.length > 24) {
            return "Username must be at most 24 characters"
        }
        if (!usernameRegex.matches(normalized)) {
            return "Use only lowercase letters, numbers, and underscores"
        }
        if (normalized in reservedUsernames) {
            return "This username is reserved"
        }
        return null
    }
}
