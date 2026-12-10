package com.alhaq.amniquest.app.screens.quest.view

import android.app.Application
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import com.alhaq.amniquest.app.screens.components.TopBarActions
import com.alhaq.amniquest.app.screens.quest.view.components.ComposableFocusLockBanner
import com.alhaq.amniquest.app.screens.quest.view.components.MdPad
import com.alhaq.amniquest.app.screens.quest.view.dialogs.QuestSkipperDialog
import com.alhaq.amniquest.app.theme.LocalCustomTheme
import com.alhaq.amniquest.app.theme.smoothYellow
import com.alhaq.amniquest.data.CommonQuestInfo
import com.alhaq.amniquest.backed.repositories.QuestRepository
import com.alhaq.amniquest.backed.repositories.StatsRepository
import com.alhaq.amniquest.backed.repositories.UserRepository
import com.alhaq.amniquest.core.core.utils.VibrationHelper
import com.alhaq.amniquest.app.theme.LocalIs24HrClock
import com.alhaq.amniquest.core.utils.managers.IslamicQuestDetector
import com.alhaq.amniquest.core.utils.managers.QuestHelper
import com.alhaq.amniquest.data.game.InventoryItem
import com.alhaq.amniquest.data.xpToRewardForQuest
import javax.inject.Inject

@HiltViewModel
class SwiftMarkQuestViewVModel @Inject constructor (questRepository: QuestRepository,
                                                    userRepository: UserRepository, statsRepository: StatsRepository,
                                                    application: Application
) : ViewQuestVM(questRepository, userRepository, statsRepository, application)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SwiftMarkQuestView(
    commonQuestInfo: CommonQuestInfo,
    viewModel: SwiftMarkQuestViewVModel = hiltViewModel()
) {

    val isQuestComplete by viewModel.isQuestComplete.collectAsState()
    val isInTimeRange by viewModel.isInTimeRange.collectAsState()
    val progress by viewModel.progress.collectAsState()

    val activeBoosts by viewModel.activeBoosts.collectAsState()

    val scrollState = rememberScrollState()
    val hideStartQuestBtn = isQuestComplete || !isInTimeRange
    val coins by viewModel.coins.collectAsState()
    val backDispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher

    LaunchedEffect(Unit) {
        viewModel.setCommonQuest(commonQuestInfo)
    }
    Scaffold(
        Modifier.safeDrawingPadding(),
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
                if(!isQuestComplete && viewModel.getInventoryItemCount(InventoryItem.QUEST_SKIPPER) > 0){
                    Image(
                        painter = painterResource(com.alhaq.amniquest.data.R.drawable.quest_skipper),
                        contentDescription = "use quest skipper",
                        modifier = Modifier.size(30.dp)
                            .clickable{
                                VibrationHelper.vibrate(50)
                                viewModel.isQuestSkippedDialogVisible.value = true
                            }
                    )

                }
                if(!hideStartQuestBtn) {
                    Spacer(modifier = Modifier.width(15.dp))
                    Button(
                        onClick = {
                            VibrationHelper.vibrate(100)
                            viewModel.saveMarkedQuestToDb()
                        }
                    ) {
                        Text(text = "Mark as Complete")
                    }
                }
            }
        }) { innerPadding ->

        QuestSkipperDialog(viewModel)
        Column(
            modifier = Modifier.padding(innerPadding)
                .padding(8.dp)
                .verticalScroll(scrollState)
        ) {
            Text(
                text = commonQuestInfo.title,
                style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
                textDecoration = if(isQuestComplete) TextDecoration.LineThrough else TextDecoration.None
            )
            val isIslamic = remember(commonQuestInfo.id, commonQuestInfo.title, commonQuestInfo.instructions) {
                IslamicQuestDetector.isIslamicQuest(commonQuestInfo)
            }
            if (isQuestComplete) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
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
                        "Niyyah: Renew your intention sincerely before you begin."
                    } else {
                        "Intention: Take one focused breath and start with your smallest step."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(vertical = 4.dp)
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = (if (!isQuestComplete) "Reward" else "Next Reward") + ": ${commonQuestInfo.reward} coins + ${
                        xpToRewardForQuest(
                            viewModel.level
                        )
                    } xp",
                    style = MaterialTheme.typography.bodyLarge
                )
                if(!isQuestComplete && viewModel.isBoosterActive(InventoryItem.XP_BOOSTER)) {
                    Text(
                        text = " + ",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Black,
                        color = smoothYellow
                    )
                    Image(painter = painterResource( InventoryItem.XP_BOOSTER.icon),
                        contentDescription = InventoryItem.XP_BOOSTER.simpleName,
                        Modifier.size(20.dp))
                    Text(
                        text = " ${
                            xpToRewardForQuest(
                                viewModel.level
                            )
                        } xp",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Black,
                        color = smoothYellow
                    )
                }
            }

            Text(
                text = "Time: ${QuestHelper.formatQuestWindow(commonQuestInfo, LocalIs24HrClock.current)}",
                style = MaterialTheme.typography.bodyLarge
            )

            ComposableFocusLockBanner(
                commonQuestInfo = commonQuestInfo,
                isQuestComplete = isQuestComplete
            )

            MdPad(commonQuestInfo)
        }
    }
}