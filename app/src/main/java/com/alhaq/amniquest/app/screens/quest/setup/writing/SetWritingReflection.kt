package com.alhaq.amniquest.app.screens.quest.setup.writing

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Done
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavHostController
import dagger.hilt.android.lifecycle.HiltViewModel
import com.alhaq.amniquest.app.screens.components.AmniPrimaryButton
import com.alhaq.amniquest.app.screens.components.AmniTopBar
import com.alhaq.amniquest.app.screens.etc.MarkdownComposer
import com.alhaq.amniquest.app.screens.etc.MdComponent
import com.alhaq.amniquest.app.screens.etc.parseMarkdown
import com.alhaq.amniquest.app.screens.quest.setup.CommonSetBaseQuest
import com.alhaq.amniquest.app.screens.quest.setup.QuestSetupViewModel
import com.alhaq.amniquest.app.screens.quest.setup.ReviewDialog
import com.alhaq.amniquest.backed.repositories.QuestRepository
import com.alhaq.amniquest.backed.repositories.UserRepository
import com.alhaq.amniquest.data.BaseIntegrationId
import com.alhaq.amniquest.data.json
import com.alhaq.amniquest.data.quest.writing.WritingReflectionConfig
import javax.inject.Inject

@HiltViewModel
class SetWritingReflectionViewModel @Inject constructor(
    questRepository: QuestRepository,
    userRepository: UserRepository
) : QuestSetupViewModel(questRepository, userRepository)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SetWritingReflection(
    editQuestId: String? = null,
    navController: NavHostController,
    viewModel: SetWritingReflectionViewModel = hiltViewModel()
) {
    val questInfoState by viewModel.questInfoState.collectAsState()
    val isReviewDialogVisible by viewModel.isReviewDialogVisible.collectAsState()

    var prompt by remember { mutableStateOf("Write a short reflection on today's habit or intention.") }
    var minWordCount by remember { mutableIntStateOf(15) }
    var isMdEditorVisible by remember { mutableStateOf(false) }
    val parsedMarkdown = remember { mutableStateOf(listOf<MdComponent>()) }
    val scrollState = rememberScrollState()

    BackHandler(isMdEditorVisible) {
        isMdEditorVisible = false
    }

    LaunchedEffect(editQuestId) {
        viewModel.loadQuestUpperData(editQuestId, BaseIntegrationId.WRITING_REFLECTION)
        if (editQuestId != null) {
            val existing = viewModel.loadQuestData(editQuestId)
            if (existing != null && existing.quest_json.isNotBlank()) {
                runCatching {
                    val cfg = json.decodeFromString<WritingReflectionConfig>(existing.quest_json)
                    prompt = cfg.prompt
                    minWordCount = cfg.minWordCount.coerceIn(5, 100)
                }
            }
        }
    }

    if (isReviewDialogVisible) {
        val config = WritingReflectionConfig(prompt = prompt.trim(), minWordCount = minWordCount)
        val baseQuest = viewModel.getBaseQuestInfo()
        ReviewDialog(
            items = listOf(baseQuest, config),
            onConfirm = {
                viewModel.addQuestToDb(json.encodeToString(config), 5) {
                    navController.popBackStack()
                }
            },
            onDismiss = { viewModel.isReviewDialogVisible.value = false }
        )
    }

    if (isMdEditorVisible) {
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
                title = if (editQuestId == null) "Writing Reflection" else "Edit Writing Quest",
                onBack = { navController.popBackStack() }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
                .verticalScroll(scrollState),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CommonSetBaseQuest(
                createdOnDate = viewModel.userCreatedOn,
                questInfoState = questInfoState,
                isTimeRangeSupported = true,
                onAdvancedMdEditor = {
                    parsedMarkdown.value = parseMarkdown(questInfoState.instructions)
                    isMdEditorVisible = true
                }
            )

            OutlinedTextField(
                value = prompt,
                onValueChange = { prompt = it },
                label = { Text("Reflection Prompt") },
                placeholder = { Text("What are you reflecting on today?") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 2,
                maxLines = 4
            )

            Text(
                text = "Minimum Word Count: $minWordCount words",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold
            )
            Slider(
                value = minWordCount.toFloat(),
                onValueChange = { minWordCount = it.toInt() },
                valueRange = 5f..100f,
                steps = 18
            )

            AmniPrimaryButton(
                text = if (editQuestId == null) "Create Quest" else "Save Changes",
                icon = Icons.Default.Done,
                enabled = questInfoState.selectedDays.isNotEmpty() && prompt.isNotBlank(),
                onClick = { viewModel.isReviewDialogVisible.value = true },
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}
