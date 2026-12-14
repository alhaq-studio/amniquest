package com.alhaq.amniquest.app.screens.settings

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.alhaq.amniquest.BuildConfig
import com.alhaq.amniquest.OnboardActivity
import com.alhaq.amniquest.app.navigation.RootRoute
import com.alhaq.amniquest.app.screens.account.BackupPasswordDialog
import com.alhaq.amniquest.app.screens.account.CloudPullOptionsDialog
import com.alhaq.amniquest.app.screens.account.GeminiKeyDialog
import com.alhaq.amniquest.app.screens.account.LogoutOptionsDialog
import com.alhaq.amniquest.app.screens.account.OverwriteLocalWarningDialog
import com.alhaq.amniquest.app.screens.account.ValidationEngineDialog
import com.alhaq.amniquest.app.screens.game.InventoryItemInfoDialog
import com.alhaq.amniquest.app.screens.quest.setup.ai_snap.model.ModelDownloadDialog
import com.alhaq.amniquest.core.core.utils.managers.isSetToDefaultLauncher
import com.alhaq.amniquest.core.core.utils.managers.openDefaultLauncherSettings
import com.alhaq.amniquest.core.utils.BackupManager
import com.alhaq.amniquest.core.utils.LocalBackupKind
import com.alhaq.amniquest.core.utils.RestoreResult
import com.alhaq.amniquest.data.game.InventoryItem
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    navController: NavController,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val scrollState = rememberScrollState()

    val userInfo by viewModel.userInfoState.collectAsState()
    val customizationInfo by viewModel.customizationInfo.collectAsState()
    val inventory by viewModel.inventory.collectAsState()
    val isCloudSyncEnabled by viewModel.isCloudSyncEnabled.collectAsState()
    val linkedGoogleEmail by viewModel.linkedGoogleEmail.collectAsState()
    val localBackupStatus by viewModel.localBackupStatus.collectAsState()
    val entitlementState by viewModel.entitlementState.collectAsState()

    var selectedInventoryItem by remember { mutableStateOf<InventoryItem?>(null) }
    var isEditionInfoDialogVisible by remember { mutableStateOf(false) }
    var isExportPasswordDialogVisible by remember { mutableStateOf(false) }
    var isImportPasswordDialogVisible by remember { mutableStateOf(false) }
    var pendingExportPassword by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingImportContent by remember { mutableStateOf<String?>(null) }
    var isCloudPullOptionsDialogVisible by remember { mutableStateOf(false) }
    var isOverwriteWarningDialogVisible by remember { mutableStateOf(false) }
    var pendingOverwriteAfterBackup by rememberSaveable { mutableStateOf(false) }
    var hasSavedBackupForOverwrite by rememberSaveable { mutableStateOf(false) }

    var isGeminiKeyDialogVisible by remember { mutableStateOf(false) }
    var isValidationEngineDialogVisible by remember { mutableStateOf(false) }
    val isModelDownloadDialogVisible = remember { mutableStateOf(false) }
    var isLogoutDialogVisible by remember { mutableStateOf(false) }
    var isConnectAccountDialogVisible by remember { mutableStateOf(false) }
    var isDeleteAmniQuestDialogVisible by remember { mutableStateOf(false) }
    var clearLocalOnDelete by rememberSaveable { mutableStateOf(false) }
    var isDeletingProfile by remember { mutableStateOf(false) }
    var isRestoreSourcePickerVisible by remember { mutableStateOf(false) }
    var wrongFileGuidanceMessage by remember { mutableStateOf<String?>(null) }
    var isRunningAutoBackupNow by remember { mutableStateOf(false) }

    var isBackupExpanded by rememberSaveable { mutableStateOf(false) }
    var isCloudExpanded by rememberSaveable { mutableStateOf(false) }
    var isLauncherExpanded by rememberSaveable { mutableStateOf(false) }
    var isStoreExpanded by rememberSaveable { mutableStateOf(false) }
    var isAiExpanded by rememberSaveable { mutableStateOf(false) }
    var isSystemExpanded by rememberSaveable { mutableStateOf(false) }

    var isDefaultLauncher by remember { mutableStateOf(isSetToDefaultLauncher(context)) }
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, context) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                isDefaultLauncher = isSetToDefaultLauncher(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }
    val windowInfo = LocalWindowInfo.current
    LaunchedEffect(windowInfo.isWindowFocused) {
        if (windowInfo.isWindowFocused) {
            isDefaultLauncher = isSetToDefaultLauncher(context)
        }
    }

    val startRestorePayload: (String, Boolean) -> Unit = { normalized, fromManualPicker ->
        if (BackupManager.isEncryptedBackupPayload(normalized)) {
            pendingImportContent = normalized
            isImportPasswordDialogVisible = true
        } else {
            viewModel.restoreData(normalized, null) { result ->
                when (result) {
                    is RestoreResult.Success -> {
                        Toast.makeText(context, "Backup restored successfully!", Toast.LENGTH_SHORT).show()
                    }
                    is RestoreResult.PartialSuccess -> {
                        Toast.makeText(context, result.summary, Toast.LENGTH_LONG).show()
                    }
                    is RestoreResult.Failure -> {
                        if (fromManualPicker) {
                            wrongFileGuidanceMessage = viewModel.buildWrongRestoreFileGuidance(result.reason)
                        } else {
                            Toast.makeText(context, result.reason, Toast.LENGTH_LONG).show()
                        }
                    }
                }
            }
        }
    }

    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
        onResult = { treeUri ->
            if (treeUri != null) {
                viewModel.connectExternalBackupFolder(treeUri) { res ->
                    res.onSuccess { label ->
                        Toast.makeText(context, "Backup folder connected: $label", Toast.LENGTH_SHORT).show()
                    }.onFailure { err ->
                        Toast.makeText(context, err.message ?: "Could not connect folder", Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
    )

    val backupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
        onResult = { uri ->
            val pwd = pendingExportPassword
            pendingExportPassword = null
            if (uri == null) {
                pendingOverwriteAfterBackup = false
                return@rememberLauncherForActivityResult
            }
            viewModel.exportBackupToUri(uri, pwd) { result ->
                result.onSuccess { bytesWritten ->
                    Toast.makeText(
                        context,
                        "Backup exported successfully ($bytesWritten bytes)",
                        Toast.LENGTH_SHORT
                    ).show()
                    if (pendingOverwriteAfterBackup) {
                        pendingOverwriteAfterBackup = false
                        hasSavedBackupForOverwrite = true
                        isOverwriteWarningDialogVisible = true
                    }
                }.onFailure { err ->
                    pendingOverwriteAfterBackup = false
                    Toast.makeText(
                        context,
                        "Failed to export backup: ${err.message ?: "Unknown error"}",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }
    )

    val restoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri ->
            uri?.let {
                try {
                    val rawStr = context.contentResolver.openInputStream(it)?.use { stream ->
                        stream.bufferedReader().use { reader -> reader.readText() }
                    }
                    if (rawStr == null) {
                        wrongFileGuidanceMessage = viewModel.buildWrongRestoreFileGuidance("Unable to read selected file")
                        return@let
                    }
                    val normalized = BackupManager.normalizeBackupInput(rawStr)
                    if (normalized.isEmpty()) {
                        wrongFileGuidanceMessage = viewModel.buildWrongRestoreFileGuidance("Selected backup file is empty")
                        return@let
                    }
                    startRestorePayload(normalized, true)
                } catch (e: Exception) {
                    wrongFileGuidanceMessage = viewModel.buildWrongRestoreFileGuidance("Could not read file: ${e.message}")
                }
            }
        }
    )

    ModelDownloadDialog(
        allowSkipping = true,
        modelDownloadDialogVisible = isModelDownloadDialogVisible
    )

    if (isConnectAccountDialogVisible) {
        com.alhaq.amniquest.app.screens.account.ConnectAccountDialog(
            userRepository = viewModel.userRepository,
            googleAuthProvider = viewModel.googleAuthProvider,
            onDismiss = { isConnectAccountDialogVisible = false },
            onSuccess = {
                isConnectAccountDialogVisible = false
            }
        )
    }

    if (isGeminiKeyDialogVisible) {
        GeminiKeyDialog(
            currentKey = viewModel.getGeminiApiKey(),
            onSave = { viewModel.saveGeminiApiKey(it) },
            onDismiss = { isGeminiKeyDialogVisible = false }
        )
    }

    if (isValidationEngineDialogVisible) {
        ValidationEngineDialog(
            currentEngine = viewModel.getValidationEngine(),
            onSave = { engine ->
                viewModel.saveValidationEngine(engine)
                if (engine == "gemini_api" && viewModel.getGeminiApiKey().isEmpty()) {
                    isGeminiKeyDialogVisible = true
                } else if (engine == "local") {
                    isModelDownloadDialogVisible.value = true
                }
            },
            onDismiss = { isValidationEngineDialogVisible = false }
        )
    }

    if (isExportPasswordDialogVisible) {
        BackupPasswordDialog(
            title = "Export Encrypted Backup",
            confirmLabel = "Choose File",
            onConfirm = { pwd ->
                pendingExportPassword = pwd.ifEmpty { null }
                backupLauncher.launch("amniquest_backup.json")
            },
            onDismiss = {
                pendingOverwriteAfterBackup = false
                isExportPasswordDialogVisible = false
            }
        )
    }

    if (isCloudPullOptionsDialogVisible) {
        CloudPullOptionsDialog(
            onMergeWithLocal = {
                viewModel.syncCloudData { success ->
                    if (success) {
                        Toast.makeText(context, "Merging cloud and local data...", Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(context, "Please sign in with your Amni Account to sync", Toast.LENGTH_SHORT).show()
                        isConnectAccountDialogVisible = true
                    }
                }
            },
            onSelectOverwriteLocal = {
                isOverwriteWarningDialogVisible = true
            },
            onDismiss = { isCloudPullOptionsDialogVisible = false }
        )
    }

    if (isOverwriteWarningDialogVisible) {
        OverwriteLocalWarningDialog(
            hasCompletedLocalBackup = hasSavedBackupForOverwrite,
            onBackupLocallyFirst = {
                pendingOverwriteAfterBackup = true
                isExportPasswordDialogVisible = true
            },
            onConfirmOverwrite = {
                hasSavedBackupForOverwrite = false
                viewModel.forceOverwriteFromCloud { success ->
                    if (success) {
                        Toast.makeText(context, "Overwriting local data from cloud...", Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(context, "Please sign in with your Amni Account to pull", Toast.LENGTH_SHORT).show()
                        isConnectAccountDialogVisible = true
                    }
                }
            },
            onDismiss = { isOverwriteWarningDialogVisible = false }
        )
    }

    if (isImportPasswordDialogVisible) {
        BackupPasswordDialog(
            title = "Decrypt & Restore Backup",
            confirmLabel = "Restore",
            onConfirm = { pwd ->
                pendingImportContent?.let { content ->
                    viewModel.restoreData(content, pwd.ifEmpty { null }) { result ->
                        when (result) {
                            is RestoreResult.Success -> {
                                Toast.makeText(context, "Backup restored successfully!", Toast.LENGTH_SHORT).show()
                            }
                            is RestoreResult.PartialSuccess -> {
                                Toast.makeText(context, result.summary, Toast.LENGTH_LONG).show()
                            }
                            is RestoreResult.Failure -> {
                                Toast.makeText(context, result.reason, Toast.LENGTH_LONG).show()
                            }
                        }
                    }
                }
            },
            onDismiss = { isImportPasswordDialogVisible = false }
        )
    }

    if (isRestoreSourcePickerVisible) {
        val dateFmt = remember { SimpleDateFormat("MMM d, yyyy h:mm a", Locale.getDefault()) }
        AlertDialog(
            onDismissRequest = { isRestoreSourcePickerVisible = false },
            title = { Text("Restore Backup") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Choose an automatic snapshot stored safely on this device, or pick an exported backup file.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (localBackupStatus.entries.isEmpty()) {
                        Text(
                            text = "No internal auto-backups or pre-sync snapshots yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        localBackupStatus.entries.take(5).forEach { entry ->
                            val badge = if (entry.kind == LocalBackupKind.PRE_SYNC) "Pre-Sync Snapshot" else "Auto-Backup"
                            OutlinedButton(
                                onClick = {
                                    isRestoreSourcePickerVisible = false
                                    val payload = viewModel.readLocalEntryPayload(entry)
                                    if (payload != null) {
                                        startRestorePayload(payload, false)
                                    } else {
                                        Toast.makeText(context, "Could not read local snapshot", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    Text(badge, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        text = "${dateFmt.format(Date(entry.timestampMs))} (${entry.fileName})",
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            }
                        }
                    }
                    Button(
                        onClick = {
                            isRestoreSourcePickerVisible = false
                            restoreLauncher.launch(
                                arrayOf(
                                    "application/json",
                                    "text/plain",
                                    "application/octet-stream",
                                    "*/*"
                                )
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Choose Backup File...")
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { isRestoreSourcePickerVisible = false }) { Text("Cancel") }
            }
        )
    }

    wrongFileGuidanceMessage?.let { guidance ->
        val fallbackEntry = localBackupStatus.latestAutoEntry ?: localBackupStatus.latestPreSyncEntry
        AlertDialog(
            onDismissRequest = { wrongFileGuidanceMessage = null },
            title = { Text("Backup File Not Recognized") },
            text = { Text(guidance, style = MaterialTheme.typography.bodyMedium) },
            confirmButton = {
                if (fallbackEntry != null) {
                    Button(onClick = {
                        wrongFileGuidanceMessage = null
                        val payload = viewModel.readLocalEntryPayload(fallbackEntry)
                        if (payload != null) {
                            startRestorePayload(payload, false)
                        }
                    }) {
                        Text("Restore Latest Auto-Backup")
                    }
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(onClick = {
                        wrongFileGuidanceMessage = null
                        restoreLauncher.launch(arrayOf("*/*"))
                    }) {
                        Text("Pick Another File")
                    }
                    TextButton(onClick = { wrongFileGuidanceMessage = null }) {
                        Text("Close")
                    }
                }
            }
        )
    }

    if (isLogoutDialogVisible) {
        LogoutOptionsDialog(
            onConfirm = { mode ->
                isLogoutDialogVisible = false
                viewModel.logOut(mode) {
                    Toast.makeText(
                        context,
                        "Signed out of Amni Account. Cloud sync is now off and local data is preserved.",
                        Toast.LENGTH_LONG
                    ).show()
                }
            },
            onDismiss = { isLogoutDialogVisible = false }
        )
    }

    if (isDeleteAmniQuestDialogVisible) {
        AlertDialog(
            onDismissRequest = {
                if (!isDeletingProfile) isDeleteAmniQuestDialogVisible = false
            },
            title = { Text("Delete AmniQuest Profile") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "This deletes your AmniQuest cloud profile, @username, synced quests, stats, and avatar from AmniQuest servers."
                    )
                    Text(
                        "Your shared Al-Haq Studio / AmniShield account will NOT be deleted. To delete your global ecosystem account across apps, use AmniShield or visit alhaq.uk/amniquest/delete-account.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !isDeletingProfile) {
                                clearLocalOnDelete = !clearLocalOnDelete
                            },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = clearLocalOnDelete,
                            enabled = !isDeletingProfile,
                            onCheckedChange = { clearLocalOnDelete = it }
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Also clear local profile name and avatar on this device",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !isDeletingProfile,
                    onClick = {
                        isDeletingProfile = true
                        viewModel.deleteAmniQuestCloudProfile(clearLocalOnDelete) { res ->
                            isDeletingProfile = false
                            isDeleteAmniQuestDialogVisible = false
                            res.onSuccess {
                                Toast.makeText(
                                    context,
                                    "AmniQuest cloud profile deleted. Your global Amni Account remains intact.",
                                    Toast.LENGTH_LONG
                                ).show()
                            }.onFailure { err ->
                                Toast.makeText(
                                    context,
                                    err.message ?: "Failed to delete AmniQuest cloud profile.",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text(if (isDeletingProfile) "Deleting..." else "Delete AmniQuest Data")
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(
                        enabled = !isDeletingProfile,
                        onClick = {
                            runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, "https://alhaq.uk/amniquest/delete-account".toUri())
                                )
                            }
                        }
                    ) {
                        Text("Global Portal")
                    }
                    TextButton(
                        enabled = !isDeletingProfile,
                        onClick = { isDeleteAmniQuestDialogVisible = false }
                    ) {
                        Text("Cancel")
                    }
                }
            }
        )
    }

    if (selectedInventoryItem != null) {
        val count = inventory[selectedInventoryItem!!] ?: 0
        InventoryItemInfoDialog(
            reward = selectedInventoryItem!!,
            isBoosterActive = viewModel.isBoosterActive(selectedInventoryItem!!),
            itemCount = count,
            onUseRequest = {
                viewModel.useInventoryItem(selectedInventoryItem!!, navController)
            },
            onOpenStoreRequest = {
                navController.navigate(RootRoute.Store.route)
            },
            onDismissRequest = {
                selectedInventoryItem = null
            }
        )
    }

    if (isEditionInfoDialogVisible) {
        AlertDialog(
            onDismissRequest = { isEditionInfoDialogVisible = false },
            title = { Text("App Edition & Licensing") },
            text = {
                val isFdroid = BuildConfig.FLAVOR.contains("fdroid", ignoreCase = true)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        if (isFdroid)
                            "You are running the F-Droid FOSS Edition of AmniQuest. This build is strictly free of proprietary tracking libraries and Play Services dependencies."
                        else
                            "You are running the Google Play Edition of AmniQuest with support for Google Play billing."
                    )
                    Text(
                        "Zero-Knowledge Guarantee: Habit tracking and photo habit verification execute 100% locally on your device. Captures and personal data are never transmitted to external servers.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = {
                        isEditionInfoDialogVisible = false
                        navController.navigate(RootRoute.Store.route)
                    }) {
                        Text("Supporter Pass")
                    }
                    TextButton(onClick = {
                        isEditionInfoDialogVisible = false
                        navController.navigate(RootRoute.TermsScreen.route)
                    }) {
                        Text("Terms & Privacy")
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { isEditionInfoDialogVisible = false }) {
                    Text("Close")
                }
            }
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0)
    ) { innerPadding ->
        val backupFmt = remember { SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()) }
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
                    .padding(horizontal = 16.dp)
                    .verticalScroll(scrollState)
            ) {
                // Top Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(WindowInsets.statusBarsIgnoringVisibility.asPaddingValues())
                        .padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Settings & Controls",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                // Compact Account Summary Card (always visible)
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { navController.navigate(RootRoute.SetupProfile.route) }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.AccountCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(32.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            val primaryName = userInfo.full_name.ifBlank {
                                userInfo.username.ifBlank { "Local User" }
                            }
                            val modeLabel = if (userInfo.isAnonymous) "Offline / Local Mode" else "Amni Account"
                            val handlePrefix = userInfo.username.takeIf { it.isNotBlank() }?.let { "@$it - " } ?: ""
                            Text(
                                text = primaryName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "$handlePrefix$modeLabel",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        OutlinedButton(
                            onClick = { navController.navigate(RootRoute.SetupProfile.route) }
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("Edit")
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                // 1. Local Backup Accordion
                val backupSubtitle = when {
                    localBackupStatus.externalFolderError != null -> "External folder needs reconnect"
                    localBackupStatus.autoBackupEnabled -> {
                        val cadence = if (localBackupStatus.autoBackupIntervalDays == 1) "Daily" else "Weekly"
                        val lastLabel = if (localBackupStatus.lastAutoTimestampMs > 0L) {
                            "Last: ${backupFmt.format(Date(localBackupStatus.lastAutoTimestampMs))}"
                        } else {
                            "Scheduled"
                        }
                        "Auto ($cadence) - $lastLabel"
                    }
                    else -> "Manual backups only"
                }
                val backupSubtitleColor = if (localBackupStatus.externalFolderError != null) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
                ExpandableSettingsSection(
                    title = "Local Backup",
                    subtitle = backupSubtitle,
                    subtitleColor = backupSubtitleColor,
                    icon = Icons.Default.Lock,
                    expanded = isBackupExpanded,
                    onToggleExpand = { isBackupExpanded = !isBackupExpanded }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { isExportPasswordDialogVisible = true },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Backup Data")
                        }
                        OutlinedButton(
                            onClick = {
                                viewModel.refreshLocalBackupStatus()
                                isRestoreSourcePickerVisible = true
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Restore Data")
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                    Text(
                                        text = "Automatic Local Backup",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "Works offline with or without an account. Also saves a pre-sync snapshot before cloud overwrites.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = localBackupStatus.autoBackupEnabled,
                                    onCheckedChange = { enabled ->
                                        viewModel.setAutoBackupSettings(enabled, localBackupStatus.autoBackupIntervalDays)
                                    }
                                )
                            }

                            if (localBackupStatus.autoBackupEnabled) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FilterChip(
                                        selected = localBackupStatus.autoBackupIntervalDays == 1,
                                        onClick = { viewModel.setAutoBackupSettings(true, 1) },
                                        label = { Text("Daily") }
                                    )
                                    FilterChip(
                                        selected = localBackupStatus.autoBackupIntervalDays == 7,
                                        onClick = { viewModel.setAutoBackupSettings(true, 7) },
                                        label = { Text("Weekly") }
                                    )
                                }
                            }

                            val autoText = if (localBackupStatus.lastAutoTimestampMs > 0L) {
                                "Last internal auto-backup: ${backupFmt.format(Date(localBackupStatus.lastAutoTimestampMs))}"
                            } else {
                                "Last internal auto-backup: Pending schedule"
                            }
                            Text(autoText, style = MaterialTheme.typography.bodySmall)

                            if (localBackupStatus.lastPreSyncTimestampMs > 0L) {
                                Text(
                                    text = "Last pre-sync snapshot: ${backupFmt.format(Date(localBackupStatus.lastPreSyncTimestampMs))}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            val folderDesc = if (localBackupStatus.externalFolderConnected && !localBackupStatus.externalFolderLabel.isNullOrBlank()) {
                                "External folder mirror: ${localBackupStatus.externalFolderLabel}"
                            } else {
                                "External folder mirror: Not connected (optional; survives uninstall)"
                            }
                            Text(
                                text = folderDesc,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            localBackupStatus.externalFolderError?.let { extErr ->
                                Text(
                                    text = extErr,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { folderPickerLauncher.launch(null) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        when {
                                            localBackupStatus.externalFolderError != null -> "Reconnect Folder"
                                            localBackupStatus.externalFolderConnected -> "Change Folder"
                                            else -> "Choose Folder"
                                        }
                                    )
                                }
                                OutlinedButton(
                                    enabled = !isRunningAutoBackupNow,
                                    onClick = {
                                        isRunningAutoBackupNow = true
                                        viewModel.runAutoBackupNow { res ->
                                            isRunningAutoBackupNow = false
                                            res.onSuccess { name ->
                                                Toast.makeText(context, "Saved snapshot: $name", Toast.LENGTH_SHORT).show()
                                            }.onFailure { err ->
                                                Toast.makeText(context, "Auto-backup failed: ${err.message}", Toast.LENGTH_LONG).show()
                                            }
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(if (isRunningAutoBackupNow) "Saving..." else "Back Up Now")
                                }
                            }

                            if (localBackupStatus.externalFolderConnected) {
                                TextButton(onClick = { viewModel.disconnectExternalBackupFolder() }) {
                                    Text("Disconnect External Folder")
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                // 2. Cloud & Sync Accordion (greyed out when anonymous, master switch when signed in)
                val cloudSubtitle = when {
                    userInfo.isAnonymous -> "Unavailable in Local Mode - sign in to enable"
                    !entitlementState.hasCloudAccess -> "Cloud & Community Pass required for Cloud Sync"
                    !isCloudSyncEnabled -> "All cloud features off (Local only)"
                    userInfo.needsSync -> "On - Unsynced local changes"
                    else -> "On - Synced with Cloud"
                }
                val cloudSubtitleColor = when {
                    userInfo.isAnonymous || !entitlementState.hasCloudAccess || !isCloudSyncEnabled -> MaterialTheme.colorScheme.onSurfaceVariant
                    userInfo.needsSync -> MaterialTheme.colorScheme.tertiary
                    else -> MaterialTheme.colorScheme.primary
                }
                ExpandableSettingsSection(
                    title = "Cloud & Sync",
                    subtitle = cloudSubtitle,
                    subtitleColor = cloudSubtitleColor,
                    icon = Icons.Default.Refresh,
                    expanded = isCloudExpanded,
                    onToggleExpand = { isCloudExpanded = !isCloudExpanded },
                    enabled = !userInfo.isAnonymous,
                    headerAction = {
                        if (userInfo.isAnonymous) {
                            TextButton(onClick = { isConnectAccountDialogVisible = true }) {
                                Text("Sign In")
                            }
                        } else {
                            Switch(
                                checked = isCloudSyncEnabled && entitlementState.hasCloudAccess,
                                onCheckedChange = { enabled ->
                                    if (enabled && !entitlementState.hasCloudAccess) {
                                        Toast.makeText(
                                            context,
                                            "Cloud & Community Pass required. Opening Store plans.",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                        navController.navigate(RootRoute.Store.route)
                                        return@Switch
                                    }
                                    viewModel.setCloudSyncEnabled(enabled)
                                    if (enabled) {
                                        viewModel.syncCloudData { success ->
                                            if (!success) {
                                                Toast.makeText(context, "Please sign in with your Amni Account to sync", Toast.LENGTH_SHORT).show()
                                                isConnectAccountDialogVisible = true
                                            }
                                        }
                                    } else {
                                        Toast.makeText(
                                            context,
                                            "Cloud sync and Community Hub turned off. Local data preserved.",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                }
                            )
                        }
                    }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                text = "Cloud & Community Pass",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = if (entitlementState.hasCloudAccess) {
                                    "Active (${entitlementState.interval ?: entitlementState.source})"
                                } else {
                                    "Free Local Plan - Subscribe for Cloud Sync & Community Hub"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (entitlementState.hasCloudAccess) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                        if (entitlementState.hasCloudAccess) {
                            TextButton(onClick = { viewModel.refreshCloudEntitlement() }) {
                                Text("Refresh")
                            }
                        }
                        OutlinedButton(onClick = { navController.navigate(RootRoute.Store.route) }) {
                            Text(if (entitlementState.hasCloudAccess) "Plans" else "View Plans")
                        }
                    }

                    Text(
                        text = "Turn off the switch above to disable all cloud sync and Community Hub features while keeping your data local.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            enabled = isCloudSyncEnabled && entitlementState.hasCloudAccess,
                            onClick = {
                                viewModel.syncCloudData { success ->
                                    if (success) {
                                        Toast.makeText(context, "Cloud sync completed", Toast.LENGTH_SHORT).show()
                                    } else if (!entitlementState.hasCloudAccess) {
                                        Toast.makeText(context, "Cloud & Community Pass required", Toast.LENGTH_SHORT).show()
                                        navController.navigate(RootRoute.Store.route)
                                    } else {
                                        Toast.makeText(context, "Please sign in with your Amni Account to sync", Toast.LENGTH_SHORT).show()
                                        isConnectAccountDialogVisible = true
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Sync Now")
                        }

                        OutlinedButton(
                            enabled = !userInfo.isAnonymous,
                            onClick = {
                                hasSavedBackupForOverwrite = false
                                isCloudPullOptionsDialogVisible = true
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Pull from Cloud")
                        }
                    }

                    if (viewModel.isGoogleAuthSupported) {
                        Spacer(Modifier.height(12.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Google Account", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                Text(
                                    text = if (linkedGoogleEmail.isNotBlank()) "Linked ($linkedGoogleEmail)" else "Link with your matching Google email",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (linkedGoogleEmail.isNotBlank()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (linkedGoogleEmail.isBlank()) {
                                OutlinedButton(
                                    onClick = {
                                        viewModel.linkWithGoogle(context) { result ->
                                            result.onSuccess { email ->
                                                Toast.makeText(context, "Linked with Google ($email)", Toast.LENGTH_LONG).show()
                                            }.onFailure { err ->
                                                if (err !is com.alhaq.amniquest.auth.GoogleSupabaseAuthHelper.CancellationError) {
                                                    Toast.makeText(context, err.message ?: "Google link failed", Toast.LENGTH_LONG).show()
                                                }
                                            }
                                        }
                                    }
                                ) {
                                    Text("Link Google")
                                }
                            } else {
                                Text(
                                    text = "[OK]",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

                    Button(
                        onClick = { isLogoutDialogVisible = true },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Sign Out")
                    }

                    Spacer(Modifier.height(8.dp))

                    OutlinedButton(
                        onClick = {
                            clearLocalOnDelete = false
                            isDeleteAmniQuestDialogVisible = true
                        },
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Delete AmniQuest Profile & Cloud Data")
                    }
                }

                Spacer(Modifier.height(12.dp))

                // 3. Launcher & Privacy Accordion
                val launcherSubtitle = "${if (isDefaultLauncher) "Default Home" else "Not Default Home"} - ${customizationInfo.appListLayout} - ${if (customizationInfo.is24Hr) "24h" else "12h"}"
                ExpandableSettingsSection(
                    title = "Launcher & Privacy",
                    subtitle = launcherSubtitle,
                    icon = Icons.Default.Settings,
                    expanded = isLauncherExpanded,
                    onToggleExpand = { isLauncherExpanded = !isLauncherExpanded }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text("Default Home App", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text(
                                text = if (isDefaultLauncher) "AmniQuest is your default launcher" else "Not set as default home app",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isDefaultLauncher) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (isDefaultLauncher) {
                            Text(
                                text = "[OK]",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        } else {
                            OutlinedButton(onClick = { openDefaultLauncherSettings(context) }) {
                                Text("Set Default")
                            }
                        }
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Habit Privacy Mode", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text("Obfuscate habit names on home and widgets", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = customizationInfo.habitPrivacyMode,
                            onCheckedChange = { viewModel.setHabitPrivacyMode(it) }
                        )
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))

                    Text("Drawer Layout View", style = MaterialTheme.typography.labelMedium)
                    Spacer(Modifier.height(6.dp))
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("List" to "List (Default)", "Compact" to "Compact", "Grid2" to "Grid 2x", "Grid3" to "Grid 3x", "Grid4" to "Grid 4x").forEach { (key, label) ->
                            FilterChip(
                                selected = customizationInfo.appListLayout == key,
                                onClick = { viewModel.setAppListLayout(key) },
                                label = { Text(label) }
                            )
                        }
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Show App Icons", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        Switch(
                            checked = customizationInfo.showAppIcons,
                            onCheckedChange = { viewModel.setShowAppIcons(it) }
                        )
                    }

                    if (customizationInfo.showAppIcons) {
                        Spacer(Modifier.height(8.dp))
                        Text("App Icon Size", style = MaterialTheme.typography.labelMedium)
                        Spacer(Modifier.height(4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf("Small" to "Small (28dp)", "Medium" to "Medium (40dp)", "Large" to "Large (52dp)").forEach { (key, label) ->
                                FilterChip(
                                    selected = customizationInfo.appIconSize == key,
                                    onClick = { viewModel.setAppIconSize(key) },
                                    label = { Text(label) }
                                )
                            }
                        }
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))

                    Text("Default Sort Order", style = MaterialTheme.typography.labelMedium)
                    Spacer(Modifier.height(6.dp))
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            "Alphabetical" to "Alphabetical (A-Z)",
                            "ReverseAlphabetical" to "Reverse (Z-A)",
                            "MostUsed" to "Most Used",
                            "InstallDate" to "Install Date"
                        ).forEach { (key, label) ->
                            FilterChip(
                                selected = customizationInfo.appSortOrder == key,
                                onClick = { viewModel.setAppSortOrder(key) },
                                label = { Text(label) }
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    Text("Default Group By", style = MaterialTheme.typography.labelMedium)
                    Spacer(Modifier.height(6.dp))
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            "None" to "None",
                            "Alphabet" to "Alphabet (A-Z)",
                            "Category" to "Category",
                            "InstallDate" to "Install Date",
                            "Status" to "Habit Status"
                        ).forEach { (key, label) ->
                            FilterChip(
                                selected = customizationInfo.appGroupBy == key,
                                onClick = { viewModel.setAppGroupBy(key) },
                                label = { Text(label) }
                            )
                        }
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Auto-Open Keyboard", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text("Pop up soft keyboard immediately upon opening drawer", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = customizationInfo.autoFocusSearch,
                            onCheckedChange = { viewModel.setAutoFocusSearch(it) }
                        )
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))

                    Text("Clock Typography Style", style = MaterialTheme.typography.labelMedium)
                    Spacer(Modifier.height(6.dp))
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("Light" to "Light", "Regular" to "Regular", "Bold" to "Bold", "Black" to "Black").forEach { (key, label) ->
                            FilterChip(
                                selected = customizationInfo.clockStyle == key,
                                onClick = { viewModel.setClockStyle(key) },
                                label = { Text(label) }
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    Text(
                        text = "Clock Size: ${customizationInfo.clockSizeSp.toInt()}sp",
                        style = MaterialTheme.typography.labelMedium
                    )
                    Spacer(Modifier.height(4.dp))
                    var clockSizeSlider by remember(customizationInfo.clockSizeSp) {
                        mutableFloatStateOf(customizationInfo.clockSizeSp)
                    }
                    Slider(
                        value = clockSizeSlider,
                        onValueChange = { clockSizeSlider = it },
                        onValueChangeFinished = {
                            viewModel.setClockSizeSp(clockSizeSlider)
                        },
                        valueRange = 24f..64f
                    )

                    Spacer(Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("24-Hour Clock", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        Switch(
                            checked = customizationInfo.is24Hr,
                            onCheckedChange = { viewModel.setIs24Hr(it) }
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))

                // 4. Store & Inventory Accordion
                val totalInventoryCount = inventory.values.sum()
                ExpandableSettingsSection(
                    title = "Store & Inventory",
                    subtitle = "$totalInventoryCount item(s) in inventory",
                    icon = Icons.Default.ShoppingCart,
                    expanded = isStoreExpanded,
                    onToggleExpand = { isStoreExpanded = !isStoreExpanded }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { navController.navigate(RootRoute.SetCoinRewardRatio.route) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Reward Ratio")
                        }
                        Button(
                            onClick = { navController.navigate(RootRoute.Store.route) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.ShoppingCart, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Open Store")
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    Text(
                        text = "Inventory Stock Overview",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(6.dp))
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            InventoryItem.XP_BOOSTER to "XP Booster",
                            InventoryItem.STREAK_FREEZER to "Streak Freezer",
                            InventoryItem.QUEST_SKIPPER to "Quest Skipper",
                            InventoryItem.REWARD_TIME_EDITOR to "Time Editor",
                            InventoryItem.DISTRACTION_ADDER to "Adder Tool",
                            InventoryItem.DISTRACTION_REMOVER to "Remover Tool"
                        ).forEach { (item, label) ->
                            val count = inventory[item] ?: 0
                            SuggestionChip(
                                onClick = { selectedInventoryItem = item },
                                label = { Text("$label: $count") }
                            )
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                // 5. On-Device AI & Models Accordion
                val currentEngine = viewModel.getValidationEngine()
                val engineShort = if (currentEngine == "gemini_api") "Gemini API" else "SigLIP 2 ONNX"
                val engineLabel = when (currentEngine) {
                    "gemini_api" -> "Private Gemini API Key"
                    else -> "Local On-Device AI (SigLIP 2 ONNX)"
                }
                val modelDiskUsage = viewModel.getLocalModelDiskUsage()
                ExpandableSettingsSection(
                    title = "On-Device AI & Models",
                    subtitle = "$engineShort - $modelDiskUsage",
                    icon = Icons.Default.Info,
                    expanded = isAiExpanded,
                    onToggleExpand = { isAiExpanded = !isAiExpanded }
                ) {
                    Text(
                        text = "Active Validation Engine: $engineLabel",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )

                    Spacer(Modifier.height(8.dp))

                    OutlinedButton(
                        onClick = { isValidationEngineDialogVisible = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Change Validation Engine")
                    }

                    Spacer(Modifier.height(12.dp))

                    Text(
                        text = "Local Model Weights Disk Usage: $modelDiskUsage",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(Modifier.height(6.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { isModelDownloadDialogVisible.value = true },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Manage Weights")
                        }
                        OutlinedButton(
                            onClick = { isGeminiKeyDialogVisible = true },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Gemini API Key")
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                // 6. System, Feedback & Diagnostics Accordion
                val isFdroidBuild = BuildConfig.FLAVOR.contains("fdroid", ignoreCase = true)
                val editionShort = if (isFdroidBuild) "F-Droid FOSS" else "Google Play"
                ExpandableSettingsSection(
                    title = "System, Feedback & Diagnostics",
                    subtitle = "$editionShort - v${BuildConfig.VERSION_NAME}",
                    icon = Icons.Default.Share,
                    expanded = isSystemExpanded,
                    onToggleExpand = { isSystemExpanded = !isSystemExpanded }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Edition & Flavor", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        SuggestionChip(
                            onClick = { isEditionInfoDialogVisible = true },
                            label = {
                                Text(
                                    if (isFdroidBuild) "F-Droid FOSS Edition" else "Google Play Edition"
                                )
                            }
                        )
                    }

                    Spacer(Modifier.height(8.dp))

                    Text(
                        text = "Zero-Knowledge Architecture: Habit tracking, photo verification, and error/crash logs execute 100% locally on your device. Diagnostic logs stay on-device unless you explicitly attach and submit them.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(Modifier.height(12.dp))

                    Button(
                        onClick = { navController.navigate("${RootRoute.FeedbackHub.route}feedback") },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Feedback, Features & Bug Reports")
                    }

                    Spacer(Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { navController.navigate(RootRoute.DiagnosticLogs.route) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("View Diagnostic Logs")
                        }
                        OutlinedButton(
                            onClick = { navController.navigate(RootRoute.TermsScreen.route) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Terms & Privacy")
                        }
                    }
                }

                Spacer(Modifier.height(24.dp))
                Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.systemBars))
            }
        }
    }
}

@Composable
fun ExpandableSettingsSection(
    title: String,
    subtitle: String,
    icon: ImageVector,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    subtitleColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    headerAction: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.6f),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        )
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (enabled) Modifier.clickable { onToggleExpand() } else Modifier)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = subtitleColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (headerAction != null) {
                    Spacer(Modifier.width(8.dp))
                    headerAction()
                }
                Spacer(Modifier.width(4.dp))
                Icon(
                    imageVector = if (expanded && enabled) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                    contentDescription = if (expanded && enabled) "Collapse $title" else "Expand $title",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            AnimatedVisibility(visible = expanded && enabled) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 16.dp)
                ) {
                    HorizontalDivider(modifier = Modifier.padding(bottom = 12.dp))
                    content()
                }
            }
        }
    }
}
