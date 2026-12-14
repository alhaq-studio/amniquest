package com.alhaq.amniquest.app.screens.game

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
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.IconButton
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavController
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import com.alhaq.amniquest.HOME_WIDGET_PRICE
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
import com.alhaq.amniquest.app.screens.components.TopBarActions
import com.alhaq.amniquest.app.theme.customThemes.BaseTheme
import com.alhaq.amniquest.homeWidgets
import com.alhaq.amniquest.themes
import com.alhaq.amniquest.backed.repositories.UserRepository
import com.alhaq.amniquest.core.core.utils.toHex
import com.alhaq.amniquest.data.game.InventoryItem
import com.alhaq.amniquest.data.game.StoreCategory
import javax.inject.Inject

import android.app.Activity
import androidx.compose.material3.OutlinedTextField
import com.alhaq.amniquest.billing.BillingManager
import com.alhaq.amniquest.billing.BillingProducts
import com.alhaq.amniquest.app.theme.backgrounds.CUSTOM_WALLPAPER_NAME
import com.alhaq.amniquest.app.theme.backgrounds.CUSTOM_WALLPAPER_PRICE
import com.alhaq.amniquest.app.theme.backgrounds.HomeBackgroundRenderer
import com.alhaq.amniquest.app.theme.backgrounds.WALLPAPER_PRICE
import com.alhaq.amniquest.app.theme.backgrounds.availableBackgrounds

@HiltViewModel
class StoreViewModel @Inject constructor(
    private val userRepository: UserRepository,
    private val billingManager: BillingManager
): ViewModel() {
    var coins = userRepository.coinsState
    val isSupporter = billingManager.isSupporter
    val supporterTier = billingManager.supporterTier
    val entitlementState = billingManager.entitlementState
    val supportsExternalStripeManagement: Boolean get() = billingManager.supportsExternalStripeManagement

    fun purchaseSupporter(activity: Activity, productId: String, onComplete: (Boolean, String?) -> Unit) {
        billingManager.launchBillingFlow(activity, productId, onComplete)
    }

    fun activateLicense(licenseKey: String, onComplete: (Boolean, String?) -> Unit) {
        billingManager.activateOfflineLicense(licenseKey, onComplete)
    }

    fun refreshEntitlements() {
        billingManager.refreshPurchases()
    }

    fun openSubscriptionManagement(activity: Activity, onComplete: (Boolean, String?) -> Unit) {
        viewModelScope.launch {
            val res = billingManager.openSubscriptionManagement(activity)
            res.onSuccess {
                onComplete(true, null)
            }.onFailure { err ->
                onComplete(false, err.message ?: "Unable to open subscription management.")
            }
        }
    }

    var selectedStoreCategory by mutableStateOf<StoreCategory>(StoreCategory.TOOLS)
        private set

    private val _items = InventoryItem.entries

    val items: List<InventoryItem>
        get() = _items.toList()


    var themeList  by mutableStateOf( themes.keys.toList().filter { !userRepository.userInfo.customization_info.purchasedThemes.contains(it) })
        private set

    var homeWidgetList by mutableStateOf(homeWidgets.toList().filter { !userRepository.userInfo.customization_info.purchasedWidgets.contains(it.first) })

    var backgroundList by mutableStateOf((availableBackgrounds + listOf(CUSTOM_WALLPAPER_NAME)).filter { !userRepository.userInfo.customization_info.purchasedBackgrounds.contains(it) })

    init {
        viewModelScope.launch {
            userRepository.customizationInfoState.collect { info ->
                themeList = themes.keys.toList().filter { !info.purchasedThemes.contains(it) }
                homeWidgetList = homeWidgets.toList().filter { !info.purchasedWidgets.contains(it.first) }
                backgroundList = (availableBackgrounds + listOf(CUSTOM_WALLPAPER_NAME)).filter { !info.purchasedBackgrounds.contains(it) }
            }
        }
    }

    fun hasEnoughCoins(price:Int): Boolean {
        val userCoins = userRepository.userInfo.coins
        return userCoins >= price
    }
    fun hasEnoughCoinsToPurchaseItem(item: InventoryItem): Boolean {
        return hasEnoughCoins(item.price)
    }

    fun hasEnoughCoinsToPurchaseItem(item: BaseTheme): Boolean {
        return hasEnoughCoins(item.price)
    }

    fun getItemInventoryCount(item: InventoryItem): Int{
        return userRepository.getInventoryItemCount(item)
    }

    fun getItemsByCategory(storeCategory: StoreCategory): List<InventoryItem> {
        return items.filter { it.storeCategory == storeCategory }
    }

    fun selectCategory(storeCategory: StoreCategory) {
        selectedStoreCategory = storeCategory
    }

    fun makeItemPurchase(item: InventoryItem): Boolean {
        var itemMap = hashMapOf<InventoryItem, Int>()
        itemMap.put(item,1)

        userRepository.addItemsToInventory(itemMap)
        userRepository.useCoins(item.price)
        return true
    }

    fun purchaseTheme(item: BaseTheme){
        userRepository.userInfo.customization_info.purchasedThemes.add(item.name)
        userRepository.useCoins(item.price)
        userRepository.saveUserInfo()
        themeList = themeList.filter{ it != item.name}
    }

    fun purchaseWidget(item: String){
        userRepository.userInfo.customization_info.purchasedWidgets.add(item)
        userRepository.useCoins(HOME_WIDGET_PRICE)
        userRepository.saveUserInfo()
        homeWidgetList = homeWidgetList.filter { item != it.first }
    }

    fun purchaseBackground(item: String){
        val price = if (item == CUSTOM_WALLPAPER_NAME) CUSTOM_WALLPAPER_PRICE else WALLPAPER_PRICE
        userRepository.userInfo.customization_info.purchasedBackgrounds.add(item)
        if (item == CUSTOM_WALLPAPER_NAME) {
            userRepository.userInfo.customization_info.hasUnlockedCustomWallpaper = true
        }
        userRepository.useCoins(price)
        userRepository.saveUserInfo()
        backgroundList = backgroundList.filter { item != it }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StoreScreen(
    navController: NavController,
    viewModel: StoreViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    var selectedInventoryItem by remember { mutableStateOf<InventoryItem?>(null) }
    var selectedWidgetItem by remember { mutableStateOf<Pair<String, @Composable (Modifier)-> Unit>?>(null) }
    var selectedThemeItem by remember { mutableStateOf<BaseTheme?>(null) }
    var selectedBackgroundItem by remember { mutableStateOf<String?>(null) }
    var showSuccessMessage by remember { mutableStateOf<Triple<String, String, ()-> Unit>?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }
    val isSupporter by viewModel.isSupporter.collectAsState()
    val supporterTier by viewModel.supporterTier.collectAsState()
    val entitlementState by viewModel.entitlementState.collectAsState()
    var showLicenseDialog by remember { mutableStateOf(false) }
    var licenseInputText by remember { mutableStateOf("") }
    val coins by viewModel.coins.collectAsState()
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
                title = "Store",
                onBack = { navController.navigateUp() },
                actions = {
                    TopBarActions(coins, 0, true, false)
                }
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
                selectedStoreCategory = viewModel.selectedStoreCategory,
                onCategorySelected = { viewModel.selectCategory(it) }
            )

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    AmniSectionCard {
                        Text(
                            text = "Open Source & Privacy First",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "100% offline and zero data tracking. Your purchases directly fund active open-source development and handmade art creations.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 18.sp
                        )
                    }
                }

                item {
                    val hasCloudAccess = entitlementState.hasCloudAccess
                    AmniSectionCard(
                        containerColor = if (hasCloudAccess) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                            else MaterialTheme.colorScheme.surfaceContainer,
                        borderColor = if (hasCloudAccess) MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
                            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (hasCloudAccess) {
                                    "AmniQuest Cloud & Community: Active"
                                } else {
                                    "AmniQuest Cloud & Community"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (hasCloudAccess) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                            if (hasCloudAccess) {
                                val badgeLabel = (entitlementState.interval ?: entitlementState.source).uppercase()
                                AmniBadge(
                                    text = badgeLabel,
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                )
                            }
                        }
                        val statusDescription = if (hasCloudAccess) {
                            buildString {
                                append("Cloud Backup Sync and Community Hub accountability circles are unlocked for your account.")
                                if (entitlementState.cancelAtPeriodEnd) {
                                    append(" Cancels at period end.")
                                }
                                entitlementState.currentPeriodEnd?.take(10)?.takeIf { it.isNotBlank() }?.let { endDate ->
                                    append(" Current period ends ")
                                    append(endDate)
                                    append(".")
                                }
                            }
                        } else {
                            "Core launcher, blocker, local quests, on-device AI, and local backups are free forever. Subscribe to unlock Cloud Sync and Community Hub across devices (recurring monthly or yearly)."
                        }
                        Text(
                            text = statusDescription,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 18.sp
                        )
                        entitlementState.errorMessage?.takeIf { it.isNotBlank() }?.let { err ->
                            Text(
                                text = err,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        if (hasCloudAccess) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (viewModel.supportsExternalStripeManagement || entitlementState.source == "google_play") {
                                    AmniSecondaryButton(
                                        text = "Manage Subscription",
                                        onClick = {
                                            (context as? Activity)?.let { act ->
                                                viewModel.openSubscriptionManagement(act) { ok, msg ->
                                                    if (!ok && msg != null) {
                                                        showSuccessMessage = Triple(msg, "OK") {}
                                                    }
                                                }
                                            }
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                AmniSecondaryButton(
                                    text = if (entitlementState.isLoading) "Refreshing..." else "Refresh License Status",
                                    enabled = !entitlementState.isLoading,
                                    onClick = {
                                        viewModel.refreshEntitlements()
                                        showSuccessMessage = Triple("Refreshing subscription status...", "OK") {}
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                AmniPrimaryButton(
                                    text = "Monthly ($2.99)",
                                    onClick = {
                                        (context as? Activity)?.let { act ->
                                            viewModel.purchaseSupporter(act, BillingProducts.PLAY_MONTHLY_ID) { _, msg ->
                                                if (msg != null) {
                                                    showSuccessMessage = Triple(msg, "OK") {}
                                                }
                                            }
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                                AmniSecondaryButton(
                                    text = "Yearly ($24.99)",
                                    onClick = {
                                        (context as? Activity)?.let { act ->
                                            viewModel.purchaseSupporter(act, BillingProducts.PLAY_YEARLY_ID) { _, msg ->
                                                if (msg != null) {
                                                    showSuccessMessage = Triple(msg, "OK") {}
                                                }
                                            }
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (viewModel.supportsExternalStripeManagement) {
                                AmniSecondaryButton(
                                    text = "Activate Offline License Key",
                                    onClick = { showLicenseDialog = true },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            AmniSecondaryButton(
                                text = if (entitlementState.isLoading) "Refreshing..." else "Refresh License Status",
                                enabled = !entitlementState.isLoading,
                                onClick = {
                                    viewModel.refreshEntitlements()
                                    showSuccessMessage = Triple("Checking account entitlements...", "OK") {}
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                when(viewModel.selectedStoreCategory){
                    StoreCategory.THEMES -> {
                        items(viewModel.themeList) { i ->
                            themes[i]?.let {
                                StoreItemCard(
                                    onClick = { selectedThemeItem = themes[i]!! },
                                    title = it.name,
                                    description = it.description,
                                    icon = R.drawable.ic_customize,
                                    price = it.price,
                                )
                            }
                        }
                    }
                    StoreCategory.HOME_WIDGET -> {
                        items(viewModel.homeWidgetList) { i ->
                            StoreItemCard(
                                onClick = { selectedWidgetItem = i },
                                title = i.first,
                                description = "",
                                icon = R.drawable.ic_customize,
                                price = HOME_WIDGET_PRICE,
                            )
                        }
                    }
                    StoreCategory.WALLPAPERS -> {
                        items(viewModel.backgroundList) { bgName ->
                            val price = if (bgName == CUSTOM_WALLPAPER_NAME) CUSTOM_WALLPAPER_PRICE else WALLPAPER_PRICE
                            StoreItemCard(
                                onClick = { selectedBackgroundItem = bgName },
                                title = bgName,
                                description = if (bgName == CUSTOM_WALLPAPER_NAME) "Unlock custom photo wallpaper picker from gallery" else "Handcrafted Wallpaper Art",
                                icon = R.drawable.ic_customize,
                                price = price,
                            )
                        }
                    }

                    else -> {
                        items(viewModel.getItemsByCategory(viewModel.selectedStoreCategory)) { item ->
                            StoreItemCard(
                                onClick = { selectedInventoryItem = item },
                                title = item.simpleName,
                                description = item.description,
                                icon = item.icon,
                                price = item.price,
                            )
                        }
                    }
                }
            }


            // Purchase dialog
            selectedInventoryItem?.let { item ->
                PurchaseDialog(
                    hasEnoughCoins = viewModel.hasEnoughCoinsToPurchaseItem(item),
                    userCoins = coins,
                    inventoryCount = viewModel.getItemInventoryCount(selectedInventoryItem!!),
                    onDismiss = { selectedInventoryItem = null },
                    onPurchase = {
                        if (viewModel.makeItemPurchase(item)) {
                            showSuccessMessage =
                                Triple("Successfully purchased ${item.simpleName}!", "Inventory", {
                                    navController.navigate(RootRoute.UserInfo.route)
                                })
                        }
                    },
                    title = item.simpleName,
                    description = item.description,
                    price = item.price,
                    center = {
                        Box(
                            modifier = Modifier
                                .size(96.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                painter = painterResource(item.icon),
                                contentDescription = item.simpleName
                            )
                        }

                    }
                )
            }

            selectedWidgetItem?.let {
                PurchaseDialog(
                    hasEnoughCoins = viewModel.hasEnoughCoins(HOME_WIDGET_PRICE),
                    userCoins = coins,
                    onDismiss = { selectedWidgetItem = null },
                    onPurchase = {
                        viewModel.purchaseWidget(it.first)
                        showSuccessMessage =
                            Triple("Successfully purchased ${it.first}!", "Customize", {
                                navController.navigate(RootRoute.Customize.route)
                            })
                    },
                    center = {
                        it.second.invoke(Modifier.size(200.dp))
                    },
                    title = it.first,
                    description = "Displays right above your quest list on home screen",
                    price = HOME_WIDGET_PRICE,

                    inventoryCount = 0
                )
            }
            selectedThemeItem?.let {item ->
                PurchaseDialog(
                    hasEnoughCoins = viewModel.hasEnoughCoinsToPurchaseItem(item),
                    userCoins = coins,
                    onDismiss = { selectedThemeItem = null },
                    onPurchase = {
                        viewModel.purchaseTheme(item)
                        showSuccessMessage =
                            Triple("Successfully purchased ${item.name}!", "Customize", {
                                navController.navigate(RootRoute.Customize.route)
                            })
                    },
                    center = {
                        AmniSecondaryButton(
                            text = "Preview",
                            onClick = {
                                selectedThemeItem = null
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
                                    selectedThemeItem = null
                                    navController.navigate("${RootRoute.DocViewer.route}${item.docLink!!.toHex()}")
                                }
                            )
                        }
                    },
                    title = item.name,
                    description = item.description,
                    price = item.price,

                    inventoryCount = 0
                )
            }

            selectedBackgroundItem?.let { bgName ->
                val price = if (bgName == CUSTOM_WALLPAPER_NAME) CUSTOM_WALLPAPER_PRICE else WALLPAPER_PRICE
                PurchaseDialog(
                    hasEnoughCoins = viewModel.hasEnoughCoins(price),
                    userCoins = coins,
                    onDismiss = { selectedBackgroundItem = null },
                    onPurchase = {
                        viewModel.purchaseBackground(bgName)
                        showSuccessMessage =
                            Triple("Successfully purchased $bgName!", "Customize", {
                                navController.navigate(RootRoute.Customize.route)
                            })
                        selectedBackgroundItem = null
                    },
                    center = {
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
                                dim = 0.2f
                            )
                        }
                    },
                    title = bgName,
                    description = if (bgName == CUSTOM_WALLPAPER_NAME) "Unlock the ability to select any photo from your gallery as your wallpaper with full zoom, pan, and contrast controls." else "Unlock the $bgName handcrafted wallpaper for your home screen.",
                    price = price,
                    inventoryCount = 0
                )
            }

            if (showLicenseDialog) {
                Dialog(onDismissRequest = { showLicenseDialog = false }) {
                    AmniDialogSurface(
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Text(
                            text = "Activate Offline License",
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "Enter your cryptographic ECDSA license key (received via email or supporter pass) to activate completely offline.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall
                        )
                        OutlinedTextField(
                            value = licenseInputText,
                            onValueChange = { licenseInputText = it },
                            placeholder = { Text("Paste license key...") },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            singleLine = false,
                            maxLines = 4
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            AmniSecondaryButton(
                                text = "Cancel",
                                onClick = { showLicenseDialog = false },
                                modifier = Modifier.weight(1f)
                            )
                            AmniPrimaryButton(
                                text = "Activate",
                                onClick = {
                                    viewModel.activateLicense(licenseInputText) { success, msg ->
                                        if (msg != null) {
                                            showSuccessMessage = Triple(msg, "OK") {}
                                        }
                                        if (success) {
                                            showLicenseDialog = false
                                        }
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

        }
    }
}

@Composable
private fun CategorySelector(
    selectedStoreCategory: StoreCategory,
    onCategorySelected: (StoreCategory) -> Unit
) {
    val categories = StoreCategory.entries.toList()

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
                selected = category == selectedStoreCategory,
                onClick = { onCategorySelected(category) }
            )
        }
    }
}

@Composable
private fun StoreItemCard(
    title: String,
    description: String,
    icon: Int,
    price: Int,
    onClick: () -> Unit,
) {
    AmniSectionCard(onClick = onClick) {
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
                    contentDescription = title,
                    modifier = Modifier.size(36.dp)
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = title,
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

            Spacer(modifier = Modifier.width(10.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .background(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(10.dp)
                    )
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Image(
                    painter = painterResource(R.drawable.ic_coin),
                    contentDescription = "Coins",
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "$price",
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

@Composable
private fun PurchaseDialog(
    title: String,
    description: String,
    price: Int,
    center: @Composable () -> Unit,
    hasEnoughCoins: Boolean,
    inventoryCount: Int,
    userCoins: Int,
    onDismiss: () -> Unit,
    onPurchase: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        AmniDialogSurface(
            modifier = Modifier.padding(8.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Purchase $title?",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(20.dp))

                center()

                Spacer(modifier = Modifier.height(14.dp))

                if (description.isNotBlank()) {
                    Text(
                        text = description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                }

                Row(
                    modifier = Modifier
                        .background(
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = RoundedCornerShape(12.dp)
                        )
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Image(
                        painter = painterResource(R.drawable.ic_coin),
                        contentDescription = "Coins",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "$price",
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(modifier = Modifier.width(16.dp))

                    Icon(
                        painter = painterResource(R.drawable.baseline_inventory_24),
                        contentDescription = "Inventory",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "$inventoryCount",
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium
                    )
                }

                if (!hasEnoughCoins) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "You need ${price - userCoins} more coins.",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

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
                        text = "Purchase",
                        enabled = hasEnoughCoins,
                        onClick = {
                            onPurchase()
                            onDismiss()
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}
