package com.alhaq.amniquest.app.screens.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.net.toUri
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.alhaq.amniquest.BuildConfig
import com.alhaq.amniquest.app.navigation.RootRoute
import com.alhaq.amniquest.app.screens.account.shareCrashLog
import com.alhaq.amniquest.app.screens.components.AmniDialogSurface
import com.alhaq.amniquest.app.screens.components.AmniFilterChip
import com.alhaq.amniquest.app.screens.components.AmniPrimaryButton
import com.alhaq.amniquest.app.screens.components.AmniSecondaryButton
import com.alhaq.amniquest.app.screens.components.AmniSectionCard
import com.alhaq.amniquest.app.screens.components.AmniTokens
import com.alhaq.amniquest.app.screens.components.AmniTopBar
import com.alhaq.amniquest.core.core.utils.AppDiagnosticLogger
import com.alhaq.amniquest.feedback.FeedbackCategory

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FeedbackHubScreen(
    navController: NavController,
    initialCategory: String? = null,
    viewModel: FeedbackHubViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsState()
    var showLogPreviewDialog by remember { mutableStateOf(false) }

    LaunchedEffect(initialCategory) {
        viewModel.initialize(initialCategory)
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            AmniTopBar(
                title = "Feedback & Support",
                onBack = { navController.popBackStack() },
                actions = {
                    TextButton(onClick = { navController.navigate(RootRoute.DiagnosticLogs.route) }) {
                        Text("View Logs")
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 840.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(AmniTokens.ScreenHorizontalPadding),
                verticalArrangement = Arrangement.spacedBy(AmniTokens.SectionSpacing)
            ) {
                AmniSectionCard(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                ) {
                    Text(
                        text = "Privacy-First Support & Diagnostics",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Zero automatic telemetry. Crashes and errors stay locally on your device until you explicitly choose to attach logs and submit. Emails, tokens, and keys are scrubbed automatically.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 18.sp
                    )
                }

                uiState.submittedResult?.let { res ->
                    AmniSectionCard(
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
                    ) {
                        Text(
                            text = "Report Submitted",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.height(4.dp))
                        val deliveryNote = if (res.category == FeedbackCategory.BUG_CRASH.wireValue) {
                            "Saved to the support queue and forwarded directly to the developer email alert."
                        } else {
                            "Saved to the Al-Haq Studio product feedback queue."
                        }
                        Text(
                            text = "$deliveryNote\nReference ID: ${res.id}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(8.dp))
                        AmniSecondaryButton(
                            text = "Submit Another",
                            onClick = { viewModel.clearSubmittedState() },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                uiState.errorMessage?.let { err ->
                    AmniSectionCard(
                        containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                        borderColor = MaterialTheme.colorScheme.error.copy(alpha = 0.65f)
                    ) {
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }

                AmniSectionCard {
                    Text(
                        text = "Category",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FeedbackCategory.entries.forEach { category ->
                            AmniFilterChip(
                                label = category.label,
                                selected = uiState.category == category,
                                onClick = { viewModel.selectCategory(category) }
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    val titleLabel = when (uiState.category) {
                        FeedbackCategory.FEEDBACK -> "Summary"
                        FeedbackCategory.FEATURE_REQUEST -> "Feature Title"
                        FeedbackCategory.BUG_CRASH -> "Bug or Crash Summary"
                    }
                    val descriptionPlaceholder = when (uiState.category) {
                        FeedbackCategory.FEEDBACK -> "Share what works well or what feels confusing..."
                        FeedbackCategory.FEATURE_REQUEST -> "Describe the feature and the habit or focus workflow it helps..."
                        FeedbackCategory.BUG_CRASH -> "What happened right before the issue or crash?"
                    }

                    OutlinedTextField(
                        value = uiState.title,
                        onValueChange = viewModel::setTitle,
                        label = { Text(titleLabel) },
                        placeholder = { Text("Short title (3-160 characters)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )

                    Spacer(Modifier.height(10.dp))

                    OutlinedTextField(
                        value = uiState.description,
                        onValueChange = viewModel::setDescription,
                        label = { Text("Details") },
                        placeholder = { Text(descriptionPlaceholder) },
                        minLines = 4,
                        maxLines = 8,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )

                    Spacer(Modifier.height(10.dp))

                    OutlinedTextField(
                        value = uiState.contactEmail,
                        onValueChange = viewModel::setContactEmail,
                        label = { Text("Reply Email (Optional)") },
                        placeholder = { Text("Only if you want a follow-up") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )

                    Spacer(Modifier.height(10.dp))

                    Text(
                        text = "Identifies App: AmniQuest ${BuildConfig.VERSION_NAME} (${BuildConfig.FLAVOR}) - Device: ${uiState.deviceSummary}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                AmniSectionCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                text = "Attach Sanitized Diagnostic Logs",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = if (uiState.logEntryCount == 0) {
                                    "No warnings, errors, or crashes recorded locally."
                                } else {
                                    "${uiState.logEntryCount} local entries (${uiState.crashCount} crash, ${uiState.errorCount} error)"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = uiState.includeLogs,
                            enabled = uiState.logEntryCount > 0,
                            onCheckedChange = viewModel::setIncludeLogs
                        )
                    }

                    if (uiState.logEntryCount > 0) {
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { showLogPreviewDialog = true },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Preview")
                            }
                            OutlinedButton(
                                onClick = {
                                    val report = AppDiagnosticLogger.buildShareableLogReport(
                                        context = context,
                                        appVersion = BuildConfig.VERSION_NAME,
                                        buildFlavor = BuildConfig.FLAVOR
                                    )
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("AmniQuest Diagnostic Report", report))
                                    Toast.makeText(context, "Sanitized report copied", Toast.LENGTH_SHORT).show()
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Copy")
                            }
                            OutlinedButton(
                                onClick = { shareCrashLog(context) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Share,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text("Share")
                            }
                        }
                    }
                }

                AmniPrimaryButton(
                    text = if (uiState.isSubmitting) "Submitting..." else "Submit to Al-Haq Studio",
                    enabled = !uiState.isSubmitting,
                    onClick = { viewModel.submit() },
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedButton(
                    onClick = {
                        runCatching {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW).apply {
                                    data = "https://github.com/alhaq-studio/amniquest/issues".toUri()
                                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                                }
                            )
                        }.onFailure {
                            Toast.makeText(context, "Unable to open browser", Toast.LENGTH_SHORT).show()
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Prefer Public GitHub Issues?")
                }

                Spacer(Modifier.height(16.dp))
                Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.systemBars))
            }
        }
    }

    if (showLogPreviewDialog) {
        Dialog(onDismissRequest = { showLogPreviewDialog = false }) {
            AmniDialogSurface(modifier = Modifier.padding(8.dp)) {
                Text(
                    text = "Sanitized Diagnostic Logs Preview",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Only this redacted snippet is attached if you keep Attach Sanitized Diagnostic Logs turned on.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp)
                ) {
                    Box(modifier = Modifier.verticalScroll(rememberScrollState()).padding(10.dp)) {
                        Text(
                            text = uiState.logPreviewText.ifBlank { "No diagnostic log entries recorded." },
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                AmniPrimaryButton(
                    text = "Close",
                    onClick = { showLogPreviewDialog = false },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
