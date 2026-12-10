package com.alhaq.amniquest.app.screens.account

import android.app.Activity
import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.core.net.toUri
import com.alhaq.amniquest.BuildConfig as AppBuildConfig
import com.alhaq.amniquest.core.core.utils.AppDiagnosticLogger
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.compose.material3.RadioButton
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.semantics.Role

import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.application
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavController
import coil.compose.rememberAsyncImagePainter
import coil.request.ImageRequest
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.alhaq.amniquest.OnboardActivity
import com.alhaq.amniquest.R
import com.alhaq.amniquest.app.navigation.RootRoute
import com.alhaq.amniquest.app.screens.game.InventoryBox
import com.alhaq.amniquest.app.screens.quest.stats.components.HeatMapChart
import com.alhaq.amniquest.app.theme.LocalCustomTheme
import com.alhaq.amniquest.auth.GoogleAuthProvider
import com.alhaq.amniquest.auth.GoogleSupabaseAuthHelper
import com.alhaq.amniquest.backed.repositories.LogoutMode
import com.alhaq.amniquest.backed.repositories.ProfileAvatarManager
import com.alhaq.amniquest.backed.repositories.UserRepository
import com.alhaq.amniquest.backed.triggerProfileSync
import com.alhaq.amniquest.backed.triggerQuestSync
import com.alhaq.amniquest.backed.triggerStatsSync
import com.alhaq.amniquest.backend.BuildConfig
import com.alhaq.amniquest.core.Supabase
import com.alhaq.amniquest.core.core.utils.formatNumber
import com.alhaq.amniquest.data.UserInfo
import com.alhaq.amniquest.data.game.InventoryItem
import com.alhaq.amniquest.data.xpToLevelUp
import java.io.File
import javax.inject.Inject
import com.alhaq.amniquest.backed.repositories.QuestRepository
import com.alhaq.amniquest.backed.repositories.StatsRepository
import com.alhaq.amniquest.backed.repositories.AppWidgetConfigDao
import com.alhaq.amniquest.core.utils.BackupManager
import com.alhaq.amniquest.core.utils.RestoreResult
import com.alhaq.amniquest.app.screens.quest.setup.ai_snap.model.ModelDownloadDialog


@HiltViewModel
class UserInfoViewModel @Inject constructor(
    application: Application,
    val userRepository: UserRepository,
    private val questRepository: QuestRepository,
    private val statsRepository: StatsRepository,
    private val widgetConfigDao: AppWidgetConfigDao,
    val googleAuthProvider: GoogleAuthProvider
) : AndroidViewModel(application) {

    val userInfoState = userRepository.userInfoState
    val customizationInfoState = userRepository.customizationInfoState
    val isCloudSyncEnabled = userRepository.cloudSyncEnabledState
    val linkedGoogleEmail = userRepository.linkedGoogleEmailState
    val isGoogleAuthSupported: Boolean get() = googleAuthProvider.isSupported
    val userInfo: UserInfo get() = userRepository.userInfo
    val totalXpForNextLevel get() = xpToLevelUp(userInfo.level)

    val xpProgress get() = if (totalXpForNextLevel > 0) (userInfo.xp.toFloat() / totalXpForNextLevel) else 0f

    fun getProfilePicLink(info: UserInfo): String? {
        val localFile = ProfileAvatarManager.getLocalAvatarFile(getApplication())
        if (localFile != null) {
            return localFile.absolutePath
        }
        return if (info.has_profile && !info.isAnonymous) {
            val userId = userRepository.getUserId()
            if (userId.isNotBlank()) ProfileAvatarManager.getRemotePublicUrl(userId) else null
        } else null
    }

    val profilePicLink get() = getProfilePicLink(userInfo)

    init {
        if (!userRepository.userInfo.isAnonymous && userRepository.isCloudSyncEnabled()) {
            triggerProfileSync(application, false)
        }
    }

    fun getGeminiApiKey(): String {
        val sp = getApplication<Application>().getSharedPreferences("private_settings", Context.MODE_PRIVATE)
        return sp.getString("gemini_api_key", "") ?: ""
    }

    fun saveGeminiApiKey(key: String) {
        val sp = getApplication<Application>().getSharedPreferences("private_settings", Context.MODE_PRIVATE)
        sp.edit().putString("gemini_api_key", key).apply()
    }

    fun getValidationEngine(): String {
        val sp = getApplication<Application>().getSharedPreferences("private_settings", Context.MODE_PRIVATE)
        val raw = sp.getString("validation_engine", "local") ?: "local"
        return if (raw == "gemini_api") "gemini_api" else "local"
    }

    fun saveValidationEngine(engine: String) {
        val sp = getApplication<Application>().getSharedPreferences("private_settings", Context.MODE_PRIVATE)
        sp.edit().putString("validation_engine", engine).apply()
    }

    fun getPrivacyModeEnabled(): Boolean {
        return userRepository.userInfo.customization_info.habitPrivacyMode
    }

    fun savePrivacyModeEnabled(enabled: Boolean) {
        userRepository.setHabitPrivacyMode(enabled)
    }

    fun exportBackupToUri(
        uri: android.net.Uri,
        password: String? = null,
        onComplete: (Result<Int>) -> Unit
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val result = try {
                val payload = BackupManager.createBackup(
                    getApplication(),
                    userRepository,
                    questRepository,
                    statsRepository,
                    widgetConfigDao,
                    password
                )
                BackupManager.writeBackupToUri(getApplication(), uri, payload)
            } catch (e: Exception) {
                android.util.Log.e("UserInfoViewModel", "Backup export failed: ${e.message}", e)
                runCatching {
                    android.provider.DocumentsContract.deleteDocument(
                        getApplication<Application>().contentResolver,
                        uri
                    )
                }
                Result.failure(e)
            }
            withContext(Dispatchers.Main) {
                onComplete(result)
            }
        }
    }

    fun backupData(password: String? = null, onComplete: (String?) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val json = BackupManager.createBackup(
                    getApplication(),
                    userRepository,
                    questRepository,
                    statsRepository,
                    widgetConfigDao,
                    password
                )
                withContext(Dispatchers.Main) {
                    onComplete(json)
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    onComplete(null)
                }
            }
        }
    }

    fun restoreData(backupJson: String, password: String? = null, onComplete: (RestoreResult) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            val result = BackupManager.restoreBackupDetailed(
                getApplication(),
                backupJson,
                userRepository,
                questRepository,
                statsRepository,
                widgetConfigDao,
                password
            )
            withContext(Dispatchers.Main) {
                onComplete(result)
            }
        }
    }

    fun mergeLocalDataToCloud(onComplete: (Boolean) -> Unit) {
        viewModelScope.launch {
            try {
                val sessionId = if (!userRepository.userInfo.isAnonymous) Supabase.awaitSession() else null
                if (!userRepository.userInfo.isAnonymous && !sessionId.isNullOrBlank()) {
                    userRepository.setCloudSyncEnabled(true)
                    com.alhaq.amniquest.backed.triggerProfileSync(getApplication(), true)
                    com.alhaq.amniquest.backed.triggerQuestSync(getApplication(), true)
                    com.alhaq.amniquest.backed.triggerStatsSync(getApplication(), true)
                    onComplete(true)
                } else {
                    onComplete(false)
                }
            } catch (e: Exception) {
                onComplete(false)
            }
        }
    }

    fun linkWithGoogle(activityContext: Context, onComplete: (Result<String>) -> Unit) {
        viewModelScope.launch {
            val result = GoogleSupabaseAuthHelper.linkWithGoogle(
                activityContext = activityContext,
                provider = googleAuthProvider,
                userRepository = userRepository
            )
            withContext(Dispatchers.Main) {
                onComplete(result)
            }
        }
    }

    fun logOut(mode: LogoutMode = LogoutMode.KEEP_LOCAL_DATA, onLoggedOut: () -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            userRepository.signOut(mode)
            googleAuthProvider.signOutGoogle(getApplication())
            withContext(Dispatchers.Main) {
                onLoggedOut()
            }
        }
    }

    fun onForcePull(onResult: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val sessionId = if (!userInfo.isAnonymous) Supabase.awaitSession() else null
            if (!userInfo.isAnonymous && !sessionId.isNullOrBlank()) {
                userRepository.setCloudSyncEnabled(true)
                triggerProfileSync(application, isFirstLoginSync = true, forceOverwriteLocal = true)
                triggerQuestSync(application, isFirstSync = true, forceOverwriteLocal = true)
                triggerStatsSync(application, isFirstSync = true, forceOverwriteLocal = true)
                onResult(true)
            } else {
                onResult(false)
            }
        }
    }

}


@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun UserInfoScreen(viewModel: UserInfoViewModel = hiltViewModel(),navController: NavController) {
    val context = LocalContext.current
    val scrollState = rememberScrollState()

    val userInfo by viewModel.userInfoState.collectAsState()
    val isCloudSyncEnabled by viewModel.isCloudSyncEnabled.collectAsState()
    val linkedGoogleEmail by viewModel.linkedGoogleEmail.collectAsState()
    val totalXpForNextLevel = xpToLevelUp(userInfo.level)
    val xpProgress = if (totalXpForNextLevel > 0) (userInfo.xp.toFloat() / totalXpForNextLevel) else 0f
    val profilePicLink = viewModel.getProfilePicLink(userInfo)

    var isConnectAccountDialogVisible by remember { mutableStateOf(false) }

    if (isConnectAccountDialogVisible) {
        ConnectAccountDialog(
            userRepository = viewModel.userRepository,
            googleAuthProvider = viewModel.googleAuthProvider,
            onDismiss = { isConnectAccountDialogVisible = false },
            onSuccess = {
                isConnectAccountDialogVisible = false
            }
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0),
    ) { innerPadding ->
        Box(Modifier
            .padding(innerPadding)

        ) {
            Box(Modifier.graphicsLayer {
                translationY = -scrollState.value * 0.5f
            }) {
                LocalCustomTheme.current.ThemeObjects(innerPadding)
            }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
                    .verticalScroll(scrollState)

                ) {
                Row(
                    modifier = Modifier.padding( WindowInsets.statusBarsIgnoringVisibility.asPaddingValues()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    // Profile Header
                    Text(
                        text = "Profile",
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.weight(1f))

                    IconButton(
                        onClick = {
                            navController.navigate(RootRoute.SettingsScreen.route)
                        }
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_settings),
                            contentDescription = "Settings & Controls"
                        )
                    }

                    Spacer(Modifier.size(4.dp))

                    IconButton(
                        onClick = {
                            if (!userInfo.isAnonymous) {
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(
                                        Intent.EXTRA_TEXT,
                                        "https://alhaq.uk/amniquest"
                                    )
                                }
                                val shareIntent =
                                    Intent.createChooser(sendIntent, "Share Profile via")
                                context.startActivity(shareIntent)
                            } else {
                                Toast.makeText(context, "Your profile is local-only", Toast.LENGTH_SHORT).show()
                            }
                        }
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.outline_share_24),
                            contentDescription = "Share Profile"
                        )
                    }
                    Menu(
                        isAnonymous = userInfo.isAnonymous,
                        navController = navController,
                        onConnectAccount = {
                            isConnectAccountDialogVisible = true
                        },
                        onLogout = { mode ->
                            viewModel.logOut(mode) {
                                Toast.makeText(
                                    context,
                                    "Signed out of Amni Account. Cloud sync is now off and local data is preserved.",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        }
                    )
                }
                Spacer(Modifier.size(32.dp))

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    val avatarCacheKey = profilePicLink?.let { link ->
                        val localMtime = ProfileAvatarManager.getLocalAvatarFile(context)?.lastModified() ?: 0L
                        "${link}_${userInfo.last_updated}_$localMtime"
                    }
                    // Avatar
                    Box(
                        modifier = Modifier
                            .size(120.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable{
                                navController.navigate(RootRoute.SetupProfile.route)
                            }
                    ) {
                        Image(
                            painter = rememberAsyncImagePainter(

                                model = ImageRequest.Builder(LocalContext.current)
                                    .data(profilePicLink)
                                    .apply {
                                        if (avatarCacheKey != null) {
                                            memoryCacheKey(avatarCacheKey)
                                            diskCacheKey(avatarCacheKey)
                                        }
                                    }
                                    .crossfade(true)
                                    .error(R.drawable.baseline_person_24)
                                    .placeholder(R.drawable.baseline_person_24)
                                    .build(),
                            ),
                            contentDescription = "Avatar",
                            Modifier.fillMaxSize(),
                            colorFilter = if (profilePicLink == null)
                                ColorFilter.tint(MaterialTheme.colorScheme.onSurface)
                            else
                                null,
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                navController.navigate(RootRoute.SetupProfile.route)
                            }
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        Text(
                            "@${userInfo.username}",
                            style = MaterialTheme.typography.bodyMedium
                        )

                        Text(
                            if (userInfo.full_name.isNotBlank()) userInfo.full_name else userInfo.username,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )

                        if (userInfo.full_name.isNotBlank() && userInfo.username.isNotBlank()) {
                            Text(
                                text = "@${userInfo.username}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(top = 4.dp)
                        ) {
                            Text(
                                text = when {
                                    userInfo.isAnonymous -> "Offline / Local Mode"
                                    !isCloudSyncEnabled -> "Amni Account (Sync Off)"
                                    userInfo.needsSync -> "Unsynced Local Changes"
                                    else -> "Cloud Synced [OK]"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (userInfo.isAnonymous || !isCloudSyncEnabled) MaterialTheme.colorScheme.secondary else if (userInfo.needsSync) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.align(Alignment.CenterVertically)
                            )

                            if (userInfo.isAnonymous) {
                                TextButton(onClick = { isConnectAccountDialogVisible = true }) {
                                    Text("Sign In", fontSize = 12.sp)
                                }
                            } else if (viewModel.isGoogleAuthSupported) {
                                if (linkedGoogleEmail.isBlank()) {
                                    TextButton(
                                        onClick = {
                                            viewModel.linkWithGoogle(context) { result ->
                                                result.onSuccess { email ->
                                                    Toast.makeText(context, "Linked with Google ($email)", Toast.LENGTH_LONG).show()
                                                }.onFailure { err ->
                                                    if (err !is GoogleSupabaseAuthHelper.CancellationError) {
                                                        Toast.makeText(context, err.message ?: "Google link failed", Toast.LENGTH_LONG).show()
                                                    }
                                                }
                                            }
                                        }
                                    ) {
                                        Text("Link Google", fontSize = 12.sp)
                                    }
                                } else {
                                    Text(
                                        text = "Google Linked",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.align(Alignment.CenterVertically)
                                    )
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(20.dp))


                    // Level Progress Bar
                    Column(
                        modifier = Modifier.width(250.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                "Level ${userInfo.level}",
                                color = MaterialTheme.colorScheme.outline,
                                fontSize = 12.sp
                            )
                            Text(
                                "XP: ${userInfo.xp} / ${totalXpForNextLevel}",
                                color = MaterialTheme.colorScheme.outline,
                                fontSize = 12.sp
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(12.dp)
                                .align(Alignment.CenterHorizontally)
                        ) {
                            LinearProgressIndicator(
                                progress = { xpProgress },
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    // Stats Box
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                color = LocalCustomTheme.current.getExtraColorScheme().toolBoxContainer,
                                shape = RoundedCornerShape(16.dp),
                            )
                            .alpha(0.7f),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            StatItem(
                                value = formatNumber(userInfo.coins),
                                label = "coins",
                                onClick = { navController.navigate(RootRoute.Store.route) }
                            )

                            StatItem(
                                value = "${formatNumber(userInfo.streak.currentStreak)}d",
                                label = "Streak",
                                onClick = { navController.navigate(RootRoute.ListAllQuest.route) }
                            )

                            StatItem(
                                value = "${formatNumber(userInfo.streak.longestStreak)}d",
                                label = "Top Streak",
                                onClick = { navController.navigate(RootRoute.ListAllQuest.route) }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(32.dp))
                }
                HeatMapChart(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                )
                Spacer(modifier = Modifier.height(32.dp))

                InventoryBox(navController)

                Spacer(modifier = Modifier.height(24.dp))

                ProfileFeedbackAndDiagnosticsCard(
                    onOpenGitHubFeedback = {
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
                    onCopyLogsForGitHub = {
                        val report = AppDiagnosticLogger.buildShareableLogReport(
                            context = context,
                            appVersion = AppBuildConfig.VERSION_NAME,
                            buildFlavor = AppBuildConfig.FLAVOR
                        )
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("AmniQuest Diagnostic Report", report))
                        Toast.makeText(
                            context,
                            "Sanitized diagnostic report copied for GitHub",
                            Toast.LENGTH_SHORT
                        ).show()
                    },
                    onShareLogs = { shareCrashLog(context) },
                    onViewLogs = { navController.navigate(RootRoute.DiagnosticLogs.route) }
                )

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun ProfileFeedbackAndDiagnosticsCard(
    onOpenGitHubFeedback: () -> Unit,
    onCopyLogsForGitHub: () -> Unit,
    onShareLogs: () -> Unit,
    onViewLogs: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Info,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Feedback & Diagnostics",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            Text(
                text = "Share bug reports or feature ideas on GitHub. Diagnostic logs stay on-device with emails and tokens redacted until you copy or share them.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedButton(
                onClick = onOpenGitHubFeedback,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Feedback & Issues on GitHub")
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onCopyLogsForGitHub,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Copy Logs")
                }
                OutlinedButton(
                    onClick = onShareLogs,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.Share,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Share Logs")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onViewLogs) {
                    Text("View Diagnostic Logs")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Menu(
    isAnonymous: Boolean,
    navController: NavController,
    onConnectAccount: () -> Unit,
    onLogout: (LogoutMode) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    var isLogoutInfoVisible by remember { mutableStateOf(false) }

    IconButton(onClick = { expanded = true }) {
        Icon(
            imageVector = Icons.Default.MoreVert,
            contentDescription = "Profile Options"
        )
    }

    DropdownMenu(
        expanded = expanded,
        onDismissRequest = { expanded = false }
    ) {
        DropdownMenuItem(
            text = { Text("Edit Profile") },
            onClick = {
                expanded = false
                navController.navigate(RootRoute.SetupProfile.route)
            }
        )

        if (isAnonymous) {
            DropdownMenuItem(
                text = { Text("Sign In with Amni Account") },
                onClick = {
                    expanded = false
                    onConnectAccount()
                }
            )
        } else {
            DropdownMenuItem(
                text = { Text("Sign Out") },
                onClick = {
                    isLogoutInfoVisible = true
                    expanded = false
                }
            )
        }

        HorizontalDivider()

        DropdownMenuItem(
            text = { Text("Open Tutorial") },
            onClick = {
                navController.navigate(RootRoute.ShowTutorials.route)
                expanded = false
            }
        )

        DropdownMenuItem(
            text = { Text("Support & Community") },
            onClick = {
                navController.navigate(RootRoute.ShowSocials.route)
                expanded = false
            }
        )
    }

    if (isLogoutInfoVisible) {
        LogoutOptionsDialog(
            onConfirm = { mode ->
                isLogoutInfoVisible = false
                onLogout(mode)
            },
            onDismiss = { isLogoutInfoVisible = false }
        )
    }
}


@Composable
private fun StatItem(
    value: String,
    label: String,
    onClick: (() -> Unit)? = null
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .then(
                if (onClick != null) {
                    Modifier.clickable { onClick() }
                } else Modifier
            )
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineLarge
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.outline,
        )
    }
}


@Composable
fun ActiveBoostsItem(
    item: InventoryItem,
    remaining: String,
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Item preview/icon
            Box(
                modifier = Modifier
                    .size(60.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(item.icon),
                    contentDescription = item.simpleName
                )
            }

            Spacer(modifier = Modifier.width(16.dp))

            // Item details
            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = item.simpleName,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        painter = painterResource(R.drawable.baseline_timer_24),
                        contentDescription = "Remaining Time",
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = remaining,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                }
            }


        }
    }
}


fun shareCrashLog(context: Context) {
    val logFile = AppDiagnosticLogger.getLogFile(context)
    if (!logFile.exists() || logFile.length() == 0L) {
        Toast.makeText(context, "No warnings, errors, or crashes recorded", Toast.LENGTH_SHORT).show()
        return
    }

    val uri = FileProvider.getUriForFile(context, "${context.packageName}.provider", logFile)
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(
            Intent.EXTRA_SUBJECT,
            "AmniQuest Diagnostic Logs (${AppBuildConfig.VERSION_NAME}-${AppBuildConfig.FLAVOR})"
        )
        putExtra(
            Intent.EXTRA_TEXT,
            "AmniQuest ${AppBuildConfig.VERSION_NAME} (${AppBuildConfig.FLAVOR}) sanitized diagnostic logs attached."
        )
        putExtra(Intent.EXTRA_STREAM, uri)
        clipData = android.content.ClipData.newRawUri("AmniQuest Diagnostic Logs", uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }

    val chooser = Intent.createChooser(intent, "Share Diagnostic Logs").apply {
        if (context !is Activity) {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(chooser)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GeminiKeyDialog(
    currentKey: String,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var keyState by remember { mutableStateOf(currentKey) }

    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Gemini API Key") },
        text = {
            Column {
                Text(
                    "Enter your Google Gemini API Key for private offline AI validations. This key will be stored securely on your device.",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(bottom = 16.dp)
                )
                androidx.compose.material3.OutlinedTextField(
                    value = keyState,
                    onValueChange = { keyState = it },
                    label = { Text("API Key") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(keyState.trim())
                onDismiss()
            }) {
                Text("Save")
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
fun BackupPasswordDialog(
    title: String,
    confirmLabel: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var password by remember { mutableStateOf("") }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                Text(
                    "Optional: Enter a password to encrypt/decrypt this backup. Leave blank to process as unencrypted.",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(bottom = 16.dp)
                )
                androidx.compose.material3.OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Password (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onConfirm(password)
                onDismiss()
            }) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ValidationEngineDialog(
    currentEngine: String,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedEngine by remember { mutableStateOf(if (currentEngine == "gemini_api") "gemini_api" else "local") }
    val options = listOf(
        "local" to "Local On-Device AI (Default)",
        "gemini_api" to "Private Gemini API Key"
    )

    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("AI Validation Engine") },
        text = {
            Column(Modifier.selectableGroup()) {
                options.forEach { (value, label) ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .selectable(
                                selected = (value == selectedEngine),
                                onClick = { selectedEngine = value },
                                role = Role.RadioButton
                            )
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = (value == selectedEngine),
                            onClick = null
                        )
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.padding(start = 16.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(selectedEngine)
                onDismiss()
            }) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

