package com.alhaq.amniquest.data

import android.util.Log
import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import kotlinx.serialization.Serializable
import com.alhaq.amniquest.R
import com.alhaq.amniquest.app.screens.quest.setup.ai_snap.SetAiSnap
import com.alhaq.amniquest.app.screens.quest.setup.deep_focus.SetDeepFocus
import com.alhaq.amniquest.app.screens.quest.setup.external_integration.SetExtIntegration
import com.alhaq.amniquest.app.screens.quest.setup.shield.SetAmniShieldQuest
import com.alhaq.amniquest.app.screens.quest.setup.swift_mark.SetSwiftMark
import com.alhaq.amniquest.app.screens.quest.setup.writing.SetWritingReflection
import com.alhaq.amniquest.app.screens.quest.view.DeepFocusQuestView
import com.alhaq.amniquest.app.screens.quest.view.DeprecatedQuest
import com.alhaq.amniquest.app.screens.quest.view.WritingReflectionQuestView
import com.alhaq.amniquest.app.screens.quest.view.external_integration.ExternalIntegrationQuestView
import com.alhaq.amniquest.app.screens.quest.view.shield.AmniShieldQuestView
import com.alhaq.amniquest.app.screens.quest.view.SwiftMarkQuestView
import com.alhaq.amniquest.app.screens.quest.view.ai_snap.AiSnapQuestView
import com.alhaq.amniquest.data.BaseIntegrationId

/**
 * Converts [BaseIntegrationId] into its equivalent [IntegrationId]
 */
fun BaseIntegrationId.toAdv(): IntegrationId{
    return IntegrationId.valueOf(this.name)
}

@Serializable
enum class IntegrationId(
    val icon: Int = R.drawable.baseline_extension_24,
    val label: String = "",
    val description: String = "",
    val setupScreen: @Composable (String?, NavHostController) -> Unit = { id, navController ->
        SetDeepFocus(
            id,
            navController
        )
    },
    val viewScreen: @Composable (CommonQuestInfo) -> Unit = { baseQuest ->
        DeepFocusQuestView(
            baseQuest
        )
    },
    val isLoginRequired: Boolean = false,
    val isDeprecated: Boolean = false,
    val rewardCoins: Int = 5,
    val docLink : String = "asset://docs/integration/AiSnap.md"
) {
    /**
     * blocks all apps except a few selected ones.
     * Used in scenarios wherein user wants to block everything except a few necessary apps like phone, messaging, gmail, music etc.
     * Useful when user wants to block access to his phone and focus on some irl task like studying
     */
    DEEP_FOCUS(
        icon = R.drawable.ic_quest_deep_focus,
        label = "Deep Focus",
        description = "Block all apps except the essential ones for a set period, allowing you to stay focused on your work.",
        setupScreen = {id,navController -> SetDeepFocus(id, navController) },
        viewScreen = { baseQuest -> DeepFocusQuestView(baseQuest) },
        docLink = "asset://docs/integration/DeepFocus.md"
    ),


    HEALTH_CONNECT(
        icon = R.drawable.ic_quest_health,
        label = "Health Connect",
        description = "Earn coins for performing health related stuff like steps, water intake and more",
        setupScreen = { id,navController ->
        },
        viewScreen = { baseQuest ->
            DeprecatedQuest(baseQuest)
        },
        isDeprecated = true,
        docLink = "asset://docs/integration/HealthConnect.md"
    ),

    SWIFT_MARK(
        icon = R.drawable.ic_quest_swift_mark,
        label = "Swift Mark",
        description = "Just mark it as done and earn coins instantly. No verification needed—your honesty is the key!",
        setupScreen = {id,navController ->
            SetSwiftMark(
                id,
                navController
            )
        },
        viewScreen = { baseQuest ->
            SwiftMarkQuestView(
                baseQuest
            )
        },
        rewardCoins = 1,
        docLink = "asset://docs/integration/SwiftMark.md"
    ),

    WRITING_REFLECTION(
        icon = R.drawable.ic_quest_swift_mark,
        label = "Writing Reflection",
        description = "Verify completion by writing a short local reflection meeting a minimum word count.",
        setupScreen = { id, navController ->
            SetWritingReflection(id, navController)
        },
        viewScreen = { baseQuest ->
            WritingReflectionQuestView(baseQuest)
        },
        rewardCoins = 5,
        docLink = "asset://docs/integration/WritingReflection.md"
    ),

    AI_SNAP(
        icon = R.drawable.ic_quest_ai_snap,
        label = "AI verified Snap",
        description = "Complete the task, snap a pic, and let AI verify your progress!",
        setupScreen = {id, navController ->
            SetAiSnap(
                id,
                navController
            )
        },
        viewScreen = { baseQuest ->
            AiSnapQuestView(
                baseQuest
            )
        },
        docLink = "asset://docs/integration/AiSnap.md"
    ),

    AMNI_SHIELD(
        icon = R.drawable.ic_quest_shield,
        label = "AmniShield Focus",
        description = "Track verified focus sessions, reels limits, and blocking streaks with AmniShield.",
        setupScreen = { id, navController ->
            SetAmniShieldQuest(
                id,
                navController
            )
        },
        viewScreen = { baseQuest ->
            AmniShieldQuestView(
                baseQuest
            )
        },
        rewardCoins = 10,
        docLink = "asset://docs/integration/AmniShield.md"
    ),
    EXTERNAL_INTEGRATION(
        label = "External Integration",
        description = "Connect AmniQuest to an external app or API",
        setupScreen = { id, navController ->
            Log.d("id", id.toString())
            if (id == null || id.isEmpty() || id == "ntg" || id.startsWith("duolingo") || id.startsWith("github") || id.startsWith("pomodoro")) {
                SetExtIntegration(navController, initialPresetId = id)
            } else {
                SetSwiftMark(
                    id,
                    navController
                )
            }
        },
        viewScreen = { baseQuest ->
            ExternalIntegrationQuestView(baseQuest)
        },
        isLoginRequired = false,
        docLink = "asset://docs/integration/ExternalIntegration.md"
    )
}