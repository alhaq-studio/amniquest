package com.alhaq.amniquest.app.screens.settings

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.alhaq.amniquest.BuildConfig
import com.alhaq.amniquest.core.core.utils.AppDiagnosticLogger
import com.alhaq.amniquest.core.core.utils.DiagnosticLogLevel
import com.alhaq.amniquest.feedback.FeedbackCategory
import com.alhaq.amniquest.feedback.FeedbackRepository
import com.alhaq.amniquest.feedback.FeedbackSubmitResult
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class FeedbackHubUiState(
    val category: FeedbackCategory = FeedbackCategory.FEEDBACK,
    val title: String = "",
    val description: String = "",
    val contactEmail: String = "",
    val includeLogs: Boolean = false,
    val logEntryCount: Int = 0,
    val crashCount: Int = 0,
    val errorCount: Int = 0,
    val logPreviewText: String = "",
    val deviceSummary: String = "",
    val isSubmitting: Boolean = false,
    val submittedResult: FeedbackSubmitResult? = null,
    val errorMessage: String? = null
)

@HiltViewModel
class FeedbackHubViewModel @Inject constructor(
    application: Application,
    private val feedbackRepository: FeedbackRepository
) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(
        FeedbackHubUiState(deviceSummary = AppDiagnosticLogger.formatOsInfo())
    )
    val uiState: StateFlow<FeedbackHubUiState> = _uiState.asStateFlow()

    private var initializedCategory: Boolean = false

    fun initialize(initialCategoryWireValue: String?) {
        if (!initializedCategory) {
            initializedCategory = true
            val initialCat = FeedbackCategory.fromWireValue(initialCategoryWireValue)
            _uiState.value = _uiState.value.copy(category = initialCat)
        }
        refreshLocalLogs(autoSelectForCrash = !initialCategoryWireValue.isNullOrBlank())
    }

    fun refreshLocalLogs(autoSelectForCrash: Boolean = false) {
        val ctx = getApplication<Application>()
        val entries = AppDiagnosticLogger.readEntries(ctx)
        val preview = AppDiagnosticLogger.buildSubmittableDiagnosticLogs(
            context = ctx,
            appVersion = BuildConfig.VERSION_NAME,
            buildFlavor = BuildConfig.FLAVOR
        )
        val current = _uiState.value
        val crashCount = entries.count { it.level == DiagnosticLogLevel.CRASH }
        val errorCount = entries.count { it.level == DiagnosticLogLevel.ERROR }
        val defaultAttach = if (autoSelectForCrash && current.category == FeedbackCategory.BUG_CRASH) {
            entries.isNotEmpty()
        } else {
            current.includeLogs && entries.isNotEmpty()
        }
        _uiState.value = current.copy(
            logEntryCount = entries.size,
            crashCount = crashCount,
            errorCount = errorCount,
            logPreviewText = preview,
            includeLogs = defaultAttach,
            deviceSummary = AppDiagnosticLogger.formatOsInfo()
        )
    }

    fun selectCategory(category: FeedbackCategory) {
        val current = _uiState.value
        val shouldAttach = category == FeedbackCategory.BUG_CRASH && current.logEntryCount > 0
        _uiState.value = current.copy(
            category = category,
            includeLogs = shouldAttach,
            errorMessage = null
        )
    }

    fun setTitle(value: String) {
        _uiState.value = _uiState.value.copy(title = value, errorMessage = null)
    }

    fun setDescription(value: String) {
        _uiState.value = _uiState.value.copy(description = value, errorMessage = null)
    }

    fun setContactEmail(value: String) {
        _uiState.value = _uiState.value.copy(contactEmail = value, errorMessage = null)
    }

    fun setIncludeLogs(include: Boolean) {
        val hasLogs = _uiState.value.logEntryCount > 0
        _uiState.value = _uiState.value.copy(includeLogs = include && hasLogs)
    }

    fun clearSubmittedState() {
        _uiState.value = _uiState.value.copy(
            submittedResult = null,
            errorMessage = null
        )
    }

    fun submit() {
        val current = _uiState.value
        if (current.isSubmitting) return

        _uiState.value = current.copy(isSubmitting = true, errorMessage = null)
        viewModelScope.launch {
            val result = feedbackRepository.submitFeedback(
                category = current.category,
                title = current.title,
                description = current.description,
                includeLogs = current.includeLogs,
                contactEmail = current.contactEmail
            )
            result.onSuccess { submitted ->
                AppDiagnosticLogger.clearUnreviewedCrash(getApplication())
                _uiState.value = _uiState.value.copy(
                    isSubmitting = false,
                    submittedResult = submitted,
                    title = "",
                    description = "",
                    errorMessage = null
                )
            }.onFailure { err ->
                _uiState.value = _uiState.value.copy(
                    isSubmitting = false,
                    errorMessage = err.message ?: "Unable to submit report. Please check your connection or use Share Logs."
                )
            }
        }
    }
}
