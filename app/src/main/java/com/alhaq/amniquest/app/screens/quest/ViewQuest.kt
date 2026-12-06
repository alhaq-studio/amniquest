package com.alhaq.amniquest.app.screens.quest

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import com.alhaq.amniquest.app.screens.components.AmniDialogSurface
import com.alhaq.amniquest.app.screens.components.AmniPrimaryButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.navigation.NavHostController
import kotlinx.coroutines.launch
import com.alhaq.amniquest.app.navigation.RootRoute
import com.alhaq.amniquest.backed.repositories.QuestRepository
import com.alhaq.amniquest.core.utils.managers.QuestHelper
import com.alhaq.amniquest.data.CommonQuestInfo
import com.alhaq.amniquest.data.toAdv

@Composable
fun ViewQuest(
    navController: NavHostController,
    questRepository: QuestRepository,
    id: String
) {
    val context = LocalContext.current

    val showDestroyQuestDialog = remember { mutableStateOf(false) }

    val scope = rememberCoroutineScope()

    var commonQuestInfo by remember { mutableStateOf<CommonQuestInfo?>(null) }

    LaunchedEffect(Unit) {
        commonQuestInfo = questRepository.getQuestById(id)
    }

    Surface(color = MaterialTheme.colorScheme.background) {
        if(commonQuestInfo!=null) {
            if (QuestHelper.Companion.isNeedAutoDestruction(commonQuestInfo!!)) {
                showDestroyQuestDialog.value = true
            } else {
                commonQuestInfo!!.integration_id.toAdv().viewScreen.invoke(commonQuestInfo!!)
            }
            if (showDestroyQuestDialog.value)
                DestroyQuestDialog {
                commonQuestInfo!!.is_destroyed = true
                commonQuestInfo!!.synced = false
                commonQuestInfo!!.last_updated = System.currentTimeMillis()
                scope.launch {
                    questRepository.upsertQuest(commonQuestInfo!!)
                }
                    navController.navigate(RootRoute.HomeScreen.route) {
                        popUpTo(RootRoute.ViewQuest.route) { inclusive = true }
                    }
            }
        }
    }

}

@Composable
private fun DestroyQuestDialog(onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        AmniDialogSurface(modifier = Modifier.padding(16.dp)) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = "This quest has reached its end date and has been archived.",
                    color = MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center
                )
                AmniPrimaryButton(
                    text = "Close",
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}