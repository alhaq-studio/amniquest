package com.alhaq.amniquest.app.screens.account

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavController
import com.alhaq.amniquest.backed.repositories.ProfileAvatarManager
import com.alhaq.amniquest.backed.repositories.UserRepository
import com.alhaq.amniquest.core.Supabase
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.jan.supabase.auth.OtpType
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.auth.providers.builtin.OTP
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonPrimitive
import javax.inject.Inject

data class LoginDetailsUiState(
    val isLoading: Boolean = true,
    val isSubmitting: Boolean = false,
    val email: String = "",
    val hasPassword: Boolean = false,
    val otpSentForSetPassword: Boolean = false,
    val feedbackMessage: String? = null,
    val errorMessage: String? = null
)

@HiltViewModel
class LoginDetailsViewModel @Inject constructor(
    private val userRepository: UserRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(LoginDetailsUiState())
    val uiState: StateFlow<LoginDetailsUiState> = _uiState.asStateFlow()

    init {
        loadStatus()
    }

    fun loadStatus() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)
            if (userRepository.userInfo.isAnonymous) {
                _uiState.value = LoginDetailsUiState(
                    isLoading = false,
                    errorMessage = "Please sign in with your Amni Account first."
                )
                return@launch
            }

            try {
                Supabase.awaitSession()
                val sessionEmail = Supabase.supabase.auth.currentUserOrNull()?.email.orEmpty()
                val res = Supabase.supabase.postgrest
                    .rpc("get_account_security_status")
                    .decodeAs<JsonObject>()
                val ok = res["ok"]?.jsonPrimitive?.booleanOrNull == true
                if (!ok) {
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        email = sessionEmail,
                        errorMessage = res["error"]?.jsonPrimitive?.content ?: "Unable to verify account status."
                    )
                    return@launch
                }
                val rpcEmail = res["email"]?.jsonPrimitive?.content.orEmpty().ifBlank { sessionEmail }
                val hasPassword = res["has_password"]?.jsonPrimitive?.booleanOrNull == true
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    email = rpcEmail,
                    hasPassword = hasPassword
                )
            } catch (e: Exception) {
                val fallbackEmail = Supabase.supabase.auth.currentUserOrNull()?.email.orEmpty()
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    email = fallbackEmail,
                    errorMessage = sanitizeAuthError(e, "Unable to load account security details.")
                )
            }
        }
    }

    fun sendOtpForPasswordSetup() {
        val currentEmail = _uiState.value.email.trim()
        if (currentEmail.isBlank()) {
            _uiState.value = _uiState.value.copy(errorMessage = "No email address found for your account.")
            return
        }
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSubmitting = true, errorMessage = null, feedbackMessage = null)
            try {
                Supabase.supabase.auth.signInWith(OTP) {
                    this.email = currentEmail
                }
                _uiState.value = _uiState.value.copy(
                    isSubmitting = false,
                    otpSentForSetPassword = true,
                    feedbackMessage = "6-digit verification code sent to $currentEmail."
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isSubmitting = false,
                    errorMessage = sanitizeAuthError(e, "Failed to send verification code.")
                )
            }
        }
    }

    fun verifyOtpAndSetPassword(otp: String, newPassword: String, confirmPassword: String) {
        val currentEmail = _uiState.value.email.trim()
        val cleanOtp = otp.trim()
        when {
            currentEmail.isBlank() -> {
                _uiState.value = _uiState.value.copy(errorMessage = "No account email found.")
                return
            }
            cleanOtp.length < 6 -> {
                _uiState.value = _uiState.value.copy(errorMessage = "Enter the 6-digit verification code from your email.")
                return
            }
            newPassword.length < 8 -> {
                _uiState.value = _uiState.value.copy(errorMessage = "Password must be at least 8 characters.")
                return
            }
            newPassword != confirmPassword -> {
                _uiState.value = _uiState.value.copy(errorMessage = "Password confirmation does not match.")
                return
            }
        }

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSubmitting = true, errorMessage = null, feedbackMessage = null)
            try {
                Supabase.supabase.auth.verifyEmailOtp(
                    type = OtpType.Email.EMAIL,
                    email = currentEmail,
                    token = cleanOtp
                )
                Supabase.supabase.auth.updateUser {
                    this.password = newPassword
                }
                _uiState.value = _uiState.value.copy(
                    isSubmitting = false,
                    hasPassword = true,
                    otpSentForSetPassword = false,
                    feedbackMessage = "Password set successfully. You can now change your email address if needed."
                )
                loadStatus()
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isSubmitting = false,
                    errorMessage = sanitizeAuthError(e, "Failed to set password.")
                )
            }
        }
    }

    fun changePassword(currentPassword: String, newPassword: String, confirmPassword: String) {
        val currentEmail = _uiState.value.email.trim()
        when {
            currentEmail.isBlank() -> {
                _uiState.value = _uiState.value.copy(errorMessage = "No account email found.")
                return
            }
            currentPassword.isEmpty() -> {
                _uiState.value = _uiState.value.copy(errorMessage = "Enter your current password.")
                return
            }
            newPassword.length < 8 -> {
                _uiState.value = _uiState.value.copy(errorMessage = "New password must be at least 8 characters.")
                return
            }
            newPassword != confirmPassword -> {
                _uiState.value = _uiState.value.copy(errorMessage = "New password confirmation does not match.")
                return
            }
        }

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSubmitting = true, errorMessage = null, feedbackMessage = null)
            try {
                Supabase.supabase.auth.signInWith(Email) {
                    this.email = currentEmail
                    this.password = currentPassword
                }
                Supabase.supabase.auth.updateUser {
                    this.password = newPassword
                }
                _uiState.value = _uiState.value.copy(
                    isSubmitting = false,
                    feedbackMessage = "Password updated for your shared Al-Haq Studio account."
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isSubmitting = false,
                    errorMessage = sanitizeAuthError(e, "Failed to update password. Check your current password.")
                )
            }
        }
    }

    fun changeEmail(currentPassword: String, newEmail: String) {
        val state = _uiState.value
        val currentEmail = state.email.trim()
        val trimmedNewEmail = newEmail.trim()
        when {
            !state.hasPassword -> {
                _uiState.value = state.copy(errorMessage = "Set an account password first before changing your email.")
                return
            }
            currentPassword.isEmpty() -> {
                _uiState.value = state.copy(errorMessage = "Enter your current password to authorize an email change.")
                return
            }
            !trimmedNewEmail.contains("@") || !trimmedNewEmail.contains(".") -> {
                _uiState.value = state.copy(errorMessage = "Enter a valid new email address.")
                return
            }
            trimmedNewEmail.equals(currentEmail, ignoreCase = true) -> {
                _uiState.value = state.copy(errorMessage = "New email must be different from your current email.")
                return
            }
        }

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSubmitting = true, errorMessage = null, feedbackMessage = null)
            try {
                Supabase.supabase.auth.signInWith(Email) {
                    this.email = currentEmail
                    this.password = currentPassword
                }
                Supabase.supabase.auth.updateUser {
                    this.email = trimmedNewEmail
                }
                _uiState.value = _uiState.value.copy(
                    isSubmitting = false,
                    feedbackMessage = "Confirmation emails sent. Confirm both your current and new email addresses to finish updating your shared Al-Haq Studio account email."
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isSubmitting = false,
                    errorMessage = sanitizeAuthError(e, "Failed to request email change.")
                )
            }
        }
    }

    fun clearMessages() {
        _uiState.value = _uiState.value.copy(feedbackMessage = null, errorMessage = null)
    }

    private fun sanitizeAuthError(error: Exception, fallback: String): String {
        val raw = error.message.orEmpty()
        return when {
            raw.contains("Invalid login credentials", ignoreCase = true) -> "Current password is incorrect."
            raw.contains("Token has expired", ignoreCase = true) || raw.contains("otp_expired", ignoreCase = true) ->
                "Verification code expired or invalid. Request a new code and try again."
            raw.contains("email_exists", ignoreCase = true) || raw.contains("already registered", ignoreCase = true) ->
                "That email address is already linked to another account."
            raw.contains("rate", ignoreCase = true) || raw.contains("429") ->
                "Too many attempts. Please wait a moment and try again."
            else -> ProfileAvatarManager.sanitizeProfileError(error).ifBlank { fallback }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoginDetailsScreen(
    navController: NavController,
    viewModel: LoginDetailsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()

    var otpInput by remember { mutableStateOf("") }
    var currentPasswordForPwd by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }

    var currentPasswordForEmail by remember { mutableStateOf("") }
    var newEmailInput by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        viewModel.loadStatus()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Account & Login Details") },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                uiState.feedbackMessage?.let { msg ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = viewModel::clearMessages) { Text("Dismiss") }
                        }
                    }
                }

                uiState.errorMessage?.let { err ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f)
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = err,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = viewModel::clearMessages) { Text("Dismiss") }
                        }
                    }
                }

                if (uiState.isLoading) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                    return@Column
                }

                // Account summary card
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Shared Al-Haq Studio / Amni Account",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = uiState.email.ifBlank { "No email found" },
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = "Changes to your email or password apply across AmniQuest and AmniShield.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Password section (Set via Email OTP if none set yet, otherwise Change with current password)
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Lock, contentDescription = null)
                            Text(
                                text = if (uiState.hasPassword) "Change Password" else "Set Account Password",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        if (!uiState.hasPassword) {
                            Text(
                                text = "Your account currently signs in via Google or Email OTP. Send a 6-digit code to ${uiState.email} to set a password first.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedButton(
                                enabled = !uiState.isSubmitting && uiState.email.isNotBlank(),
                                onClick = viewModel::sendOtpForPasswordSetup,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(if (uiState.otpSentForSetPassword) "Resend 6-Digit Code" else "Send Verification Code")
                            }
                            if (uiState.otpSentForSetPassword) {
                                OutlinedTextField(
                                    value = otpInput,
                                    onValueChange = { otpInput = it.filter { c -> c.isDigit() }.take(8) },
                                    label = { Text("6-Digit Verification Code") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = newPassword,
                                    onValueChange = { newPassword = it },
                                    label = { Text("New Password (min 8 chars)") },
                                    singleLine = true,
                                    visualTransformation = PasswordVisualTransformation(),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = confirmPassword,
                                    onValueChange = { confirmPassword = it },
                                    label = { Text("Confirm New Password") },
                                    singleLine = true,
                                    visualTransformation = PasswordVisualTransformation(),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Button(
                                    enabled = !uiState.isSubmitting,
                                    onClick = {
                                        viewModel.verifyOtpAndSetPassword(otpInput, newPassword, confirmPassword)
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Default.Check, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text(if (uiState.isSubmitting) "Saving..." else "Set Password")
                                }
                            }
                        } else {
                            OutlinedTextField(
                                value = currentPasswordForPwd,
                                onValueChange = { currentPasswordForPwd = it },
                                label = { Text("Current Password") },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = newPassword,
                                onValueChange = { newPassword = it },
                                label = { Text("New Password (min 8 chars)") },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = confirmPassword,
                                onValueChange = { confirmPassword = it },
                                label = { Text("Confirm New Password") },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                enabled = !uiState.isSubmitting,
                                onClick = {
                                    viewModel.changePassword(currentPasswordForPwd, newPassword, confirmPassword)
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(if (uiState.isSubmitting) "Updating..." else "Update Password")
                            }
                        }
                    }
                }

                // Email change section (Password-First rule)
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Email, contentDescription = null)
                            Text(
                                text = "Change Email Address",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        if (!uiState.hasPassword) {
                            Text(
                                text = "Set an account password above first before changing your email address.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            Text(
                                text = "Requires verifying your current password and confirming the change from both your current and new email addresses.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedTextField(
                                value = currentPasswordForEmail,
                                onValueChange = { currentPasswordForEmail = it },
                                label = { Text("Current Password") },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = newEmailInput,
                                onValueChange = { newEmailInput = it },
                                label = { Text("New Email Address") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                enabled = !uiState.isSubmitting,
                                onClick = { viewModel.changeEmail(currentPasswordForEmail, newEmailInput) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(if (uiState.isSubmitting) "Sending Confirmation..." else "Request Email Change")
                            }
                        }
                    }
                }
            }
        }
    }
}
