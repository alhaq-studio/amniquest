package com.alhaq.amniquest.app.screens.quest.view.components

import android.content.Intent
import android.util.Log
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat.startForegroundService
import kotlinx.coroutines.delay
import com.alhaq.amniquest.core.core.utils.managers.QuestBlockScope
import com.alhaq.amniquest.core.core.utils.managers.sendRefreshRequest
import com.alhaq.amniquest.core.services.AppBlockerService
import com.alhaq.amniquest.core.services.AppBlockerServiceInfo
import com.alhaq.amniquest.core.services.INTENT_ACTION_START_DEEP_FOCUS
import com.alhaq.amniquest.core.services.INTENT_ACTION_STOP_DEEP_FOCUS
import com.alhaq.amniquest.core.utils.managers.QuestHelper
import com.alhaq.amniquest.data.CommonQuestInfo

/**
 * Reusable timed Focus Lock banner attachable to any quest verification view
 * (Swift Mark, Writing Reflection, AI Snap). When started, engages [AppBlockerService]
 * with the quest's configured [CommonQuestInfo.blockScope] and safety allowlist.
 */
@Composable
fun ComposableFocusLockBanner(
    commonQuestInfo: CommonQuestInfo,
    isQuestComplete: Boolean,
    onFocusRunningChanged: (Boolean) -> Unit = {}
) {
    val focusMinutes = remember(commonQuestInfo) {
        QuestHelper.effectiveFocusDurationMinutes(commonQuestInfo)
    }
    if (focusMinutes <= 0 || isQuestComplete) return

    val context = LocalContext.current
    var focusEndTimeMs by remember(commonQuestInfo.id) { mutableLongStateOf(0L) }
    var remainingSeconds by remember(commonQuestInfo.id) { mutableLongStateOf(0L) }
    val isRunning = focusEndTimeMs > 0L && remainingSeconds > 0L

    LaunchedEffect(isRunning) {
        onFocusRunningChanged(isRunning)
    }

    LaunchedEffect(focusEndTimeMs) {
        if (focusEndTimeMs > 0L) {
            while (true) {
                val rem = ((focusEndTimeMs - System.currentTimeMillis()) / 1000L).coerceAtLeast(0L)
                remainingSeconds = rem
                if (rem <= 0L) {
                    sendRefreshRequest(context, INTENT_ACTION_STOP_DEEP_FOCUS)
                    AppBlockerServiceInfo.deepFocus.isRunning = false
                    break
                }
                delay(500)
            }
        }
    }

    val scopeLabel = when (QuestBlockScope.fromString(commonQuestInfo.blockScope)) {
        QuestBlockScope.DISTRACTIONS_ONLY -> "Distractions Only"
        QuestBlockScope.CUSTOM_LIST -> "Custom Apps (${commonQuestInfo.customBlockedPackages.size})"
        QuestBlockScope.ALL_NON_ESSENTIAL -> "All Non-Essential Apps"
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Focus Lock ($focusMinutes min)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = if (isRunning) {
                        "Remaining: ${remainingSeconds / 60}:${(remainingSeconds % 60).toString().padStart(2, '0')} | $scopeLabel"
                    } else {
                        "Scope: $scopeLabel (Essential apps always stay open)"
                    },
                    style = MaterialTheme.typography.bodySmall
                )
            }

            if (!isRunning) {
                Button(
                    onClick = {
                        val durationMs = focusMinutes * 60_000L
                        focusEndTimeMs = System.currentTimeMillis() + durationMs
                        remainingSeconds = focusMinutes * 60L

                        if (!AppBlockerServiceInfo.isUsingAccessibilityService &&
                            AppBlockerServiceInfo.appBlockerService == null
                        ) {
                            runCatching {
                                startForegroundService(context, Intent(context, AppBlockerService::class.java))
                            }.onFailure { e ->
                                Log.e("ComposableFocusLock", "Failed to start AppBlockerService: ${e.message}")
                            }
                        }

                        val intent = Intent(INTENT_ACTION_START_DEEP_FOCUS).apply {
                            putExtra("duration", durationMs)
                            putExtra("block_scope", commonQuestInfo.blockScope)
                            putStringArrayListExtra(
                                "custom_blocked",
                                ArrayList(commonQuestInfo.customBlockedPackages)
                            )
                            putStringArrayListExtra("exception", arrayListOf())
                        }
                        context.sendBroadcast(intent)
                        Toast.makeText(
                            context,
                            "Focus lock started ($focusMinutes min)",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                ) {
                    Text("Start")
                }
            } else {
                OutlinedButton(
                    onClick = {
                        focusEndTimeMs = 0L
                        remainingSeconds = 0L
                        sendRefreshRequest(context, INTENT_ACTION_STOP_DEEP_FOCUS)
                        AppBlockerServiceInfo.deepFocus.isRunning = false
                    }
                ) {
                    Text("End")
                }
            }
        }
    }
}
