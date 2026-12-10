package com.alhaq.amniquest.app.screens.quest.view

import android.app.Application
import android.content.Context
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import androidx.hilt.navigation.compose.hiltViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import com.alhaq.amniquest.app.screens.components.TopBarActions
import com.alhaq.amniquest.app.screens.quest.view.components.ComposableFocusLockBanner
import com.alhaq.amniquest.app.screens.quest.view.components.MdPad
import com.alhaq.amniquest.app.screens.quest.view.dialogs.QuestSkipperDialog
import com.alhaq.amniquest.app.theme.LocalCustomTheme
import com.alhaq.amniquest.app.theme.LocalIs24HrClock
import com.alhaq.amniquest.app.theme.smoothYellow
import com.alhaq.amniquest.backed.repositories.QuestRepository
import com.alhaq.amniquest.backed.repositories.StatsRepository
import com.alhaq.amniquest.backed.repositories.UserRepository
import com.alhaq.amniquest.core.core.utils.VibrationHelper
import com.alhaq.amniquest.core.core.utils.getCurrentDate
import com.alhaq.amniquest.core.utils.managers.IslamicQuestDetector
import com.alhaq.amniquest.core.utils.managers.QuestHelper
import com.alhaq.amniquest.data.CommonQuestInfo
import com.alhaq.amniquest.data.game.InventoryItem
import com.alhaq.amniquest.data.json
import com.alhaq.amniquest.data.quest.writing.WritingReflectionConfig
import com.alhaq.amniquest.data.xpToRewardForQuest
import javax.inject.Inject

@HiltViewModel
class WritingReflectionQuestViewVM @Inject constructor(
    questRepository: QuestRepository,
    userRepository: UserRepository,
    statsRepository: StatsRepository,
    application: Application
) : ViewQuestVM(questRepository, userRepository, statsRepository, application) {

    private val reflectionPrefs = application.getSharedPreferences("local_reflections", Context.MODE_PRIVATE)

    fun loadTodayReflection(questId: String): String {
        return reflectionPrefs.getString("${questId}_${getCurrentDate()}", "") ?: ""
    }

    fun saveTodayReflection(questId: String, text: String, trim: Boolean = true) {
        val value = if (trim) text.trim() else text
        reflectionPrefs.edit {
            putString("${questId}_${getCurrentDate()}", value)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WritingReflectionQuestView(
    commonQuestInfo: CommonQuestInfo,
    viewModel: WritingReflectionQuestViewVM = hiltViewModel()
) {
    val isQuestComplete by viewModel.isQuestComplete.collectAsState()
    val isInTimeRange by viewModel.isInTimeRange.collectAsState()
    val coins by viewModel.coins.collectAsState()
    val is24Hr = LocalIs24HrClock.current
    val scrollState = rememberScrollState()

    val config = remember(commonQuestInfo.quest_json) {
        runCatching {
            if (commonQuestInfo.quest_json.isNotBlank()) {
                json.decodeFromString<WritingReflectionConfig>(commonQuestInfo.quest_json)
            } else {
                WritingReflectionConfig()
            }
        }.getOrDefault(WritingReflectionConfig())
    }

    var reflectionText by remember(commonQuestInfo.id) {
        mutableStateOf(viewModel.loadTodayReflection(commonQuestInfo.id))
    }
    val wordCount = WritingReflectionConfig.countWords(reflectionText)
    val minWords = config.minWordCount.coerceAtLeast(1)
    val progress = (wordCount.toFloat() / minWords.toFloat()).coerceIn(0f, 1f)

    var isFocusRunning by remember { mutableStateOf(false) }

    val hideCompleteBtn = isQuestComplete || !isInTimeRange
    val backDispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher

    LaunchedEffect(Unit) {
        viewModel.setCommonQuest(commonQuestInfo)
    }

    Scaffold(
        modifier = Modifier.safeDrawingPadding(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {},
                navigationIcon = {
                    IconButton(onClick = { backDispatcher?.onBackPressed() }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                colors = androidx.compose.material3.TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                actions = {
                    TopBarActions(coins, 0, isCoinsVisible = true)
                }
            )
        },
        floatingActionButton = {
            Row(
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!isQuestComplete && viewModel.getInventoryItemCount(InventoryItem.QUEST_SKIPPER) > 0) {
                    Image(
                        painter = painterResource(com.alhaq.amniquest.data.R.drawable.quest_skipper),
                        contentDescription = "Use quest skipper",
                        modifier = Modifier
                            .size(30.dp)
                            .clickable {
                                VibrationHelper.vibrate(50)
                                viewModel.isQuestSkippedDialogVisible.value = true
                            }
                    )
                }
                if (!hideCompleteBtn) {
                    Spacer(modifier = Modifier.width(12.dp))
                    Button(
                        enabled = wordCount >= minWords && !isFocusRunning,
                        onClick = {
                            VibrationHelper.vibrate(100)
                            viewModel.saveTodayReflection(commonQuestInfo.id, reflectionText)
                            viewModel.saveMarkedQuestToDb()
                        }
                    ) {
                        Text(text = if (wordCount >= minWords) "Complete Quest" else "$wordCount / $minWords words")
                    }
                }
            }
        }
    ) { innerPadding ->
        QuestSkipperDialog(viewModel)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .verticalScroll(scrollState),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = commonQuestInfo.title,
                style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
                textDecoration = if (isQuestComplete) TextDecoration.LineThrough else TextDecoration.None
            )

            val isIslamic = remember(commonQuestInfo.id, commonQuestInfo.title, commonQuestInfo.instructions) {
                IslamicQuestDetector.isIslamicQuest(commonQuestInfo)
            }
            if (isQuestComplete) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (isIslamic) {
                            "Completed today (Alhamdulillah). Small consistent deeds build lasting light."
                        } else {
                            "Completed today. Every small repetition strengthens your habit."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            } else {
                Text(
                    text = if (isIslamic) {
                        "Niyyah: Renew your intention sincerely before you write."
                    } else {
                        "Intention: Take one focused breath and write honestly."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = (if (!isQuestComplete) "Reward" else "Next Reward") + ": ${commonQuestInfo.reward} coins + ${
                        xpToRewardForQuest(viewModel.level)
                    } xp",
                    style = MaterialTheme.typography.bodyLarge
                )
                if (!isQuestComplete && viewModel.isBoosterActive(InventoryItem.XP_BOOSTER)) {
                    Text(
                        text = " + ",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Black,
                        color = smoothYellow
                    )
                    Image(
                        painter = painterResource(InventoryItem.XP_BOOSTER.icon),
                        contentDescription = InventoryItem.XP_BOOSTER.simpleName,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = " ${xpToRewardForQuest(viewModel.level)} xp",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Black,
                        color = smoothYellow
                    )
                }
            }

            Text(
                text = "Time: ${QuestHelper.formatQuestWindow(commonQuestInfo, is24Hr)}",
                style = MaterialTheme.typography.bodyLarge
            )

            ComposableFocusLockBanner(
                commonQuestInfo = commonQuestInfo,
                isQuestComplete = isQuestComplete,
                onFocusRunningChanged = { isFocusRunning = it }
            )

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Reflection Prompt",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = config.prompt,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }

            OutlinedTextField(
                value = reflectionText,
                onValueChange = { updated ->
                    reflectionText = updated
                    viewModel.saveTodayReflection(commonQuestInfo.id, updated, trim = false)
                },
                enabled = true,
                label = { Text("Your Local Reflection (Never Uploaded)") },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp),
                maxLines = 10
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Word count: $wordCount / $minWords",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (wordCount >= minWords) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Stored 100% locally",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
            )

            MdPad(commonQuestInfo)
            Spacer(modifier = Modifier.height(72.dp))
        }
    }
}
