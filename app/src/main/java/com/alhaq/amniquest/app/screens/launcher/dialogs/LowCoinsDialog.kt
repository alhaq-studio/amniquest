package com.alhaq.amniquest.app.screens.launcher.dialogs

import android.graphics.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.graphics.createBitmap
import androidx.navigation.NavController
import com.alhaq.amniquest.app.navigation.LauncherDialogRoutes
import com.alhaq.amniquest.app.screens.components.AmniDialogSurface
import com.alhaq.amniquest.app.screens.components.AmniPrimaryButton

@Composable
fun LowCoinsDialog(
    coins: Int,
    pkgName: String,
    navController: NavController
) {
    val context = LocalContext.current
    val bitmap = remember(pkgName) {
        runCatching {
            val appIconDrawable = context.packageManager.getApplicationIcon(pkgName)
            val width = appIconDrawable.intrinsicWidth.coerceAtLeast(1)
            val height = appIconDrawable.intrinsicHeight.coerceAtLeast(1)
            val bmp = createBitmap(width, height)
            val canvas = Canvas(bmp)
            appIconDrawable.setBounds(0, 0, canvas.width, canvas.height)
            appIconDrawable.draw(canvas)
            bmp.asImageBitmap()
        }.getOrNull()
    }
    val appName = remember(pkgName) {
        runCatching {
            context.packageManager.getApplicationInfo(pkgName, 0)
                .loadLabel(context.packageManager).toString()
        }.getOrDefault(pkgName)
    }

    AmniDialogSurface(
        modifier = Modifier.padding(horizontal = 20.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap,
                    contentDescription = "$appName Icon",
                    modifier = Modifier.size(64.dp)
                )
            }

            Text(
                text = "Not Enough Coins",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )

            Text(
                text = "Balance: $coins coins",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )

            Text(
                text = "Complete a quest to earn coins before unlocking $appName.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            AmniPrimaryButton(
                text = "Start a Quest",
                onClick = {
                    navController.navigate(LauncherDialogRoutes.ShowAllQuest.route)
                },
                modifier = Modifier.fillMaxWidth()
            )

            TextButton(
                onClick = {
                    navController.navigate(LauncherDialogRoutes.MakeAChoice.route)
                }
            ) {
                Text(
                    text = "Need temporary access?",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
