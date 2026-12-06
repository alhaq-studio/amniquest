package com.alhaq.amniquest.app.screens.quest.setup.swift_mark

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
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavHostController
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import com.alhaq.amniquest.R
import com.alhaq.amniquest.app.navigation.RootRoute
import com.alhaq.amniquest.app.screens.components.AmniPrimaryButton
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
import javax.inject.Inject

@HiltViewModel
class SetSwiftMarkViewModelQuest @Inject constructor (questRepository: QuestRepository,
                                                      userRepository: UserRepository
): QuestSetupViewModel(questRepository, userRepository)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SetSwiftMark(editQuestId:String? = null,navController: NavHostController, viewModel: SetSwiftMarkViewModelQuest = hiltViewModel()) {
    val questInfoState by viewModel.questInfoState.collectAsState()

    var isMdEditorVisible by remember { mutableStateOf(false) }
    val scrollState = rememberScrollState()
    val isReviewDialogVisible by viewModel.isReviewDialogVisible.collectAsState()

    val parsedMarkdown = remember { mutableStateOf(listOf<MdComponent>()) }

    val cScope = rememberCoroutineScope()
    BackHandler(isMdEditorVisible) {
        isMdEditorVisible = false
    }
    LaunchedEffect(Unit) {
        viewModel.loadQuestUpperData(editQuestId, BaseIntegrationId.SWIFT_MARK)
    }

    if (isReviewDialogVisible) {
        val baseQuest = viewModel.getBaseQuestInfo()
        ReviewDialog(
            items = listOf(
                baseQuest
            ),
            onConfirm = {
                if(editQuestId==null) {
                    viewModel.addQuestToDb("", 1) {
                        navController.popBackStack()
                    }
                }else{
                    cScope.launch {
                        val questInfo = viewModel.loadQuestData(editQuestId)
                        viewModel.addQuestToDb(questInfo?.quest_json ?: "", questInfo?.reward ?: 1) {
                            navController.popBackStack()
                        }
                    }
                }
            },
            onDismiss = {
                viewModel.isReviewDialogVisible.value = false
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
    Scaffold(
        modifier = Modifier.safeDrawingPadding(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            AmniTopBar(
                title = if (editQuestId == null) "Swift Quest" else "Edit Swift Quest",
                onBack = { navController.popBackStack() },
                actions = {
                    androidx.compose.material3.IconButton(
                        onClick = {
                            navController.navigate("${RootRoute.IntegrationDocs.route}${IntegrationId.SWIFT_MARK.name}")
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
                AmniPrimaryButton(
                    text = if (editQuestId == null) "Create Quest" else "Save Changes",
                    icon = Icons.Default.Done,
                    enabled = questInfoState.selectedDays.isNotEmpty(),
                    onClick = {
                        viewModel.isReviewDialogVisible.value = true
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.size(64.dp))
            }
        }
    }
}