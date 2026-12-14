package com.alhaq.amniquest.app.screens.account

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.alhaq.amniquest.R
import com.alhaq.amniquest.auth.AppAccountTaggingHelper
import com.alhaq.amniquest.auth.GoogleAuthProvider
import com.alhaq.amniquest.auth.GoogleSupabaseAuthHelper
import com.alhaq.amniquest.backed.repositories.UserRepository
import com.alhaq.amniquest.core.Supabase
import com.alhaq.amniquest.core.core.utils.AppDiagnosticLogger
import io.github.jan.supabase.auth.OtpType
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.exception.AuthRestException
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.auth.providers.builtin.OTP
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ConnectAccountDialog(
    userRepository: UserRepository,
    googleAuthProvider: GoogleAuthProvider? = null,
    onDismiss: () -> Unit,
    onSuccess: () -> Unit
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()

    var selectedTabIndex by remember { mutableIntStateOf(0) } // 0: Sign In, 1: Sign Up
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var isPasswordVisible by remember { mutableStateOf(false) }
    var isConfirmPasswordVisible by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var verificationSent by remember { mutableStateOf(false) }
    var otpCode by remember { mutableStateOf("") }
    var isResetPasswordMode by remember { mutableStateOf(false) }
    var recoveryCodeSent by remember { mutableStateOf(false) }
    var recoveryOtp by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var confirmNewPassword by remember { mutableStateOf("") }
    var isEmailOtpMode by remember { mutableStateOf(false) }
    var emailOtpSent by remember { mutableStateOf(false) }
    var emailLoginOtp by remember { mutableStateOf("") }

    val trimmedEmail = email.trim()
    val isEmailValid = trimmedEmail.contains("@") && trimmedEmail.contains(".")
    val isPasswordValid = password.length >= 8

    AlertDialog(
        onDismissRequest = {
            if (!isLoading) onDismiss()
        },
        title = {
            Text(
                text = "Amni Account",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(scrollState),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Sign in or create an Amni Account to enable optional cloud sync across your devices. Your local quests, stats, and reflections will be preserved.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(16.dp))

                if (!isResetPasswordMode && !isEmailOtpMode) {
                    TabRow(
                        selectedTabIndex = selectedTabIndex,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Tab(
                            selected = selectedTabIndex == 0,
                            onClick = {
                                selectedTabIndex = 0
                                errorMessage = null
                                verificationSent = false
                                isResetPasswordMode = false
                                recoveryCodeSent = false
                            },
                            text = { Text("Sign In") }
                        )
                        Tab(
                            selected = selectedTabIndex == 1,
                            onClick = {
                                selectedTabIndex = 1
                                errorMessage = null
                                verificationSent = false
                                isResetPasswordMode = false
                                recoveryCodeSent = false
                            },
                            text = { Text("Sign Up") }
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                }

                AnimatedVisibility(visible = errorMessage != null) {
                    errorMessage?.let {
                        Text(
                            text = it,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(bottom = 12.dp)
                        )
                    }
                }

                if (googleAuthProvider?.isSupported == true && !verificationSent && !isResetPasswordMode && !isEmailOtpMode) {
                    OutlinedButton(
                        onClick = {
                            isLoading = true
                            errorMessage = null
                            scope.launch {
                                val result = GoogleSupabaseAuthHelper.signInWithGoogle(
                                    activityContext = context,
                                    provider = googleAuthProvider,
                                    userRepository = userRepository
                                )
                                withContext(Dispatchers.Main) {
                                    isLoading = false
                                    result.onSuccess { emailConnected ->
                                        Toast.makeText(
                                            context,
                                            "Signed in with Google ($emailConnected)",
                                            Toast.LENGTH_LONG
                                        ).show()
                                        onSuccess()
                                        onDismiss()
                                    }.onFailure { err ->
                                        if (err !is GoogleSupabaseAuthHelper.CancellationError) {
                                            errorMessage = err.message ?: "Google Sign-In failed"
                                        }
                                    }
                                }
                            }
                        },
                        enabled = !isLoading,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AccountCircle,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Continue with Google")
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        HorizontalDivider(modifier = Modifier.weight(1f))
                        Text(
                            text = "or continue with email",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )
                        HorizontalDivider(modifier = Modifier.weight(1f))
                    }
                }

                if (isResetPasswordMode) {
                    if (!recoveryCodeSent) {
                        Text(
                            text = "Enter your Amni Account email to receive a 6-digit password recovery code.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 12.dp)
                        )
                        OutlinedTextField(
                            value = email,
                            onValueChange = {
                                email = it
                                errorMessage = null
                            },
                            label = { Text("Email") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            leadingIcon = {
                                Icon(Icons.Outlined.Email, contentDescription = null)
                            },
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Email,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = { focusManager.clearFocus() }
                            )
                        )
                    } else {
                        Text(
                            text = "Enter the 6-digit recovery code sent to $trimmedEmail and choose a new password.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(bottom = 12.dp)
                        )
                        OutlinedTextField(
                            value = recoveryOtp,
                            onValueChange = { input ->
                                recoveryOtp = input.filter { it.isDigit() }.take(6)
                                errorMessage = null
                            },
                            label = { Text("6-Digit Recovery Code") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Number,
                                imeAction = ImeAction.Next
                            )
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = newPassword,
                            onValueChange = {
                                newPassword = it
                                errorMessage = null
                            },
                            label = { Text("New Password") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            visualTransformation = PasswordVisualTransformation(),
                            leadingIcon = {
                                Icon(Icons.Outlined.Lock, contentDescription = null)
                            },
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Password,
                                imeAction = ImeAction.Next
                            )
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = confirmNewPassword,
                            onValueChange = {
                                confirmNewPassword = it
                                errorMessage = null
                            },
                            label = { Text("Confirm New Password") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            visualTransformation = PasswordVisualTransformation(),
                            leadingIcon = {
                                Icon(Icons.Outlined.Lock, contentDescription = null)
                            },
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Password,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = { focusManager.clearFocus() }
                            )
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        TextButton(
                            onClick = {
                                isResetPasswordMode = false
                                recoveryCodeSent = false
                                recoveryOtp = ""
                                newPassword = ""
                                confirmNewPassword = ""
                                errorMessage = null
                            },
                            enabled = !isLoading
                        ) {
                            Text("Back to Sign In")
                        }
                        if (recoveryCodeSent) {
                            TextButton(
                                onClick = {
                                    isLoading = true
                                    errorMessage = null
                                    scope.launch(Dispatchers.IO) {
                                        try {
                                            Supabase.supabase.auth.resetPasswordForEmail(trimmedEmail)
                                            withContext(Dispatchers.Main) {
                                                Toast.makeText(context, "Recovery code resent to $trimmedEmail", Toast.LENGTH_SHORT).show()
                                            }
                                        } catch (e: Exception) {
                                            AppDiagnosticLogger.logError("ConnectAccountDialog", "Resend recovery code failed", e)
                                            withContext(Dispatchers.Main) {
                                                errorMessage = formatAuthErrorMessage(e)
                                            }
                                        } finally {
                                            withContext(Dispatchers.Main) {
                                                isLoading = false
                                            }
                                        }
                                    }
                                },
                                enabled = !isLoading
                            ) {
                                Text("Resend Code")
                            }
                        }
                    }
                } else if (isEmailOtpMode) {
                    if (!emailOtpSent) {
                        Text(
                            text = "Enter your Amni Account email to receive a 6-digit one-time sign-in code (works even if you signed up with Google).",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 12.dp)
                        )
                        OutlinedTextField(
                            value = email,
                            onValueChange = {
                                email = it
                                errorMessage = null
                            },
                            label = { Text("Email") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            leadingIcon = {
                                Icon(Icons.Outlined.Email, contentDescription = null)
                            },
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Email,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = { focusManager.clearFocus() }
                            )
                        )
                    } else {
                        Text(
                            text = "Enter the 6-digit sign-in code sent to $trimmedEmail (check spam if not in inbox).",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(bottom = 12.dp)
                        )
                        OutlinedTextField(
                            value = emailLoginOtp,
                            onValueChange = { input ->
                                emailLoginOtp = input.filter { it.isDigit() }.take(6)
                                errorMessage = null
                            },
                            label = { Text("6-Digit Code") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Number,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = { focusManager.clearFocus() }
                            )
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        TextButton(
                            onClick = {
                                if (emailOtpSent) {
                                    emailOtpSent = false
                                    emailLoginOtp = ""
                                } else {
                                    isEmailOtpMode = false
                                }
                                errorMessage = null
                            },
                            enabled = !isLoading
                        ) {
                            Text(if (emailOtpSent) "Back" else "Back to Password Sign In")
                        }
                        if (emailOtpSent) {
                            TextButton(
                                onClick = {
                                    isLoading = true
                                    errorMessage = null
                                    scope.launch(Dispatchers.IO) {
                                        try {
                                            Supabase.supabase.auth.signInWith(OTP) {
                                                this.email = trimmedEmail
                                            }
                                            withContext(Dispatchers.Main) {
                                                Toast.makeText(context, "Sign-in code resent to $trimmedEmail", Toast.LENGTH_SHORT).show()
                                            }
                                        } catch (e: Exception) {
                                            AppDiagnosticLogger.logError("ConnectAccountDialog", "Resend login OTP failed", e)
                                            withContext(Dispatchers.Main) {
                                                errorMessage = formatAuthErrorMessage(e)
                                            }
                                        } finally {
                                            withContext(Dispatchers.Main) {
                                                isLoading = false
                                            }
                                        }
                                    }
                                },
                                enabled = !isLoading
                            ) {
                                Text("Resend Code")
                            }
                        }
                    }
                } else if (verificationSent) {
                    Text(
                        text = "Enter the 6-digit verification code sent to $trimmedEmail (check spam if not in inbox).",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = otpCode,
                        onValueChange = { input ->
                            val digits = input.filter { it.isDigit() }.take(6)
                            otpCode = digits
                            errorMessage = null
                        },
                        label = { Text("6-Digit Code") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = { focusManager.clearFocus() }
                        )
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        TextButton(
                            onClick = {
                                verificationSent = false
                                otpCode = ""
                                errorMessage = null
                            },
                            enabled = !isLoading
                        ) {
                            Text("Back")
                        }
                        TextButton(
                            onClick = {
                                isLoading = true
                                errorMessage = null
                                scope.launch(Dispatchers.IO) {
                                    try {
                                        Supabase.supabase.auth.resendEmail(
                                            type = OtpType.Email.SIGNUP,
                                            email = trimmedEmail
                                        )
                                        withContext(Dispatchers.Main) {
                                            Toast.makeText(context, "Verification code resent to $trimmedEmail", Toast.LENGTH_SHORT).show()
                                        }
                                    } catch (e: Exception) {
                                        AppDiagnosticLogger.logError("ConnectAccountDialog", "Resend OTP failed", e)
                                        withContext(Dispatchers.Main) {
                                            errorMessage = formatAuthErrorMessage(e)
                                        }
                                    } finally {
                                        withContext(Dispatchers.Main) {
                                            isLoading = false
                                        }
                                    }
                                }
                            },
                            enabled = !isLoading
                        ) {
                            Text("Resend Code")
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = email,
                        onValueChange = {
                            email = it
                            errorMessage = null
                        },
                        label = { Text("Email") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        leadingIcon = {
                            Icon(Icons.Outlined.Email, contentDescription = null)
                        },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Email,
                            imeAction = ImeAction.Next
                        )
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = password,
                        onValueChange = {
                            password = it
                            errorMessage = null
                        },
                        label = { Text("Password") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        visualTransformation = if (isPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        leadingIcon = {
                            Icon(Icons.Outlined.Lock, contentDescription = null)
                        },
                        trailingIcon = {
                            IconButton(onClick = { isPasswordVisible = !isPasswordVisible }) {
                                Icon(
                                    painter = painterResource(
                                        if (isPasswordVisible) R.drawable.baseline_visibility_off_24
                                        else R.drawable.baseline_visibility_24
                                    ),
                                    contentDescription = if (isPasswordVisible) "Hide password" else "Show password"
                                )
                            }
                        },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = if (selectedTabIndex == 1) ImeAction.Next else ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = { focusManager.clearFocus() }
                        )
                    )

                    if (selectedTabIndex == 0) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(
                                onClick = {
                                    isResetPasswordMode = true
                                    recoveryCodeSent = false
                                    errorMessage = null
                                },
                                enabled = !isLoading
                            ) {
                                Text("Forgot password?")
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                isEmailOtpMode = true
                                emailOtpSent = false
                                emailLoginOtp = ""
                                errorMessage = null
                            },
                            enabled = !isLoading,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Email,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Sign in with Email Code (OTP)")
                        }
                    }

                    if (selectedTabIndex == 1) {
                        Spacer(modifier = Modifier.height(12.dp))

                        OutlinedTextField(
                            value = confirmPassword,
                            onValueChange = {
                                confirmPassword = it
                                errorMessage = null
                            },
                            label = { Text("Confirm Password") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            visualTransformation = if (isConfirmPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                            leadingIcon = {
                                Icon(Icons.Outlined.Lock, contentDescription = null)
                            },
                            trailingIcon = {
                                IconButton(onClick = { isConfirmPasswordVisible = !isConfirmPasswordVisible }) {
                                Icon(
                                    painter = painterResource(
                                        if (isConfirmPasswordVisible) R.drawable.baseline_visibility_off_24
                                        else R.drawable.baseline_visibility_24
                                    ),
                                    contentDescription = if (isConfirmPasswordVisible) "Hide password" else "Show password"
                                )
                            }
                            },
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Password,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = { focusManager.clearFocus() }
                            )
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (isResetPasswordMode) {
                        if (!recoveryCodeSent) {
                            if (trimmedEmail.isBlank() || !isEmailValid) {
                                errorMessage = "Please enter a valid email address"
                                return@Button
                            }
                            isLoading = true
                            errorMessage = null
                            scope.launch(Dispatchers.IO) {
                                try {
                                    Supabase.supabase.auth.resetPasswordForEmail(trimmedEmail)
                                    withContext(Dispatchers.Main) {
                                        recoveryCodeSent = true
                                    }
                                } catch (e: Exception) {
                                    AppDiagnosticLogger.logError("ConnectAccountDialog", "Send recovery code failed", e)
                                    withContext(Dispatchers.Main) {
                                        errorMessage = formatAuthErrorMessage(e)
                                    }
                                } finally {
                                    withContext(Dispatchers.Main) {
                                        isLoading = false
                                    }
                                }
                            }
                        } else {
                            val code = recoveryOtp.trim()
                            when {
                                code.length != 6 -> {
                                    errorMessage = "Please enter the 6-digit recovery code"
                                    return@Button
                                }
                                newPassword.length < 8 -> {
                                    errorMessage = "New password must be at least 8 characters"
                                    return@Button
                                }
                                newPassword != confirmNewPassword -> {
                                    errorMessage = "Passwords do not match"
                                    return@Button
                                }
                            }
                            isLoading = true
                            errorMessage = null
                            scope.launch(Dispatchers.IO) {
                                try {
                                    Supabase.supabase.auth.verifyEmailOtp(
                                        type = OtpType.Email.RECOVERY,
                                        email = trimmedEmail,
                                        token = code
                                    )
                                    Supabase.supabase.auth.updateUser {
                                        this.password = newPassword
                                    }
                                    val userId = Supabase.supabase.auth.currentUserOrNull()?.id.orEmpty()
                                    if (userId.isNotBlank()) {
                                        userRepository.onAuthenticationSuccess(userId, trimmedEmail)
                                        withContext(Dispatchers.Main) {
                                            Toast.makeText(context, "Password updated and Amni Account connected!", Toast.LENGTH_LONG).show()
                                            onSuccess()
                                            onDismiss()
                                        }
                                    } else {
                                        withContext(Dispatchers.Main) {
                                            Toast.makeText(context, "Password updated! You can now sign in.", Toast.LENGTH_LONG).show()
                                            isResetPasswordMode = false
                                            recoveryCodeSent = false
                                            recoveryOtp = ""
                                            newPassword = ""
                                            confirmNewPassword = ""
                                            selectedTabIndex = 0
                                        }
                                    }
                                } catch (e: Exception) {
                                    AppDiagnosticLogger.logError("ConnectAccountDialog", "Recovery OTP reset failed", e)
                                    withContext(Dispatchers.Main) {
                                        errorMessage = formatAuthErrorMessage(e)
                                    }
                                } finally {
                                    withContext(Dispatchers.Main) {
                                        isLoading = false
                                    }
                                }
                            }
                        }
                        return@Button
                    }
                    if (isEmailOtpMode) {
                        if (!emailOtpSent) {
                            if (trimmedEmail.isBlank() || !isEmailValid) {
                                errorMessage = "Please enter a valid email address"
                                return@Button
                            }
                            isLoading = true
                            errorMessage = null
                            scope.launch(Dispatchers.IO) {
                                try {
                                    Supabase.supabase.auth.signInWith(OTP) {
                                        this.email = trimmedEmail
                                    }
                                    withContext(Dispatchers.Main) {
                                        emailOtpSent = true
                                    }
                                } catch (e: Exception) {
                                    AppDiagnosticLogger.logError("ConnectAccountDialog", "Send login OTP failed", e)
                                    withContext(Dispatchers.Main) {
                                        errorMessage = formatAuthErrorMessage(e)
                                    }
                                } finally {
                                    withContext(Dispatchers.Main) {
                                        isLoading = false
                                    }
                                }
                            }
                        } else {
                            val code = emailLoginOtp.trim()
                            if (code.length != 6) {
                                errorMessage = "Please enter the 6-digit code"
                                return@Button
                            }
                            isLoading = true
                            errorMessage = null
                            scope.launch(Dispatchers.IO) {
                                try {
                                    Supabase.supabase.auth.verifyEmailOtp(
                                        type = OtpType.Email.EMAIL,
                                        email = trimmedEmail,
                                        token = code
                                    )
                                    val userId = Supabase.supabase.auth.currentUserOrNull()?.id ?: ""
                                    if (userId.isNotBlank()) {
                                        userRepository.onAuthenticationSuccess(userId, trimmedEmail)
                                        withContext(Dispatchers.Main) {
                                            Toast.makeText(context, "Amni Account connected! Cloud sync enabled.", Toast.LENGTH_LONG).show()
                                            onSuccess()
                                            onDismiss()
                                        }
                                    } else {
                                        withContext(Dispatchers.Main) {
                                            errorMessage = "Failed to retrieve user identifier"
                                        }
                                    }
                                } catch (e: Exception) {
                                    AppDiagnosticLogger.logError("ConnectAccountDialog", "Email OTP verification failed", e)
                                    withContext(Dispatchers.Main) {
                                        errorMessage = formatAuthErrorMessage(e)
                                    }
                                } finally {
                                    withContext(Dispatchers.Main) {
                                        isLoading = false
                                    }
                                }
                            }
                        }
                        return@Button
                    }
                    if (verificationSent) {
                        val code = otpCode.trim()
                        if (code.length != 6) {
                            errorMessage = "Please enter the 6-digit verification code"
                            return@Button
                        }
                        isLoading = true
                        errorMessage = null
                        scope.launch(Dispatchers.IO) {
                            try {
                                Supabase.supabase.auth.verifyEmailOtp(
                                    type = OtpType.Email.SIGNUP,
                                    email = trimmedEmail,
                                    token = code
                                )
                                val userId = Supabase.supabase.auth.currentUserOrNull()?.id ?: ""
                                if (userId.isNotBlank()) {
                                    userRepository.onAuthenticationSuccess(userId, trimmedEmail)
                                    withContext(Dispatchers.Main) {
                                        Toast.makeText(context, "Amni Account verified and connected!", Toast.LENGTH_LONG).show()
                                        onSuccess()
                                        onDismiss()
                                    }
                                } else {
                                    withContext(Dispatchers.Main) {
                                        errorMessage = "Verification succeeded, please tap Sign In to continue."
                                        verificationSent = false
                                        selectedTabIndex = 0
                                    }
                                }
                            } catch (e: Exception) {
                                AppDiagnosticLogger.logError("ConnectAccountDialog", "OTP verification failed", e)
                                withContext(Dispatchers.Main) {
                                    errorMessage = formatAuthErrorMessage(e)
                                }
                            } finally {
                                withContext(Dispatchers.Main) {
                                    isLoading = false
                                }
                            }
                        }
                        return@Button
                    }
                    if (trimmedEmail.isBlank() || password.isBlank()) {
                        errorMessage = "Please fill in all fields"
                        return@Button
                    }
                    if (!isEmailValid) {
                        errorMessage = "Please enter a valid email address"
                        return@Button
                    }
                    if (selectedTabIndex == 1 && !isPasswordValid) {
                        errorMessage = "Password must be at least 8 characters"
                        return@Button
                    }
                    if (selectedTabIndex == 1 && password != confirmPassword) {
                        errorMessage = "Passwords do not match"
                        return@Button
                    }

                    isLoading = true
                    errorMessage = null

                    scope.launch(Dispatchers.IO) {
                        try {
                            if (selectedTabIndex == 0) {
                                Supabase.supabase.auth.signInWith(Email) {
                                    this.email = trimmedEmail
                                    this.password = password
                                }
                                val userId = Supabase.supabase.auth.currentUserOrNull()?.id ?: ""
                                if (userId.isNotBlank()) {
                                    userRepository.onAuthenticationSuccess(userId, trimmedEmail)
                                    withContext(Dispatchers.Main) {
                                        Toast.makeText(context, "Amni Account connected! Cloud sync enabled.", Toast.LENGTH_LONG).show()
                                        onSuccess()
                                        onDismiss()
                                    }
                                } else {
                                    withContext(Dispatchers.Main) {
                                        errorMessage = "Failed to retrieve user identifier"
                                    }
                                }
                            } else {
                                Supabase.supabase.auth.signUpWith(Email) {
                                    this.email = trimmedEmail
                                    this.password = password
                                    this.data = AppAccountTaggingHelper.buildSignUpMetadata()
                                }
                                val user = Supabase.supabase.auth.currentUserOrNull()
                                if (user != null) {
                                    userRepository.onAuthenticationSuccess(user.id, trimmedEmail)
                                    withContext(Dispatchers.Main) {
                                        Toast.makeText(context, "Amni Account created and connected! Progress synced.", Toast.LENGTH_LONG).show()
                                        onSuccess()
                                        onDismiss()
                                    }
                                } else {
                                    withContext(Dispatchers.Main) {
                                        verificationSent = true
                                    }
                                }
                            }
                        } catch (e: AuthRestException) {
                            AppDiagnosticLogger.logError("ConnectAccountDialog", "AuthRestException: ${e.error}", e)
                            withContext(Dispatchers.Main) {
                                val msg = formatAuthErrorMessage(e)
                                errorMessage = msg
                                if (isEmailNotConfirmedError(e)) {
                                    verificationSent = true
                                }
                            }
                        } catch (e: Exception) {
                            AppDiagnosticLogger.logError("ConnectAccountDialog", "Auth exception", e)
                            withContext(Dispatchers.Main) {
                                errorMessage = formatAuthErrorMessage(e)
                            }
                        } finally {
                            withContext(Dispatchers.Main) {
                                isLoading = false
                            }
                        }
                    }
                },
                enabled = !isLoading
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(
                    text = when {
                        isResetPasswordMode && !recoveryCodeSent -> "Send Recovery Code"
                        isResetPasswordMode -> "Reset Password"
                        isEmailOtpMode && !emailOtpSent -> "Send 6-Digit Code"
                        isEmailOtpMode -> "Verify & Sign In"
                        verificationSent -> "Verify & Connect"
                        selectedTabIndex == 0 -> "Sign In & Sync"
                        else -> "Sign Up & Sync"
                    }
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isLoading
            ) {
                Text("Cancel")
            }
        }
    )
}

internal fun isEmailNotConfirmedError(error: Throwable): Boolean {
    val rest = error as? AuthRestException ?: return false
    val code = rest.error.lowercase()
    val desc = rest.errorDescription.lowercase()
    return code.contains("email_not_confirmed") || desc.contains("email not confirmed")
}

internal fun formatAuthRestError(code: String, description: String, fallbackMessage: String?): String {
    val c = code.lowercase()
    val d = description.lowercase()
    return when {
        c.contains("invalid_credentials") || d.contains("invalid login credentials") ->
            "Incorrect email or password. If you signed up with Google, use Continue with Google, Email Code (OTP), or Forgot password to set a password."
        c.contains("email_not_confirmed") || d.contains("email not confirmed") ->
            "Email not verified yet. Enter the 6-digit code sent to your email or tap Resend."
        c.contains("user_already_exists") || d.contains("already registered") ->
            "An Amni Account with this email already exists. Switch to Sign In."
        c.contains("otp_expired") || d.contains("token has expired") || d.contains("invalid otp") ->
            "Verification code expired or invalid. Tap Resend to get a new 6-digit code."
        c.contains("over_email_send_rate_limit") || d.contains("rate limit") ->
            "Too many emails sent. Please wait a minute and try again."
        else -> description.ifBlank { fallbackMessage ?: "Authentication error" }
    }
}

internal fun formatAuthErrorMessage(error: Throwable): String {
    if (error is AuthRestException) {
        return formatAuthRestError(error.error, error.errorDescription, error.message)
    }
    val raw = error.message.orEmpty()
    if (raw.contains("Unable to resolve host", ignoreCase = true) ||
        raw.contains("Failed to connect", ignoreCase = true)
    ) {
        return "Network unavailable. Please check your internet connection."
    }
    return raw.ifBlank { "Authentication failed" }
}
