package com.alhaq.amniquest.app.screens.account.login

import android.content.Context
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.alhaq.amniquest.auth.AppAccountTaggingHelper
import com.alhaq.amniquest.auth.GoogleAuthProvider
import com.alhaq.amniquest.auth.GoogleSupabaseAuthHelper
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.jan.supabase.auth.OtpType
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.exception.AuthRestException
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.auth.providers.builtin.OTP
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.alhaq.amniquest.app.screens.account.ForgotPasswordStep
import com.alhaq.amniquest.app.screens.account.formatAuthErrorMessage
import com.alhaq.amniquest.app.screens.account.isEmailNotConfirmedError
import com.alhaq.amniquest.core.Supabase
import com.alhaq.amniquest.core.core.utils.AppDiagnosticLogger
import com.alhaq.amniquest.backed.repositories.UserRepository
import javax.inject.Inject

@HiltViewModel
class LoginViewModel @Inject constructor(
    private val userRepository: UserRepository,
    private val googleAuthProvider: GoogleAuthProvider
) : ViewModel() {

    val isGoogleAuthSupported: Boolean get() = googleAuthProvider.isSupported

    val email = MutableStateFlow("")
    val password = MutableStateFlow("")
    val confirmPassword = MutableStateFlow("")

    val isPasswordVisible = MutableStateFlow(false)
    val isConfirmPasswordVisible = MutableStateFlow(false)

    val isLoading = MutableStateFlow(false)
    val errorMessage = MutableStateFlow<String?>(null)

    val signUpStep = MutableStateFlow(SignUpStep.FORM)
    val forgetPasswordStep = MutableStateFlow(ForgotPasswordStep.FORM)
    val authStep =  mutableStateOf(AuthStep.SIGNUP)
    val otpCode = MutableStateFlow("")
    val isEmailOtpMode = MutableStateFlow(false)
    val emailOtpSent = MutableStateFlow(false)
    val newPassword = MutableStateFlow("")
    val confirmNewPassword = MutableStateFlow("")

    fun onEmailChanged(value: String) {
        email.value = value
        errorMessage.value = null
    }

    fun onPasswordChanged(value: String) {
        password.value = value
        errorMessage.value = null
    }

    fun onConfirmPasswordChanged(value: String) {
        confirmPassword.value = value
        errorMessage.value = null
    }

    fun onOtpCodeChanged(value: String) {
        otpCode.value = value.filter { it.isDigit() }.take(6)
        errorMessage.value = null
    }

    fun onNewPasswordChanged(value: String) {
        newPassword.value = value
        errorMessage.value = null
    }

    fun onConfirmNewPasswordChanged(value: String) {
        confirmNewPassword.value = value
        errorMessage.value = null
    }

    fun togglePasswordVisibility() {
        isPasswordVisible.value = !isPasswordVisible.value
    }

    fun toggleConfirmPasswordVisibility() {
        isConfirmPasswordVisible.value = !isConfirmPasswordVisible.value
    }

    fun signIn(onSuccess: () -> Unit) {
        val e = email.value.trim()
        val p = password.value

        if (e.isBlank() || p.isBlank()) {
            errorMessage.value = "Please fill in all fields"
            return
        }

        if (!e.contains("@") || !e.contains(".")) {
            errorMessage.value = "Please enter a valid email"
            return
        }

        isLoading.value = true
        errorMessage.value = null

        viewModelScope.launch(Dispatchers.IO) {
            try {
                Supabase.supabase.auth.signInWith(Email) {
                    this.email = e
                    this.password = p
                }
                val userId = Supabase.supabase.auth.currentUserOrNull()?.id ?: ""
                if (userId.isNotBlank()) {
                    userRepository.onAuthenticationSuccess(userId, e)
                }
                withContext(Dispatchers.Main) {
                    authStep.value = AuthStep.COMPLETE
                    onSuccess()
                }
            } catch (ex: AuthRestException) {
                AppDiagnosticLogger.logError("LoginViewModel", "Sign-in failed: ${ex.error}", ex)
                withContext(Dispatchers.Main) {
                    errorMessage.value = formatAuthErrorMessage(ex)
                    if (isEmailNotConfirmedError(ex)) {
                        signUpStep.value = SignUpStep.VERIFICATION
                        authStep.value = AuthStep.SIGNUP
                    }
                }
            } catch (ex: Exception) {
                AppDiagnosticLogger.logError("LoginViewModel", "Sign-in exception", ex)
                withContext(Dispatchers.Main) {
                    errorMessage.value = formatAuthErrorMessage(ex)
                }
            } finally {
                isLoading.value = false
            }
        }
    }

    fun signUp(onVerificationSent: () -> Unit = {}) {
        val e = email.value.trim()
        val p = password.value
        val c = confirmPassword.value

        when {
            e.isBlank() || p.isBlank() || c.isBlank() -> {
                errorMessage.value = "Please fill in all fields"
            }
            !e.contains("@") || !e.contains(".") -> {
                errorMessage.value = "Please enter a valid email"
            }
            p.length < 8 -> {
                errorMessage.value = "Password must be at least 8 characters"
            }
            p != c -> {
                errorMessage.value = "Passwords don't match"
            }
            else -> {
                isLoading.value = true
                errorMessage.value = null

                viewModelScope.launch(Dispatchers.IO) {
                    try {
                        Supabase.supabase.auth.signUpWith(Email) {
                            this.email = e
                            this.password = p
                            this.data = AppAccountTaggingHelper.buildSignUpMetadata()
                        }
                        val user = Supabase.supabase.auth.currentUserOrNull()
                        if (user != null) {
                            userRepository.onAuthenticationSuccess(user.id, e)
                            withContext(Dispatchers.Main) {
                                authStep.value = AuthStep.COMPLETE
                            }
                        } else {
                            signUpStep.value = SignUpStep.VERIFICATION
                        }
                        withContext(Dispatchers.Main) {
                            onVerificationSent()
                        }
                    } catch (ex: AuthRestException) {
                        AppDiagnosticLogger.logError("LoginViewModel", "Sign-up failed: ${ex.error}", ex)
                        withContext(Dispatchers.Main) {
                            errorMessage.value = formatAuthErrorMessage(ex)
                        }
                    } catch (ex: Exception) {
                        AppDiagnosticLogger.logError("LoginViewModel", "Sign-up exception", ex)
                        withContext(Dispatchers.Main) {
                            errorMessage.value = formatAuthErrorMessage(ex)
                        }
                    } finally {
                        isLoading.value = false
                    }
                }
            }
        }
    }

    fun verifySignUpOtp(onSuccess: () -> Unit = {}) {
        val e = email.value.trim()
        val code = otpCode.value.trim()
        if (code.length != 6) {
            errorMessage.value = "Please enter the 6-digit verification code"
            return
        }
        isLoading.value = true
        errorMessage.value = null
        viewModelScope.launch(Dispatchers.IO) {
            try {
                Supabase.supabase.auth.verifyEmailOtp(
                    type = OtpType.Email.SIGNUP,
                    email = e,
                    token = code
                )
                val userId = Supabase.supabase.auth.currentUserOrNull()?.id ?: ""
                if (userId.isNotBlank()) {
                    userRepository.onAuthenticationSuccess(userId, e)
                }
                withContext(Dispatchers.Main) {
                    authStep.value = AuthStep.COMPLETE
                    onSuccess()
                }
            } catch (ex: Exception) {
                AppDiagnosticLogger.logError("LoginViewModel", "OTP verification failed", ex)
                withContext(Dispatchers.Main) {
                    errorMessage.value = formatAuthErrorMessage(ex)
                }
            } finally {
                isLoading.value = false
            }
        }
    }

    fun resendVerificationEmail() {
        val e = email.value.trim()
        viewModelScope.launch(Dispatchers.IO) {
            try {
                isLoading.value = true
                Supabase.supabase.auth.resendEmail(
                    email = e,
                    type = OtpType.Email.SIGNUP
                )
            } catch (ex: Exception) {
                AppDiagnosticLogger.logError("LoginViewModel", "Resend verification failed", ex)
                withContext(Dispatchers.Main) {
                    errorMessage.value = "Failed to resend email: ${formatAuthErrorMessage(ex)}"
                }
            } finally {
                isLoading.value = false
            }
        }
    }

    fun forgetPassword(){
        val e = email.value.trim()
        if (e.isBlank()) {
            errorMessage.value = "Please enter your email"
        } else if (!isEmailValid()) {
            errorMessage.value = "Please enter a valid email"
        } else {
            errorMessage.value = null
            isLoading.value = true

            viewModelScope.launch(Dispatchers.IO) {
                try {
                    Supabase.supabase.auth.resetPasswordForEmail(e)
                    otpCode.value = ""
                    forgetPasswordStep.value = ForgotPasswordStep.VERIFICATION
                } catch (ex: Exception) {
                    AppDiagnosticLogger.logError("LoginViewModel", "Password reset failed", ex)
                    withContext(Dispatchers.Main) {
                        errorMessage.value = formatAuthErrorMessage(ex)
                    }
                } finally {
                    isLoading.value = false
                }
            }
        }
    }

    fun verifyRecoveryOtpAndResetPassword(onSuccess: () -> Unit = {}) {
        val e = email.value.trim()
        val code = otpCode.value.trim()
        val np = newPassword.value
        val cp = confirmNewPassword.value

        when {
            code.length != 6 -> {
                errorMessage.value = "Please enter the 6-digit recovery code"
                return
            }
            np.length < 8 -> {
                errorMessage.value = "New password must be at least 8 characters"
                return
            }
            np != cp -> {
                errorMessage.value = "Passwords don't match"
                return
            }
        }

        isLoading.value = true
        errorMessage.value = null

        viewModelScope.launch(Dispatchers.IO) {
            try {
                Supabase.supabase.auth.verifyEmailOtp(
                    type = OtpType.Email.RECOVERY,
                    email = e,
                    token = code
                )
                Supabase.supabase.auth.updateUser {
                    this.password = np
                }
                val userId = Supabase.supabase.auth.currentUserOrNull()?.id.orEmpty()
                if (userId.isNotBlank()) {
                    userRepository.onAuthenticationSuccess(userId, e)
                }
                withContext(Dispatchers.Main) {
                    otpCode.value = ""
                    newPassword.value = ""
                    confirmNewPassword.value = ""
                    forgetPasswordStep.value = ForgotPasswordStep.FORM
                    authStep.value = if (userId.isNotBlank()) AuthStep.COMPLETE else AuthStep.LOGIN
                    onSuccess()
                }
            } catch (ex: Exception) {
                AppDiagnosticLogger.logError("LoginViewModel", "Recovery OTP reset failed", ex)
                withContext(Dispatchers.Main) {
                    errorMessage.value = formatAuthErrorMessage(ex)
                }
            } finally {
                isLoading.value = false
            }
        }
    }

    fun setEmailOtpMode(enabled: Boolean) {
        isEmailOtpMode.value = enabled
        emailOtpSent.value = false
        otpCode.value = ""
        errorMessage.value = null
    }

    fun sendEmailLoginOtp() {
        val e = email.value.trim()
        if (e.isBlank() || !isEmailValid()) {
            errorMessage.value = "Please enter a valid email"
            return
        }
        isLoading.value = true
        errorMessage.value = null
        viewModelScope.launch(Dispatchers.IO) {
            try {
                Supabase.supabase.auth.signInWith(OTP) {
                    this.email = e
                }
                withContext(Dispatchers.Main) {
                    otpCode.value = ""
                    emailOtpSent.value = true
                }
            } catch (ex: Exception) {
                AppDiagnosticLogger.logError("LoginViewModel", "Send login OTP failed", ex)
                withContext(Dispatchers.Main) {
                    errorMessage.value = formatAuthErrorMessage(ex)
                }
            } finally {
                isLoading.value = false
            }
        }
    }

    fun verifyEmailLoginOtp(onSuccess: () -> Unit = {}) {
        val e = email.value.trim()
        val code = otpCode.value.trim()
        if (code.length != 6) {
            errorMessage.value = "Please enter the 6-digit verification code"
            return
        }
        isLoading.value = true
        errorMessage.value = null
        viewModelScope.launch(Dispatchers.IO) {
            try {
                Supabase.supabase.auth.verifyEmailOtp(
                    type = OtpType.Email.EMAIL,
                    email = e,
                    token = code
                )
                val userId = Supabase.supabase.auth.currentUserOrNull()?.id ?: ""
                if (userId.isNotBlank()) {
                    userRepository.onAuthenticationSuccess(userId, e)
                    withContext(Dispatchers.Main) {
                        otpCode.value = ""
                        isEmailOtpMode.value = false
                        emailOtpSent.value = false
                        authStep.value = AuthStep.COMPLETE
                        onSuccess()
                    }
                } else {
                    withContext(Dispatchers.Main) {
                        errorMessage.value = "Failed to retrieve user identifier"
                    }
                }
            } catch (ex: Exception) {
                AppDiagnosticLogger.logError("LoginViewModel", "Email OTP verification failed", ex)
                withContext(Dispatchers.Main) {
                    errorMessage.value = formatAuthErrorMessage(ex)
                }
            } finally {
                isLoading.value = false
            }
        }
    }

    fun resetSignUpForm() {
        signUpStep.value = SignUpStep.FORM
    }

    fun isEmailValid(): Boolean {
        val trimmed = email.value.trim()
        return trimmed.contains("@") && trimmed.contains(".")
    }

    fun signInAnonymously() {
        authStep.value = AuthStep.COMPLETE
        userRepository.signInAnonymously()
    }

    fun onAuthSessionEstablished(userId: String, email: String) {
        viewModelScope.launch(Dispatchers.IO) {
            userRepository.onAuthenticationSuccess(userId, email)
        }
    }

    fun signInWithGoogle(activityContext: Context, onSuccess: () -> Unit = {}) {
        isLoading.value = true
        errorMessage.value = null
        viewModelScope.launch {
            val result = GoogleSupabaseAuthHelper.signInWithGoogle(
                activityContext = activityContext,
                provider = googleAuthProvider,
                userRepository = userRepository
            )
            withContext(Dispatchers.Main) {
                isLoading.value = false
                result.onSuccess {
                    authStep.value = AuthStep.COMPLETE
                    onSuccess()
                }.onFailure { err ->
                    if (err !is GoogleSupabaseAuthHelper.CancellationError) {
                        errorMessage.value = err.message ?: "Google Sign-In failed"
                    }
                }
            }
        }
    }

}

