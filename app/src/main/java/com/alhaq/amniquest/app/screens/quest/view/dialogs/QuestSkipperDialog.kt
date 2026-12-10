package com.alhaq.amniquest.app.screens.quest.view.dialogs

import android.content.Context
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.alhaq.amniquest.app.screens.components.AmniDialogSurface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.delay
import com.alhaq.amniquest.app.screens.components.AmniFilterChip
import com.alhaq.amniquest.app.screens.quest.view.ViewQuestVM
import com.alhaq.amniquest.core.core.utils.VibrationHelper
import com.alhaq.amniquest.data.SkipReason
import com.alhaq.amniquest.data.game.InventoryItem
import kotlin.math.roundToInt

@Composable
fun QuestSkipperDialog(viewModel: ViewQuestVM) {
    val isDialogVisible by viewModel.isQuestSkippedDialogVisible.collectAsState()
    val progress by viewModel.progress.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    fun getAntiQuitMessage(context: Context, progress: Int): String {
        val resId = context.resources.getIdentifier("antiquit_$progress", "string", context.packageName)
        if (resId != 0) return context.getString(resId)

        val fallback = listOf(
            99, 98, 97, 96, 93, 90, 85, 80, 75, 70, 65,
            60, 55, 50, 45, 40, 35, 30, 25, 20, 15,
            10, 9, 8, 7, 6, 5, 4, 3, 2, 1
        ).firstOrNull { progress >= it }?.let {
            val id = context.resources.getIdentifier("antiquit_$it", "string", context.packageName)
            if (id != 0) context.getString(id) else null
        }

        return fallback ?: "Stay strong. You're almost there."
    }

    var isPressed by remember { mutableStateOf(false) }
    var pressProgress by remember { mutableFloatStateOf(0f) }
    var selectedReason by remember { mutableStateOf<SkipReason?>(null) }

    val animatedProgress by animateFloatAsState(
        targetValue = pressProgress,
        animationSpec = tween(durationMillis = 50),
        label = "pressProgress"
    )

    LaunchedEffect(isPressed, selectedReason) {
        val reason = selectedReason
        if (isPressed && reason != null) {
            val holdTime = 1500L
            val startTime = System.currentTimeMillis()
            while (isPressed) {
                val elapsed = System.currentTimeMillis() - startTime
                pressProgress = (elapsed / holdTime.toFloat()).coerceIn(0f, 1f)

                if (pressProgress >= 1f) {
                    VibrationHelper.vibrate(200)
                    viewModel.isQuestSkippedDialogVisible.value = false
                    viewModel.useItem(InventoryItem.QUEST_SKIPPER) {
                        viewModel.saveSkippedQuestToDb(reason.label)
                    }
                    selectedReason = null
                    isPressed = false
                    pressProgress = 0f
                    break
                }
                delay(16)
            }
        } else {
            pressProgress = 0f
        }
    }

    if (isDialogVisible) {
        Dialog(
            onDismissRequest = { /* Prevent accidental closing */ },
        ) {
            AmniDialogSurface(
                modifier = Modifier.padding(16.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    val message = if ((progress * 100).roundToInt() != 0)
                        getAntiQuitMessage(context, progress.roundToInt())
                    else
                        "Hold the button below only if you truly need to skip today's quest."

                    Text(
                        text = message,
                        textAlign = TextAlign.Center,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.titleMedium,
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = "Quest Skippers left: ${viewModel.getInventoryItemCount(InventoryItem.QUEST_SKIPPER)}",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.bodySmall
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = "Why do you need to skip?",
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.SemiBold,
                        style = MaterialTheme.typography.labelLarge
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        SkipReason.entries.forEach { reason ->
                            AmniFilterChip(
                                label = reason.label,
                                selected = selectedReason == reason,
                                onClick = { selectedReason = reason }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Row(
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val canHold = selectedReason != null
                        Box(
                            modifier = Modifier
                                .height(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (canHold) MaterialTheme.colorScheme.surfaceContainerHigh
                                    else MaterialTheme.colorScheme.surfaceContainerLow
                                )
                                .pointerInput(canHold) {
                                    if (!canHold) return@pointerInput
                                    awaitEachGesture {
                                        awaitFirstDown()
                                        isPressed = true
                                        VibrationHelper.vibrate(50)

                                        waitForUpOrCancellation()
                                        isPressed = false
                                    }
                                }
                                .padding(horizontal = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(animatedProgress)
                                    .height(48.dp)
                                    .background(
                                        MaterialTheme.colorScheme.error.copy(alpha = 0.65f),
                                        RoundedCornerShape(12.dp)
                                    )
                            )

                            Text(
                                text = if (canHold) "Hold to Skip" else "Select Reason First",
                                color = if (canHold) MaterialTheme.colorScheme.onSurface
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 20.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        IconButton(
                            onClick = {
                                VibrationHelper.vibrate(100)
                                selectedReason = null
                                viewModel.isQuestSkippedDialogVisible.value = false
                            },
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Close",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}