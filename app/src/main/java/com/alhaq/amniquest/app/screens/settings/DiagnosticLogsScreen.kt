package com.alhaq.amniquest.app.screens.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.alhaq.amniquest.app.navigation.RootRoute
import com.alhaq.amniquest.app.screens.account.shareCrashLog
import com.alhaq.amniquest.app.screens.components.AmniBadge
import com.alhaq.amniquest.app.screens.components.AmniFilterChip
import com.alhaq.amniquest.app.screens.components.AmniSectionCard
import com.alhaq.amniquest.app.screens.components.AmniTopBar
import com.alhaq.amniquest.core.core.utils.AppDiagnosticLogger
import com.alhaq.amniquest.core.core.utils.DiagnosticLogEntry
import com.alhaq.amniquest.core.core.utils.DiagnosticLogLevel

private enum class LogFilter(val label: String) {
    ALL("All"),
    CRASH("Crash"),
    ERROR("Error"),
    WARN("Warning")
}

@Composable
fun DiagnosticLogsScreen(navController: NavController) {
    val context = LocalContext.current
    var entries by remember { mutableStateOf<List<DiagnosticLogEntry>>(emptyList()) }
    var selectedFilter by remember { mutableStateOf(LogFilter.ALL) }

    fun reloadLogs() {
        entries = AppDiagnosticLogger.readEntries(context)
    }

    LaunchedEffect(Unit) {
        reloadLogs()
    }

    val filtered = remember(entries, selectedFilter) {
        when (selectedFilter) {
            LogFilter.ALL -> entries
            LogFilter.CRASH -> entries.filter { it.level == DiagnosticLogLevel.CRASH }
            LogFilter.ERROR -> entries.filter { it.level == DiagnosticLogLevel.ERROR }
            LogFilter.WARN -> entries.filter { it.level == DiagnosticLogLevel.WARN }
        }
    }

    val crashCount = remember(entries) { entries.count { it.level == DiagnosticLogLevel.CRASH } }
    val errorCount = remember(entries) { entries.count { it.level == DiagnosticLogLevel.ERROR } }
    val warnCount = remember(entries) { entries.count { it.level == DiagnosticLogLevel.WARN } }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            AmniTopBar(
                title = "Diagnostic Logs",
                onBack = { navController.popBackStack() },
                actions = {
                    TextButton(
                        onClick = {
                            val file = AppDiagnosticLogger.getLogFile(context)
                            val text = if (file.exists()) file.readText(Charsets.UTF_8) else ""
                            if (text.isBlank()) {
                                Toast.makeText(context, "No logs to copy", Toast.LENGTH_SHORT).show()
                            } else {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("AmniQuest Diagnostic Logs", text))
                                Toast.makeText(context, "Logs copied", Toast.LENGTH_SHORT).show()
                            }
                        }
                    ) {
                        Text("Copy")
                    }
                    IconButton(onClick = { shareCrashLog(context) }) {
                        Icon(Icons.Default.Share, contentDescription = "Share Logs")
                    }
                    IconButton(
                        onClick = {
                            AppDiagnosticLogger.clearLogs(context)
                            reloadLogs()
                            Toast.makeText(context, "Logs cleared", Toast.LENGTH_SHORT).show()
                        }
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = "Clear Logs")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(LogFilter.entries) { filter ->
                    val count = when (filter) {
                        LogFilter.ALL -> entries.size
                        LogFilter.CRASH -> crashCount
                        LogFilter.ERROR -> errorCount
                        LogFilter.WARN -> warnCount
                    }
                    AmniFilterChip(
                        label = "${filter.label} ($count)",
                        selected = selectedFilter == filter,
                        onClick = { selectedFilter = filter }
                    )
                }
            }

            OutlinedButton(
                onClick = {
                    navController.navigate("${RootRoute.FeedbackHub.route}bug_crash")
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            ) {
                Text("Review & Submit Bug / Crash Report")
            }

            if (filtered.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "No warnings, errors, or crashes recorded",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "All diagnostic logs stay 100% on-device with PII redacted.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filtered) { entry ->
                        DiagnosticLogEntryCard(entry = entry)
                    }
                }
            }
        }
    }
}

@Composable
private fun DiagnosticLogEntryCard(entry: DiagnosticLogEntry) {
    var expanded by remember { mutableStateOf(false) }

    val (containerColor, contentColor) = when (entry.level) {
        DiagnosticLogLevel.CRASH -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
        DiagnosticLogLevel.ERROR -> MaterialTheme.colorScheme.error.copy(alpha = 0.16f) to MaterialTheme.colorScheme.error
        DiagnosticLogLevel.WARN -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
    }

    AmniSectionCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = entry.details.isNotBlank()) { expanded = !expanded }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                AmniBadge(
                    text = "[${entry.level.tag}]",
                    containerColor = containerColor,
                    contentColor = contentColor
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = entry.source,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = entry.timestamp,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Text(
                text = entry.message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )

            if (entry.details.isNotBlank()) {
                if (expanded) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = entry.details,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                } else {
                    Text(
                        text = "Tap to view stack trace / details",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}
