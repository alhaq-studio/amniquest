package com.alhaq.amniquest.app.screens.quest.setup.external_integration

import com.alhaq.amniquest.data.BaseIntegrationId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalIntegrationBridgeTest {

    @Test
    fun isTrustedIntegrationAssetUrl_onlyAllowsBundledIntegrationAssets() {
        assertTrue(isTrustedIntegrationAssetUrl("file:///android_asset/integrations/duolingo/setup.html"))
        assertTrue(isTrustedIntegrationAssetUrl("file:///android_asset/integrations/github/setup.html"))
        assertTrue(isTrustedIntegrationAssetUrl("file:///android_asset/integrations/pomodoro/setup.html"))

        assertFalse(isTrustedIntegrationAssetUrl(null))
        assertFalse(isTrustedIntegrationAssetUrl(""))
        assertFalse(isTrustedIntegrationAssetUrl("https://evil.example/setup.html"))
        assertFalse(isTrustedIntegrationAssetUrl("http://127.0.0.1/setup.html"))
        assertFalse(isTrustedIntegrationAssetUrl("file:///android_asset/docs/guide/GettingStarted.md"))
        assertFalse(isTrustedIntegrationAssetUrl("file:///sdcard/integrations/duolingo/setup.html"))
    }

    @Test
    fun parseLocalIntegrationQuestPayload_buildsValidCommonQuestInfo() {
        val payload = """
            {
              "title": "Duolingo Lesson",
              "instructions": "Complete a lesson",
              "time_range": [8, 22],
              "quest_json": "{\"webviewUrl\":\"file:///android_asset/integrations/duolingo/view.html\",\"username\":\"demo\"}"
            }
        """.trimIndent()

        val quest = parseLocalIntegrationQuestPayload(payload, userId = "user-123")
        assertEquals("Duolingo Lesson", quest.title)
        assertEquals(BaseIntegrationId.EXTERNAL_INTEGRATION, quest.integration_id)
        assertEquals(listOf(8, 22), quest.time_range)
        assertEquals("user-123", quest.user_id)
        assertFalse(quest.synced)
        assertTrue(quest.quest_json.contains("duolingo/view.html"))
    }
}
