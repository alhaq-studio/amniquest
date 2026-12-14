package com.alhaq.amniquest.app.screens.quest.setup.deep_focus

import android.annotation.SuppressLint
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Done
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavHostController
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import com.alhaq.amniquest.R
import com.alhaq.amniquest.app.navigation.RootRoute
import com.alhaq.amniquest.app.screens.components.AmniPrimaryButton
import com.alhaq.amniquest.app.screens.components.AmniSecondaryButton
import com.alhaq.amniquest.app.screens.components.AmniTopBar
import com.alhaq.amniquest.app.screens.etc.MarkdownComposer
import com.alhaq.amniquest.app.screens.etc.MdComponent
import com.alhaq.amniquest.app.screens.etc.parseMarkdown
import com.alhaq.amniquest.app.screens.quest.setup.CommonSetBaseQuest
import com.alhaq.amniquest.app.screens.quest.setup.QuestSetupViewModel
import com.alhaq.amniquest.app.screens.quest.setup.ReviewDialog
import com.alhaq.amniquest.data.IntegrationId
import com.alhaq.amniquest.backed.repositories.QuestRepository
import com.alhaq.amniquest.backed.repositories.UserRepository
import com.alhaq.amniquest.data.BaseIntegrationId
import com.alhaq.amniquest.data.json
import com.alhaq.amniquest.data.quest.focus.DeepFocus
import com.alhaq.amniquest.data.quest.focus.FocusTimeConfig
import javax.inject.Inject

@HiltViewModel
class SetDeepFocusViewModelQuest @Inject constructor(
    questRepository: QuestRepository, userRepository: UserRepository
) : QuestSetupViewModel(questRepository, userRepository){
    var selectedApps :SnapshotStateList<String> = mutableStateListOf()

    var focusTimeConfig = MutableStateFlow(FocusTimeConfig())
    var showAppSelectionDialog = MutableStateFlow(false)

    fun getDeepFocusQuest(): DeepFocus{
        return DeepFocus(
            focusTimeConfig = focusTimeConfig.value,
            unrestrictedApps = selectedApps.toSet(),
            nextFocusDurationInMillis = focusTimeConfig.value.initialTimeInMs
        )
    }
    fun saveQuest(onSuccess:()-> Unit){
        addQuestToDb(json.encodeToString(getDeepFocusQuest())) { onSuccess() }

    }
}

@OptIn(ExperimentalMaterial3Api::class)
@SuppressLint("UnrememberedMutableState")
@Composable
fun SetDeepFocus(editQuestId:String? = null,navController: NavHostController, viewModel: SetDeepFocusViewModelQuest = hiltViewModel()) {

    val haptic = LocalHapticFeedback.current
    val showAppSelectionDialog by viewModel.showAppSelectionDialog.collectAsState()
    val selectedApps = viewModel.selectedApps
    val focusTimeConfig by viewModel.focusTimeConfig.collectAsState()
    val questInfoState by viewModel.questInfoState.collectAsState()
    val isReviewDialogVisible by viewModel.isReviewDialogVisible.collectAsState()

    val scrollState = rememberScrollState()

    val parsedMarkdown = remember { mutableStateOf(listOf<MdComponent>()) }
    var isMdEditorVisible by remember { mutableStateOf(false) }

    BackHandler(isMdEditorVisible) {
        isMdEditorVisible = false
    }
    LaunchedEffect(Unit) {
        viewModel.loadQuestUpperData(editQuestId, BaseIntegrationId.DEEP_FOCUS) {
            if (it.quest_json.isNotBlank()) {
                runCatching { json.decodeFromString<DeepFocus>(it.quest_json) }.getOrNull()?.let { deepFocus ->
                    viewModel.focusTimeConfig.value = deepFocus.focusTimeConfig
                    selectedApps.addAll(deepFocus.unrestrictedApps)
                }
            }
        }
    }
    if (showAppSelectionDialog) {
        SelectAppsDialog(
            selectedApps = viewModel.selectedApps,
            onDismiss = {
                viewModel.showAppSelectionDialog.value = false
            }
        )
    }

    if(isMdEditorVisible){
        MarkdownComposer(
            list = parsedMarkdown.value,
            generatedMarkdown = questInfoState
        )
        return
    }
    if (isReviewDialogVisible) {
        val baseQuest = viewModel.getBaseQuestInfo()
        val deepFocus = viewModel.getDeepFocusQuest()
        ReviewDialog(
            items = listOf(
                baseQuest, deepFocus
            ),

            onConfirm = {
                viewModel.saveQuest {
                    navController.popBackStack()

                }
            },
            onDismiss = {
                viewModel.isReviewDialogVisible.value = false
            }
        )
    }
    Scaffold(
        modifier = Modifier.safeDrawingPadding(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            AmniTopBar(
                title = if (editQuestId == null) "Deep Focus" else "Edit Deep Focus",
                onBack = { navController.popBackStack() },
                actions = {
                    androidx.compose.material3.IconButton(
                        onClick = {
                            navController.navigate("${RootRoute.IntegrationDocs.route}${IntegrationId.DEEP_FOCUS.name}")
                        }
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.outline_help_24),
                            contentDescription = "Help",
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            )
        }
    )
    { paddingValues ->

        Box(Modifier.padding(paddingValues)) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {

                CommonSetBaseQuest(viewModel.userCreatedOn, questInfoState, onAdvancedMdEditor = {
                    parsedMarkdown.value = parseMarkdown(questInfoState.instructions)

                    isMdEditorVisible = true
                })

                AmniSecondaryButton(
                    text = "Selected App Exceptions (${selectedApps.size})",
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        viewModel.showAppSelectionDialog.value = true
                    }
                )

                SetFocusTimeUI(focusTimeConfig) {
                    viewModel.focusTimeConfig.value = it
                }

                AmniPrimaryButton(
                    text = if (editQuestId == null) "Create Quest" else "Save Changes",
                    icon = Icons.Default.Done,
                    onClick = {
                        viewModel.isReviewDialogVisible.value = true
                    },
                    enabled = questInfoState.selectedDays.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.size(100.dp))
            }

        }
    }
}