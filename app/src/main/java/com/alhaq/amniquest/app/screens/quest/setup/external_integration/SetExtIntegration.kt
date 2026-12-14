package com.alhaq.amniquest.app.screens.quest.setup.external_integration

import android.annotation.SuppressLint
import android.app.Application
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavHostController
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import com.alhaq.amniquest.app.screens.components.AmniTopBar
import com.alhaq.amniquest.backed.repositories.QuestRepository
import com.alhaq.amniquest.backed.repositories.UserRepository
import com.alhaq.amniquest.data.BaseIntegrationId
import com.alhaq.amniquest.data.CommonQuestInfo
import com.alhaq.amniquest.data.DayOfWeek
import com.alhaq.amniquest.data.json
import org.json.JSONObject
import java.util.UUID
import javax.inject.Inject

private const val TRUSTED_INTEGRATIONS_PREFIX = "file:///android_asset/integrations/"

enum class LocalIntegrationPreset(
    val id: String,
    val label: String,
    val setupUrl: String?
) {
    DUOLINGO("duolingo-lesson", "Duolingo", "${TRUSTED_INTEGRATIONS_PREFIX}duolingo/setup.html"),
    GITHUB("github-commits", "GitHub", "${TRUSTED_INTEGRATIONS_PREFIX}github/setup.html"),
    POMODORO("pomodoro-quest", "Pomodoro", "${TRUSTED_INTEGRATIONS_PREFIX}pomodoro/setup.html"),
    CUSTOM("custom", "Custom JSON", null)
}

internal fun isTrustedIntegrationAssetUrl(url: String?): Boolean {
    return url != null && url.startsWith(TRUSTED_INTEGRATIONS_PREFIX)
}

@Serializable
private data class LocalIntegrationPayload(
    val title: String = "",
    val instructions: String = "",
    val reward: Int = 5,
    val time_range: List<Int> = listOf(0, 24),
    val quest_json: String = ""
)

internal fun parseLocalIntegrationQuestPayload(
    payloadJson: String,
    userId: String
): CommonQuestInfo {
    val payload = json.decodeFromString<LocalIntegrationPayload>(payloadJson)
    val title = payload.title.trim()
    require(title.isNotEmpty()) { "Quest title is required." }
    val questJson = payload.quest_json.trim()
    require(questJson.isNotEmpty()) { "quest_json is required." }

    val timeRange = if (payload.time_range.size >= 2) {
        listOf(
            payload.time_range[0].coerceIn(0, 23),
            payload.time_range[1].coerceIn(1, 24)
        )
    } else {
        listOf(0, 24)
    }

    return CommonQuestInfo(
        id = UUID.randomUUID().toString(),
        title = title,
        instructions = payload.instructions,
        reward = payload.reward.coerceIn(1, 50),
        integration_id = BaseIntegrationId.EXTERNAL_INTEGRATION,
        selected_days = DayOfWeek.entries.toSet(),
        quest_json = questJson,
        time_range = timeRange,
        user_id = userId,
        synced = false
    )
}

@HiltViewModel
class ExternalIntegrationQuestVM @Inject constructor(
    private val questRepository: QuestRepository,
    private val userRepository: UserRepository,
    application: Application,
) : AndroidViewModel(application) {

    companion object {
        const val ACTION_QUEST_CREATED = "com.alhaq.amniquest.ACTION_QUEST_CREATED"
    }

    val isQuestCreated = MutableStateFlow(false)

    fun saveLocalIntegrationQuest(
        payloadJson: String,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            runCatching {
                val quest = parseLocalIntegrationQuestPayload(
                    payloadJson = payloadJson,
                    userId = userRepository.getUserId()
                )
                questRepository.upsertQuest(quest)
                isQuestCreated.value = true
            }.onFailure { err ->
                onError(err.message ?: "Invalid quest configuration.")
            }
        }
    }

    fun importFullQuestJson(
        rawJson: String,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            runCatching {
                val parsed = json.decodeFromString<CommonQuestInfo>(rawJson)
                questRepository.upsertQuest(
                    parsed.copy(
                        integration_id = BaseIntegrationId.EXTERNAL_INTEGRATION,
                        user_id = userRepository.getUserId(),
                        synced = false
                    )
                )
                isQuestCreated.value = true
            }.onFailure { err ->
                onError(err.message ?: "Invalid JSON format.")
            }
        }
    }
}

private class LocalIntegrationSetupBridge(
    private val webView: WebView,
    private val onCreateQuest: (String) -> Unit
) {
    @JavascriptInterface
    fun createLocalQuest(questJson: String) {
        webView.post {
            if (!isTrustedIntegrationAssetUrl(webView.url)) {
                return@post
            }
            onCreateQuest(questJson)
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SetExtIntegration(
    navController: NavHostController,
    initialPresetId: String? = null,
    vm: ExternalIntegrationQuestVM = hiltViewModel()
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val isQuestCreated by vm.isQuestCreated.collectAsState()

    val initialPreset = remember(initialPresetId) {
        when {
            initialPresetId == null || initialPresetId == "ntg" -> LocalIntegrationPreset.DUOLINGO
            initialPresetId.startsWith("duolingo") -> LocalIntegrationPreset.DUOLINGO
            initialPresetId.startsWith("github") -> LocalIntegrationPreset.GITHUB
            initialPresetId.startsWith("pomodoro") -> LocalIntegrationPreset.POMODORO
            else -> LocalIntegrationPreset.CUSTOM
        }
    }
    var selectedPreset by remember { mutableStateOf(initialPreset) }
    var customJson by remember { mutableStateOf("") }
    var jsonError by remember { mutableStateOf("") }

    LaunchedEffect(isQuestCreated) {
        if (isQuestCreated) {
            Toast.makeText(context, "Quest created locally!", Toast.LENGTH_SHORT).show()
            navController.popBackStack()
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            AmniTopBar(
                title = "External Integrations",
                onBack = { navController.popBackStack() }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LocalIntegrationPreset.entries.forEach { preset ->
                    FilterChip(
                        selected = selectedPreset == preset,
                        onClick = { selectedPreset = preset },
                        label = { Text(preset.label) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            val setupUrl = selectedPreset.setupUrl
            if (setupUrl != null) {
                AndroidView(
                    factory = { ctx ->
                        WebView(ctx).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                            settings.apply {
                                javaScriptEnabled = true
                                domStorageEnabled = true
                                @Suppress("DEPRECATION")
                                allowFileAccessFromFileURLs = false
                                @Suppress("DEPRECATION")
                                allowUniversalAccessFromFileURLs = false
                            }
                            addJavascriptInterface(
                                LocalIntegrationSetupBridge(this) { payload ->
                                    vm.saveLocalIntegrationQuest(payload) { msg ->
                                        Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()
                                    }
                                },
                                "AmniSetupBridge"
                            )
                            webViewClient = object : WebViewClient() {
                                override fun onPageFinished(view: WebView?, url: String?) {
                                    super.onPageFinished(view, url)
                                    val themeJson = JSONObject().apply {
                                        put("primary", colors.primary.toHex())
                                        put("onPrimary", colors.onPrimary.toHex())
                                        put("background", colors.background.toHex())
                                        put("surface", colors.surfaceContainer.toHex())
                                        put("onSurface", colors.onSurface.toHex())
                                        put("error", colors.error.toHex())
                                    }.toString()
                                    view?.evaluateJavascript("applyTheme($themeJson);", null)
                                }
                            }
                            loadUrl(setupUrl)
                        }
                    },
                    update = { webView ->
                        if (webView.url != setupUrl) {
                            webView.loadUrl(setupUrl)
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Import Custom Integration JSON",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Paste a CommonQuestInfo JSON payload to create a local external integration quest without any cloud server or token.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = customJson,
                        onValueChange = {
                            customJson = it
                            jsonError = ""
                        },
                        label = { Text("Quest JSON") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp)
                    )
                    if (jsonError.isNotEmpty()) {
                        Text(
                            text = jsonError,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Button(
                        onClick = {
                            vm.importFullQuestJson(customJson) { err ->
                                jsonError = err
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Import Local Quest")
                    }
                }
            }
        }
    }
}

private fun Color.toHex(): String {
    val r = (red * 255).toInt().coerceIn(0, 255)
    val g = (green * 255).toInt().coerceIn(0, 255)
    val b = (blue * 255).toInt().coerceIn(0, 255)
    return String.format("#%02X%02X%02X", r, g, b)
}
