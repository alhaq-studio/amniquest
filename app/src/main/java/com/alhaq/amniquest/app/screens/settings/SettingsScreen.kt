package com.alhaq.amniquest.app.screens.settings

import android.app.Activity
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import com.alhaq.amniquest.core.utils.BackupManager
import com.alhaq.amniquest.core.utils.RestoreResult
import com.alhaq.amniquest.data.game.InventoryItem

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
                        Toast.makeText(context, "Unable to read backup file", Toast.LENGTH_SHORT).show()
                        return@let
                    }
                    val normalized = BackupManager.normalizeBackupInput(rawStr)
                    if (normalized.isEmpty()) {
                        Toast.makeText(context, "Backup file is empty", Toast.LENGTH_SHORT).show()
                        return@let
                    }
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
                                    Toast.makeText(context, result.reason, Toast.LENGTH_LONG).show()
                                }
                            }
                        }
                    }
                } catch (e: Exception) {
                    Toast.makeText(context, "Error reading file: ${e.message}", Toast.LENGTH_SHORT).show()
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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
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

            // 1. Profile & Account Controls
            SettingsCard(
                title = "Profile & Account",
                icon = Icons.Default.Lock
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { navController.navigate(RootRoute.SetupProfile.route) }
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = userInfo.username.ifEmpty { "Local User" },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (userInfo.isAnonymous) "Offline / Local Mode" else "Amni Account (Signed In)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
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

                if (userInfo.isAnonymous) {
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { isConnectAccountDialogVisible = true }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Cloud Sync", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text(
                                text = "Off — sign in with an Amni Account to sync across devices",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = false,
                            onCheckedChange = { isConnectAccountDialogVisible = true }
                        )
                    }
                } else {
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Cloud Sync", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text(
                                text = when {
                                    !isCloudSyncEnabled -> "Cloud sync is turned off"
                                    userInfo.needsSync -> "Unsynced changes waiting for sync"
                                    else -> "Synced with Cloud"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (!isCloudSyncEnabled) MaterialTheme.colorScheme.onSurfaceVariant else if (userInfo.needsSync) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary
                            )
                        }
                        Switch(
                            checked = isCloudSyncEnabled,
                            onCheckedChange = { enabled ->
                                viewModel.setCloudSyncEnabled(enabled)
                                if (enabled) {
                                    viewModel.syncCloudData { success ->
                                        if (!success) {
                                            Toast.makeText(context, "Please sign in with your Amni Account to sync", Toast.LENGTH_SHORT).show()
                                            isConnectAccountDialogVisible = true
                                        }
                                    }
                                }
                            }
                        )
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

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

                Spacer(Modifier.height(8.dp))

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
                            restoreLauncher.launch(
                                arrayOf(
                                    "application/json",
                                    "text/plain",
                                    "application/octet-stream",
                                    "*/*"
                                )
                            )
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Restore Data")
                    }
                }

                if (!userInfo.isAnonymous) {
                    Spacer(Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                viewModel.syncCloudData { success ->
                                    if (success) {
                                        Toast.makeText(context, "Cloud sync completed", Toast.LENGTH_SHORT).show()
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

                    Spacer(Modifier.height(8.dp))

                    if (viewModel.isGoogleAuthSupported) {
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
                                    Text("Link with Google")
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

                        Spacer(Modifier.height(8.dp))
                    }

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
                }
            }

            Spacer(Modifier.height(16.dp))

            // 2. Launcher & App Drawer Controls
            SettingsCard(
                title = "Launcher & App Drawer",
                icon = Icons.Default.Settings
            ) {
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

            Spacer(Modifier.height(16.dp))

            // 3. Store & Inventory Controls
            SettingsCard(
                title = "Store & Inventory",
                icon = Icons.Default.ShoppingCart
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

            Spacer(Modifier.height(16.dp))

            // 4. On-Device AI & Models
            SettingsCard(
                title = "On-Device AI & Models",
                icon = Icons.Default.Info
            ) {
                val currentEngine = viewModel.getValidationEngine()
                val engineLabel = when (currentEngine) {
                    "gemini_api" -> "Private Gemini API Key"
                    else -> "Local On-Device AI (SigLIP 2 ONNX)"
                }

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
                    text = "Local Model Weights Disk Usage: ${viewModel.getLocalModelDiskUsage()}",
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

            Spacer(Modifier.height(16.dp))

            // 5. System & About
            SettingsCard(
                title = "System & About",
                icon = Icons.Default.Share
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
                                if (BuildConfig.FLAVOR.contains("fdroid", ignoreCase = true)) "F-Droid FOSS Edition" else "Google Play Edition"
                            )
                        }
                    )
                }

                Spacer(Modifier.height(8.dp))

                Text(
                    text = "Zero-Knowledge Architecture: Habit tracking and photo verification execute 100% locally on your device. Captures and personal data are never transmitted to external servers.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { navController.navigate(RootRoute.DiagnosticLogs.route) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Diagnostics Log")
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

@Composable
fun SettingsCard(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(bottom = 12.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            content()
        }
    }
}
