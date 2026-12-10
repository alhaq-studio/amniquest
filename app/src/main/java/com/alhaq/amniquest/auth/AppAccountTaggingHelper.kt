package com.alhaq.amniquest.auth

import com.alhaq.amniquest.BuildConfig
import com.alhaq.amniquest.core.Supabase
import io.github.jan.supabase.auth.auth
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

object AppAccountTaggingHelper {

    const val APP_ID = "amniquest"

    fun buildSignUpMetadata(
        flavor: String = BuildConfig.FLAVOR,
        appVersion: String = BuildConfig.VERSION_NAME
    ): JsonObject = buildUpdatedAppMetadata(
        existingMetadata = null,
        flavor = flavor,
        appVersion = appVersion
    )

    fun buildUpdatedAppMetadata(
        existingMetadata: JsonObject?,
        flavor: String = BuildConfig.FLAVOR,
        appVersion: String = BuildConfig.VERSION_NAME
    ): JsonObject {
        val existingApps = runCatching {
            existingMetadata?.get("apps")?.jsonArray
                ?.mapNotNull { runCatching { it.jsonPrimitive.content.trim() }.getOrNull() }
                ?.filter { it.isNotBlank() }
                .orEmpty()
        }.getOrDefault(emptyList())

        val mergedApps = (existingApps + APP_ID).distinct()
        val existingSignupApp = runCatching {
            existingMetadata?.get("signup_app")?.jsonPrimitive?.content?.trim()
        }.getOrNull()?.takeIf { !it.isNullOrBlank() }

        return buildJsonObject {
            existingMetadata?.forEach { (key, value) ->
                if (key !in setOf("signup_app", "last_app", "apps", "amniquest_flavor", "amniquest_version")) {
                    put(key, value)
                }
            }
            put("signup_app", existingSignupApp ?: APP_ID)
            put("last_app", APP_ID)
            put("apps", buildJsonArray {
                mergedApps.forEach { add(JsonPrimitive(it)) }
            })
            put("amniquest_flavor", flavor)
            put("amniquest_version", appVersion)
        }
    }

    suspend fun tagCurrentUserAsAmniQuest() {
        runCatching {
            if (!Supabase.isInitialized()) return
            val user = Supabase.supabase.auth.currentUserOrNull() ?: return
            val updated = buildUpdatedAppMetadata(user.userMetadata)
            Supabase.supabase.auth.updateUser {
                data = updated
            }
        }
    }
}
