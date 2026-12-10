package com.alhaq.amniquest.app.screens.account

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.alhaq.amniquest.backed.repositories.LogoutMode

enum class CloudPullMode {
    MERGE_WITH_LOCAL,
    OVERWRITE_LOCAL
}

@Composable
fun CloudPullOptionsDialog(
    onMergeWithLocal: () -> Unit,
    onSelectOverwriteLocal: () -> Unit,
    onDismiss: () -> Unit
) {
    var selectedMode by remember { mutableStateOf(CloudPullMode.MERGE_WITH_LOCAL) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Default.Refresh,
                contentDescription = "Pull from Cloud",
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(
                text = "Pull Data from Cloud",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .selectableGroup(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Choose how to apply your cloud account data on this device:",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                PullOptionCard(
                    title = "1. Merge with Local (Preserve Both)",
                    subtitle = "Recommended. Combines cloud quests, stats, XP, coins, streaks, and inventory with local data on this device so nothing is lost.",
                    selected = selectedMode == CloudPullMode.MERGE_WITH_LOCAL,
                    onClick = { selectedMode = CloudPullMode.MERGE_WITH_LOCAL }
                )

                PullOptionCard(
                    title = "2. Overwrite Local with Cloud",
                    subtitle = "Replaces all local profile progress, quests, and history on this device with the snapshot stored in the cloud.",
                    selected = selectedMode == CloudPullMode.OVERWRITE_LOCAL,
                    isDestructive = true,
                    onClick = { selectedMode = CloudPullMode.OVERWRITE_LOCAL }
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onDismiss()
                    when (selectedMode) {
                        CloudPullMode.MERGE_WITH_LOCAL -> onMergeWithLocal()
                        CloudPullMode.OVERWRITE_LOCAL -> onSelectOverwriteLocal()
                    }
                }
            ) {
                Text(
                    if (selectedMode == CloudPullMode.MERGE_WITH_LOCAL) {
                        "Merge & Pull"
                    } else {
                        "Continue"
                    }
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun PullOptionCard(
    title: String,
    subtitle: String,
    selected: Boolean,
    isDestructive: Boolean = false,
    onClick: () -> Unit
) {
    val borderColor = when {
        selected && isDestructive -> MaterialTheme.colorScheme.error
        selected -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.outlineVariant
    }
    val containerColor = when {
        selected && isDestructive -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.25f)
        selected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)
        else -> MaterialTheme.colorScheme.surface
    }

    Card(
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, borderColor),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        modifier = Modifier
            .fillMaxWidth()
            .selectable(
                selected = selected,
                onClick = onClick,
                role = Role.RadioButton
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            RadioButton(
                selected = selected,
                onClick = null,
                modifier = Modifier.padding(top = 2.dp)
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (selected && isDestructive) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    }
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun OverwriteLocalWarningDialog(
    hasCompletedLocalBackup: Boolean = false,
    onBackupLocallyFirst: () -> Unit,
    onConfirmOverwrite: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Default.Warning,
                contentDescription = "Warning: Local Data Loss",
                tint = MaterialTheme.colorScheme.error
            )
        },
        title = {
            Text(
                text = "Overwrite Local Data?",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Warning: Overwriting local data will permanently delete all local quests, completions, XP, coins, streaks, and preferences that have not been synced to the cloud, replacing them with the cloud version.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (hasCompletedLocalBackup) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                        } else {
                            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
                        }
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = null,
                            tint = if (hasCompletedLocalBackup) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            },
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (hasCompletedLocalBackup) {
                                    "[OK] Local Backup Saved"
                                } else {
                                    "Backup Locally First (Recommended)"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = if (hasCompletedLocalBackup) {
                                    "Your local backup file has been exported. You can safely proceed with overwriting local data or keep using Merge instead."
                                } else {
                                    "Before overwriting, export a local backup file so you can restore this device's data at any time."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onBackupLocallyFirst()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (hasCompletedLocalBackup) "Export Another Local Backup" else "Backup Locally First")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onDismiss()
                    onConfirmOverwrite()
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                )
            ) {
                Text("Overwrite Local")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun LogoutOptionsDialog(
    onConfirm: (LogoutMode) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedMode by remember { mutableStateOf(LogoutMode.KEEP_LOCAL_DATA) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Default.Info,
                contentDescription = "Sign Out Options",
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(
                text = "Sign Out of Amni Account",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .selectableGroup(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Cloud sync will be turned off. Your remote cloud data will never be deleted.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                PullOptionCard(
                    title = "Keep local data on device",
                    subtitle = "Recommended. Signs out of your Amni Account, turns off cloud sync, and keeps all quests, stats, reflections, settings, and AI models on this device.",
                    selected = selectedMode == LogoutMode.KEEP_LOCAL_DATA,
                    onClick = { selectedMode = LogoutMode.KEEP_LOCAL_DATA }
                )

                PullOptionCard(
                    title = "Sign out & clear synced account data",
                    subtitle = "Flushes pending syncs first, signs out, clears your cloud account profile cache on this device, and turns off cloud sync. Local quests, reflections, AI models, and app setup stay intact.",
                    selected = selectedMode == LogoutMode.CLEAR_SYNCED_ACCOUNT_DATA,
                    isDestructive = false,
                    onClick = { selectedMode = LogoutMode.CLEAR_SYNCED_ACCOUNT_DATA }
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onDismiss()
                    onConfirm(selectedMode)
                }
            ) {
                Text("Sign Out")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
