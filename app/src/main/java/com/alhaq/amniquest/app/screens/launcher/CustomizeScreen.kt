package com.alhaq.amniquest.app.screens.launcher

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.navigation.NavController
import dagger.hilt.android.lifecycle.HiltViewModel
import com.alhaq.amniquest.R
import com.alhaq.amniquest.ThemePreview
import com.alhaq.amniquest.app.navigation.RootRoute
import com.alhaq.amniquest.app.screens.components.AmniBadge
import com.alhaq.amniquest.app.screens.components.AmniDialogSurface
import com.alhaq.amniquest.app.screens.components.AmniFilterChip
import com.alhaq.amniquest.app.screens.components.AmniPrimaryButton
import com.alhaq.amniquest.app.screens.components.AmniSecondaryButton
import com.alhaq.amniquest.app.screens.components.AmniSectionCard
import com.alhaq.amniquest.app.screens.components.AmniTopBar
import com.alhaq.amniquest.app.theme.customThemes.BaseTheme
import com.alhaq.amniquest.homeWidgets
import com.alhaq.amniquest.themes
import com.alhaq.amniquest.backed.repositories.UserRepository
import com.alhaq.amniquest.core.core.utils.toHex
import javax.inject.Inject

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import com.alhaq.amniquest.app.theme.backgrounds.CUSTOM_WALLPAPER_NAME
import com.alhaq.amniquest.app.theme.backgrounds.HomeBackgroundRenderer
import com.alhaq.amniquest.app.theme.backgrounds.saveCustomWallpaperFromUri

enum class CustomizeCategory(val simpleName: String) {
    THEME("Theme"),
    HOME_WIDGET("Home Widget"),
    WALLPAPERS("Wallpapers"),
}

@HiltViewModel
class CustomizeViewModel @Inject constructor(
    private val userRepository: UserRepository
): ViewModel() {
    var selectedCategory by mutableStateOf<CustomizeCategory>(CustomizeCategory.THEME)
        private set

    var purchasedThemes by mutableStateOf(userRepository.userInfo.customization_info.purchasedThemes.toList())
    var purchasedWidgets by mutableStateOf(userRepository.userInfo.customization_info.purchasedWidgets.toList())
    var purchasedBackgrounds by mutableStateOf(userRepository.userInfo.customization_info.purchasedBackgrounds.toList())
    var equippedTheme by mutableStateOf(userRepository.userInfo.customization_info.equippedTheme)
    var equippedWidget by mutableStateOf(userRepository.userInfo.customization_info.equippedWidget)
    var equippedBackground by mutableStateOf(userRepository.userInfo.customization_info.equippedBackground)
    var customWallpaperPath by mutableStateOf(userRepository.userInfo.customization_info.customWallpaperPath)

    fun equipTheme(theme: String){
        equippedTheme = theme
        userRepository.userInfo.customization_info.equippedTheme = theme
        userRepository.saveUserInfo()
    }
    fun selectCategory(category: CustomizeCategory){
        selectedCategory = category
    }
    fun equipWidget(key: String){
        equippedWidget = key
        userRepository.userInfo.customization_info.equippedWidget = key
        userRepository.saveUserInfo()
    }
    fun equipBackground(bg: String){
        equippedBackground = bg
        userRepository.userInfo.customization_info.equippedBackground = bg
        userRepository.saveUserInfo()
    }
    fun setCustomWallpaper(path: String){
        customWallpaperPath = path
        userRepository.userInfo.customization_info.customWallpaperPath = path
        equipBackground(CUSTOM_WALLPAPER_NAME)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomizeScreen(
    navController: NavController,
    viewModel: CustomizeViewModel = hiltViewModel(),
    currentTheme: MutableState<BaseTheme>
) {
    val context = LocalContext.current
    var selectedThemeItem by remember { mutableStateOf<BaseTheme?>(null) }
    var selectedWidgetItem by remember { mutableStateOf<String?>(null) }
    var selectedBackgroundItem by remember { mutableStateOf<String?>(null) }
    var showSuccessMessage by remember { mutableStateOf<Triple<String, String, () -> Unit>?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            val path = saveCustomWallpaperFromUri(context, uri)
            if (path != null) {
                viewModel.setCustomWallpaper(path)
                showSuccessMessage = Triple("Custom Wallpaper updated", "Go Back", {
                    navController.popBackStack()
                })
            }
        }
    }

    // auto dismiss message
    showSuccessMessage?.let { message ->
        LaunchedEffect(message) {
            val result = snackbarHostState
                .showSnackbar(
                    message = message.first,
                    actionLabel = message.second,
                )
            when (result) {
                SnackbarResult.Dismissed -> {}
                SnackbarResult.ActionPerformed -> {
                    message.third.invoke()
                }
            }
        }
    }
    Scaffold(
        topBar = {
            AmniTopBar(
                title = "Customize",
                onBack = { navController.navigateUp() }
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState)
        },
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            CategorySelector(
                selectedCategory = viewModel.selectedCategory,
                onCategorySelected = { viewModel.selectCategory(it) }
            )

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    BuyFromStoreBtn(
                        {
                            navController.navigate(RootRoute.Store.route)
                        },
                        text = "Buy More",
                        description = "Open store"
                    )
                }
                when (viewModel.selectedCategory) {
                    CustomizeCategory.THEME -> {
                        items(viewModel.purchasedThemes) { i ->
                            themes[i]?.let {
                                ItemCard(

                                    isItemEquipped = i == viewModel.equippedTheme,
                                    onClick = { selectedThemeItem = themes[i]!! },
                                    name = it.name,
                                    icon = R.drawable.ic_customize,
                                    description = it.description,
                                )
                            }
                        }
                    }


                    CustomizeCategory.HOME_WIDGET -> {
                        items(viewModel.purchasedWidgets) { i ->
                            homeWidgets[i]?.let {
                                ItemCard(
                                    isItemEquipped = i == viewModel.equippedWidget,
                                    onClick = { selectedWidgetItem = i },
                                    name = i,
                                    icon = R.drawable.ic_customize,
                                    description = "",
                                )
                            }
                        }
                    }

                    CustomizeCategory.WALLPAPERS -> {
                        items(viewModel.purchasedBackgrounds) { bgName ->
                            ItemCard(
                                isItemEquipped = bgName == viewModel.equippedBackground,
                                onClick = { selectedBackgroundItem = bgName },
                                name = bgName,
                                icon = R.drawable.ic_customize,
                                description = if (bgName == CUSTOM_WALLPAPER_NAME) "Your custom gallery photo" else "Handcrafted Wallpaper Art",
                            )
                        }
                    }
                }
            }
        }

        selectedThemeItem?.let { item ->
            EquipThemeDialog(
                onDismiss = { selectedThemeItem = null },
                onEquip = {
                    viewModel.equipTheme(item.name)
                    showSuccessMessage = Triple("${item.name} equipped", "Go Back", {
                        navController.popBackStack()
                    })
                    currentTheme.value = item
                },
                equippedItem = viewModel.equippedTheme,
                title = item.name,
                description = item.description,
                center = {
                    AmniSecondaryButton(
                        text = "Preview",
                        onClick = {
                            val intent = Intent(context, ThemePreview::class.java)
                            intent.putExtra("themeId", item.name)
                            context.startActivity(intent)
                        }
                    )
                    if (item.docLink != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        AmniSecondaryButton(
                            text = "Read Perks",
                            onClick = {
                                navController.navigate("${RootRoute.DocViewer.route}${item.docLink!!.toHex()}")
                            }
                        )
                    }
                },
            )
        }
        selectedWidgetItem?.let {
            EquipThemeDialog(
                onDismiss = { selectedWidgetItem = null },
                onEquip = {
                    viewModel.equipWidget(it)
                    showSuccessMessage = Triple("$it equipped", "Go Back", {
                        navController.popBackStack()
                    })
                },
                equippedItem = viewModel.equippedWidget,
                title = it,
                description = "",
                center = {
                    homeWidgets[it]?.invoke(Modifier.size(200.dp))
                },
            )
        }
        selectedBackgroundItem?.let { bgName ->
            EquipThemeDialog(
                onDismiss = { selectedBackgroundItem = null },
                onEquip = {
                    viewModel.equipBackground(bgName)
                    showSuccessMessage = Triple("$bgName equipped", "Go Back", {
                        navController.popBackStack()
                    })
                },
                equippedItem = viewModel.equippedBackground,
                title = bgName,
                description = if (bgName == CUSTOM_WALLPAPER_NAME) "Custom photo wallpaper from your device gallery." else "Handcrafted minimal wallpaper for your home screen.",
                center = {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier
                                .size(180.dp)
                                .clip(RoundedCornerShape(16.dp))
                        ) {
                            HomeBackgroundRenderer(
                                backgroundName = bgName,
                                scale = 1.0f,
                                offsetX = 0f,
                                offsetY = 0f,
                                dim = 0.2f,
                                customWallpaperPath = viewModel.customWallpaperPath
                            )
                        }
                        if (bgName == CUSTOM_WALLPAPER_NAME) {
                            Spacer(modifier = Modifier.height(10.dp))
                            AmniPrimaryButton(
                                text = "Choose Photo from Gallery",
                                onClick = { photoPickerLauncher.launch("image/*") }
                            )
                        }
                    }
                },
            )
        }

    }
}

@Composable
private fun CategorySelector(
    selectedCategory: CustomizeCategory,
    onCategorySelected: (CustomizeCategory) -> Unit
) {
    val categories = CustomizeCategory.entries.toList()

    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(horizontal = 16.dp)
    ) {
        items(categories) { category ->
            AmniFilterChip(
                label = category.simpleName,
                selected = category == selectedCategory,
                onClick = { onCategorySelected(category) }
            )
        }
    }
}

@Composable
private fun ItemCard(
    name: String,
    icon: Int,
    description: String,
    isItemEquipped: Boolean,
    onClick: () -> Unit,
) {
    AmniSectionCard(
        onClick = onClick,
        borderColor = if (isItemEquipped) MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(icon),
                    contentDescription = name,
                    modifier = Modifier.size(34.dp)
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                if (description.isNotBlank()) {
                    Text(
                        text = description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }

            if (isItemEquipped) {
                Spacer(modifier = Modifier.width(8.dp))
                AmniBadge(
                    text = "Active",
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            }
        }
    }
}

@Composable
private fun EquipThemeDialog(
    title: String,
    description: String,
    onDismiss: () -> Unit,
    onEquip: () -> Unit,
    center: @Composable () -> Unit,
    equippedItem: String
) {
    Dialog(onDismissRequest = onDismiss) {
        AmniDialogSurface(modifier = Modifier.padding(8.dp)) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(20.dp))

                center.invoke()

                Spacer(modifier = Modifier.height(14.dp))

                if (description.isNotBlank()) {
                    Text(
                        text = description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(20.dp))
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    AmniSecondaryButton(
                        text = "Cancel",
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f)
                    )
                    AmniPrimaryButton(
                        text = if (equippedItem == title) "Active" else "Equip",
                        enabled = equippedItem != title,
                        onClick = {
                            onEquip()
                            onDismiss()
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun BuyFromStoreBtn(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    text: String,
    description: String
) {
    AmniSectionCard(
        modifier = modifier,
        onClick = onClick,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    contentDescription = text,
                    modifier = Modifier.size(24.dp)
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = text,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        }
    }
}