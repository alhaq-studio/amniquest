package com.alhaq.amniquest.app.screens.account

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.navigation.NavController
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import coil.compose.rememberAsyncImagePainter
import coil.request.ImageRequest
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonPrimitive
import com.alhaq.amniquest.R
import com.alhaq.amniquest.auth.UsernameValidator
import com.alhaq.amniquest.backed.repositories.ProfileAvatarManager
import com.alhaq.amniquest.backed.repositories.UserRepository
import com.alhaq.amniquest.backed.triggerProfileSync
import com.alhaq.amniquest.core.Supabase
import com.alhaq.amniquest.core.core.utils.AppDiagnosticLogger
import com.alhaq.amniquest.data.UserInfo
import java.io.File
import java.util.Base64
import javax.inject.Inject

sealed class UsernameAvailability {
    data object Idle : UsernameAvailability()
    data object Checking : UsernameAvailability()
    data object Available : UsernameAvailability()
    data object Taken : UsernameAvailability()
    data class Invalid(val reason: String) : UsernameAvailability()
}

@HiltViewModel
class SetupProfileViewModel @Inject constructor(
    @ApplicationContext private val appContext: Context,
    val userRepository: UserRepository
) : ViewModel() {
    private val _name = MutableStateFlow("")
    val name: StateFlow<String> = _name.asStateFlow()

    private val _username = MutableStateFlow("")
    val username: StateFlow<String> = _username.asStateFlow()

    private val _isLoading = MutableStateFlow(true)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _isProfileSetupDone = MutableStateFlow(false)
    val isProfileSetupDone: StateFlow<Boolean> = _isProfileSetupDone.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _profileUri = MutableStateFlow<Uri?>(null)
    val profileUri: StateFlow<Uri?> = _profileUri.asStateFlow()

    private val _localAvatarFile = MutableStateFlow<File?>(null)
    val localAvatarFile: StateFlow<File?> = _localAvatarFile.asStateFlow()

    private val _avatarVersion = MutableStateFlow(0L)
    val avatarVersion: StateFlow<Long> = _avatarVersion.asStateFlow()

    private val _profileUrl = MutableStateFlow<String?>(null)
    val profileUrl: StateFlow<String?> = _profileUrl.asStateFlow()

    private val _usernameAvailability = MutableStateFlow<UsernameAvailability>(UsernameAvailability.Idle)
    val usernameAvailability: StateFlow<UsernameAvailability> = _usernameAvailability.asStateFlow()

    private var availabilityJob: Job? = null
    private var initialLoadedUsername: String = ""

    suspend fun initializeProfile() {
        viewModelScope.launch {
            // Load local profile and avatar immediately first
            val localFile = ProfileAvatarManager.getLocalAvatarFile(appContext)
            _localAvatarFile.value = localFile
            _avatarVersion.value = localFile?.lastModified() ?: 0L
            _name.value = userRepository.userInfo.full_name
            _username.value = userRepository.userInfo.username
            initialLoadedUsername = UsernameValidator.normalize(userRepository.userInfo.username)
            _usernameAvailability.value = UsernameAvailability.Idle

            if (userRepository.userInfo.isAnonymous || !userRepository.isCloudSyncEnabled()) {
                _isLoading.value = false
                return@launch
            }

            try {
                Supabase.awaitSession()
                val userId = Supabase.supabase.auth.currentUserOrNull()?.id
                if (userId.isNullOrBlank()) {
                    _isLoading.value = false
                    return@launch
                }

                val profile = Supabase.supabase.from("profiles")
                    .select {
                        filter {
                            eq("id", userId)
                        }
                    }
                    .decodeSingleOrNull<UserInfo>()

                if (profile != null) {
                    if (!userRepository.userInfo.needsSync) {
                        userRepository.setUserInfoFromRemote(
                            profile.copy(id = userId, isAnonymous = false, needsSync = false)
                        )
                        _name.value = userRepository.userInfo.full_name
                        _username.value = userRepository.userInfo.username
                        initialLoadedUsername = UsernameValidator.normalize(userRepository.userInfo.username)
                    }
                    if (profile.has_profile && _localAvatarFile.value == null) {
                        val downloaded = withContext(Dispatchers.IO) {
                            ProfileAvatarManager.downloadRemoteAvatar(appContext, userId)
                        }
                        if (downloaded) {
                            val updatedLocal = ProfileAvatarManager.getLocalAvatarFile(appContext)
                            _localAvatarFile.value = updatedLocal
                            _avatarVersion.value = updatedLocal?.lastModified() ?: System.currentTimeMillis()
                        } else {
                            _profileUrl.value = ProfileAvatarManager.getRemotePublicUrl(userId)
                        }
                    }
                } else {
                    val initialProfile = userRepository.userInfo.copy(
                        id = userId,
                        username = userRepository.userInfo.username.ifBlank {
                            squashUserIdToUsername(userId).lowercase()
                        },
                        isAnonymous = false,
                        needsSync = false
                    )
                    Supabase.supabase.postgrest["profiles"].upsert(initialProfile)
                    userRepository.setUserInfoFromRemote(initialProfile)
                    _name.value = userRepository.userInfo.full_name
                    _username.value = userRepository.userInfo.username
                    initialLoadedUsername = UsernameValidator.normalize(userRepository.userInfo.username)
                }
            } catch (e: Exception) {
                AppDiagnosticLogger.logWarning(
                    "SetupProfile",
                    "Could not refresh remote profile; using local profile: ${ProfileAvatarManager.sanitizeProfileError(e)}",
                    e,
                    appContext
                )
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun updateName(name: String) {
        _name.value = name
        _errorMessage.value = null
        _statusMessage.value = null
    }

    fun updateUsername(username: String) {
        val filtered = username.filter { ch -> ch.isLetterOrDigit() || ch == '_' }.take(24).lowercase()
        _username.value = filtered
        _errorMessage.value = null
        _statusMessage.value = null

        availabilityJob?.cancel()
        val validationError = UsernameValidator.validate(filtered)
        if (validationError != null) {
            _usernameAvailability.value = UsernameAvailability.Invalid(validationError)
            return
        }
        if (userRepository.userInfo.isAnonymous || filtered == initialLoadedUsername) {
            _usernameAvailability.value = UsernameAvailability.Idle
            return
        }

        _usernameAvailability.value = UsernameAvailability.Checking
        availabilityJob = viewModelScope.launch {
            delay(400)
            val taken = isUsernameTaken(filtered)
            if (_username.value == filtered) {
                _usernameAvailability.value = if (taken) UsernameAvailability.Taken else UsernameAvailability.Available
            }
        }
    }

    fun updateProfileImage(uri: Uri?) {
        _profileUri.value = uri
        _errorMessage.value = null
        _statusMessage.value = null
    }

    fun updateProfile(context: Context) {
        val trimmedName = _name.value.trim()
        val normalizedUsername = UsernameValidator.normalize(_username.value)
        if (trimmedName.isBlank() || normalizedUsername.isBlank()) {
            _errorMessage.value = "Please fill in all fields."
            return
        }
        if (trimmedName.length > 60) {
            _errorMessage.value = "Full name must be 60 characters or fewer."
            return
        }
        val validationError = UsernameValidator.validate(normalizedUsername)
        if (validationError != null) {
            _errorMessage.value = validationError
            return
        }

        _isLoading.value = true
        _errorMessage.value = null
        _statusMessage.value = null

        viewModelScope.launch {
            val pickedUri = _profileUri.value
            if (pickedUri != null) {
                val saveResult = withContext(Dispatchers.IO) {
                    ProfileAvatarManager.saveAvatarFromUri(context, pickedUri)
                }
                if (saveResult.isFailure) {
                    _errorMessage.value = ProfileAvatarManager.sanitizeProfileError(saveResult.exceptionOrNull())
                    _isLoading.value = false
                    return@launch
                }
                val savedFile = saveResult.getOrNull()
                _localAvatarFile.value = savedFile
                _avatarVersion.value = savedFile?.lastModified() ?: System.currentTimeMillis()
                _profileUri.value = null
            }

            // 1. Always save locally first so profile edits and avatar are never lost
            val hasProfile = _localAvatarFile.value != null || _profileUrl.value != null || userRepository.userInfo.has_profile
            userRepository.saveLocalProfile(
                fullName = trimmedName,
                username = normalizedUsername,
                hasProfile = hasProfile,
                avatarChanged = pickedUri != null
            )

            if (userRepository.userInfo.isAnonymous || !userRepository.isCloudSyncEnabled()) {
                initialLoadedUsername = normalizedUsername
                _usernameAvailability.value = UsernameAvailability.Idle
                _statusMessage.value = "Profile saved on this device."
                _isLoading.value = false
                _isProfileSetupDone.value = true
                return@launch
            }

            // 2. Sync to Supabase when signed in and cloud sync is enabled
            try {
                val userId = Supabase.awaitSession()
                if (userId.isNullOrBlank()) {
                    triggerProfileSync(context)
                    initialLoadedUsername = normalizedUsername
                    _statusMessage.value = "Profile saved locally. Cloud sync will run when online."
                    _isLoading.value = false
                    _isProfileSetupDone.value = true
                    return@launch
                }

                if (normalizedUsername != initialLoadedUsername || initialLoadedUsername.isBlank()) {
                    val claimResult = claimUsernameRpc(normalizedUsername)
                    if (!claimResult.first) {
                        val reason = claimResult.second.orEmpty()
                        val isUniquenessConflict = reason.contains("taken", ignoreCase = true) ||
                            reason.contains("23505") ||
                            reason.contains("already", ignoreCase = true)
                        if (isUniquenessConflict) {
                            if (initialLoadedUsername.isNotBlank()) {
                                userRepository.saveLocalProfile(
                                    fullName = trimmedName,
                                    username = initialLoadedUsername,
                                    hasProfile = hasProfile,
                                    avatarChanged = false
                                )
                            }
                            _errorMessage.value = "This username is already taken."
                            _usernameAvailability.value = UsernameAvailability.Taken
                            _isLoading.value = false
                            return@launch
                        }
                        throw IllegalStateException(reason.ifBlank { "Could not verify username with server" })
                    }
                }

                if (userRepository.isAvatarPendingSync()) {
                    val uploadResult = withContext(Dispatchers.IO) {
                        ProfileAvatarManager.uploadLocalAvatar(context, userId)
                    }
                    if (uploadResult.isFailure) {
                        val err = uploadResult.exceptionOrNull()
                        AppDiagnosticLogger.logError("SetupProfile", "Avatar upload failed; queued for background sync", err, context)
                        triggerProfileSync(context)
                        initialLoadedUsername = normalizedUsername
                        _statusMessage.value = "Saved locally. ${ProfileAvatarManager.sanitizeProfileError(err)}"
                        _isLoading.value = false
                        _isProfileSetupDone.value = true
                        return@launch
                    }
                    userRepository.setAvatarPendingSync(false)
                    _profileUrl.value = uploadResult.getOrNull()
                }

                val updatedProfile = userRepository.userInfo.copy(
                    id = userId,
                    username = normalizedUsername,
                    full_name = trimmedName,
                    has_profile = hasProfile,
                    isAnonymous = false,
                    needsSync = false,
                    last_updated = System.currentTimeMillis()
                )

                Log.d("SetupProfile", "Syncing profile for $userId")
                Supabase.supabase.postgrest["profiles"].upsert(updatedProfile)
                userRepository.setUserInfoFromRemote(updatedProfile)
                initialLoadedUsername = normalizedUsername
                _usernameAvailability.value = UsernameAvailability.Idle
                _statusMessage.value = "Profile saved and synced."
                _isLoading.value = false
                _isProfileSetupDone.value = true
            } catch (e: Exception) {
                AppDiagnosticLogger.logError("SetupProfile", "Profile sync failed; kept local save", e, context)
                triggerProfileSync(context)
                initialLoadedUsername = normalizedUsername
                _statusMessage.value = "Saved locally. ${ProfileAvatarManager.sanitizeProfileError(e)}"
                _isLoading.value = false
                _isProfileSetupDone.value = true
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SetupProfileScreen(
    navController: NavController? = null,
    isNextEnabledSetupProfile: MutableState<Boolean> = mutableStateOf(false),
    viewModel: SetupProfileViewModel = hiltViewModel()
) {
    val name by viewModel.name.collectAsState()
    val username by viewModel.username.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val isProfileSetupDone by viewModel.isProfileSetupDone.collectAsState()
    val errorMessage by viewModel.errorMessage.collectAsState()
    val statusMessage by viewModel.statusMessage.collectAsState()
    val profileUri by viewModel.profileUri.collectAsState()
    val localAvatarFile by viewModel.localAvatarFile.collectAsState()
    val avatarVersion by viewModel.avatarVersion.collectAsState()
    val profileUrl by viewModel.profileUrl.collectAsState()
    val usernameAvailability by viewModel.usernameAvailability.collectAsState()

    val focusManager = LocalFocusManager.current
    val scrollState = rememberScrollState()
    val context = LocalContext.current

    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        viewModel.updateProfileImage(uri)
    }

    LaunchedEffect(isNextEnabledSetupProfile.value) {
        if (isNextEnabledSetupProfile.value == false) {
            viewModel.initializeProfile()
            isNextEnabledSetupProfile.value = true
        }
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Profile") },
                navigationIcon = {
                    if (navController != null) {
                        IconButton(onClick = { navController.navigateUp() }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back"
                            )
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(24.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                val avatarData: Any = profileUri ?: localAvatarFile ?: profileUrl ?: R.drawable.baseline_person_24
                val hasCustomAvatar = profileUri != null || localAvatarFile != null || profileUrl != null
                Image(
                    painter = rememberAsyncImagePainter(
                        model = ImageRequest.Builder(LocalContext.current)
                            .data(avatarData)
                            .apply {
                                if (hasCustomAvatar) {
                                    val cacheKey = "${avatarData}_$avatarVersion"
                                    memoryCacheKey(cacheKey)
                                    diskCacheKey(cacheKey)
                                }
                            }
                            .crossfade(true)
                            .error(R.drawable.baseline_person_24)
                            .placeholder(R.drawable.baseline_person_24)
                            .build(),
                    ),
                    contentDescription = "Avatar",
                    modifier = Modifier
                        .size(96.dp)
                        .clip(CircleShape)
                        .clickable {
                            launcher.launch("image/*")
                        },
                    colorFilter = if (!hasCustomAvatar)
                        ColorFilter.tint(MaterialTheme.colorScheme.onSurface)
                    else
                        null,
                    contentScale = ContentScale.Crop,
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "Tap to change photo (max 512x512, 512 KB)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(20.dp))

                OutlinedTextField(
                    value = name,
                    onValueChange = viewModel::updateName,
                    label = { Text("Full Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Text,
                        imeAction = ImeAction.Next
                    ),
                    keyboardActions = KeyboardActions(
                        onNext = { focusManager.moveFocus(FocusDirection.Down) }
                    )
                )

                Spacer(modifier = Modifier.height(16.dp))

                OutlinedTextField(
                    value = username,
                    onValueChange = viewModel::updateUsername,
                    label = { Text("Username") },
                    prefix = { Text("@") },
                    singleLine = true,
                    isError = usernameAvailability is UsernameAvailability.Taken || usernameAvailability is UsernameAvailability.Invalid,
                    supportingText = {
                        when (val status = usernameAvailability) {
                            UsernameAvailability.Idle -> Text("3-24 characters (letters, numbers, underscores)")
                            UsernameAvailability.Checking -> Text("Checking availability...")
                            UsernameAvailability.Available -> Text("Username is available", color = MaterialTheme.colorScheme.primary)
                            UsernameAvailability.Taken -> Text("Username is already taken", color = MaterialTheme.colorScheme.error)
                            is UsernameAvailability.Invalid -> Text(status.reason, color = MaterialTheme.colorScheme.error)
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Text,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = { focusManager.clearFocus() }
                    )
                )

                Spacer(modifier = Modifier.height(24.dp))

                if (!isProfileSetupDone) {
                    Button(
                        onClick = { viewModel.updateProfile(context) },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !isLoading
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(24.dp),
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        } else {
                            Text("Update Profile")
                        }
                    }
                } else {
                    Text(statusMessage ?: "Profile saved!")
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(
                        onClick = { navController?.navigateUp() },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Done")
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                AnimatedVisibility(visible = errorMessage != null) {
                    errorMessage?.let {
                        Text(
                            text = it,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(bottom = 16.dp)
                        )
                    }
                }
            }
        }
    }
}

// Utility functions
private suspend fun isUsernameTaken(username: String): Boolean {
    return try {
        val isAvailable = Supabase.supabase.postgrest
            .rpc(
                function = "is_username_available",
                parameters = buildJsonObject { put("candidate", username) }
            )
            .decodeAs<Boolean>()
        !isAvailable
    } catch (e: Exception) {
        Log.e("SetupProfile", "Error checking username availability: ${e.message}", e)
        true
    }
}

private suspend fun claimUsernameRpc(username: String): Pair<Boolean, String?> {
    return try {
        val result = Supabase.supabase.postgrest
            .rpc(
                function = "claim_username",
                parameters = buildJsonObject { put("new_username", username) }
            )
            .decodeAs<JsonObject>()
        val ok = result["ok"]?.jsonPrimitive?.booleanOrNull == true
        val error = result["error"]?.jsonPrimitive?.content
        ok to error
    } catch (e: Exception) {
        Log.e("SetupProfile", "Error claiming username: ${e.message}", e)
        false to (e.message ?: "Failed to claim username")
    }
}

private fun squashUserIdToUsername(userId: String): String {
    val bytes = userId.toByteArray(Charsets.UTF_8)
    val base64 = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
        .filter { it.isLetterOrDigit() }
    val prefix = base64.take(6).ifBlank { "user" }
    val suffix = System.currentTimeMillis().toString().takeLast(4)
    return "${prefix}_$suffix"
}