package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.MusicOff
import androidx.compose.material.icons.rounded.PlaylistAddCheck
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Summarize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.PermanentDrawerSheet
import androidx.compose.material3.PermanentNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.audio.OfficeAudioManager
import com.example.auth.signOutUser
import com.example.data.AppPreferences
import com.example.data.NavSection
import com.example.data.UiState
import com.example.ui.components.StatusBadge
import com.example.ui.screens.CustomersScreen
import com.example.ui.screens.DailyClosingScreen
import com.example.ui.screens.DailyRecordsScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.ExpensesScreen
import com.example.ui.screens.InventoryScreen
import com.example.ui.screens.ProfitLossScreen
import com.example.ui.screens.PurchasingScreen
import com.example.ui.screens.SalesOrdersScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.ThingsToPurchaseScreen
import com.example.ui.theme.Cyan400
import com.example.ui.theme.ExpenseRose
import com.example.ui.theme.Navy800
import com.example.ui.theme.Navy900
import com.example.ui.theme.Navy950
import com.example.ui.theme.Purple500
import com.example.ui.theme.WarningAmber
import com.example.viewmodel.AppViewModel
import com.example.viewmodel.OfficeSnapshot
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppShell(
    viewModel: AppViewModel,
    prefs: AppPreferences,
    audioManager: OfficeAudioManager,
    onToggleDarkMode: (Boolean) -> Unit,
    onToggleBgMusic: (Boolean) -> Unit,
    onToggleClickSfx: (Boolean) -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var currentSection by rememberSaveable { mutableStateOf(NavSection.DASHBOARD) }
    val drawerState = rememberDrawerState(DrawerValue.Closed)

    LaunchedEffect(viewModel) {
        viewModel.events.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    // Back handler returns from secondary modules to Dashboard
    BackHandler(enabled = currentSection != NavSection.DASHBOARD) {
        audioManager.playClick()
        currentSection = NavSection.DASHBOARD
    }

    val snapshotOrNull = (uiState as? UiState.Success)?.data
    val alertCount = snapshotOrNull?.totalAlertsCount ?: 0
    val purchaseNeedCount = snapshotOrNull?.activePurchaseRequests?.size ?: 0

    fun navigateTo(section: NavSection) {
        audioManager.playClick()
        currentSection = section
        scope.launch { drawerState.close() }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isExpanded = maxWidth >= 840.dp

        val mainScaffold: @Composable () -> Unit = {
            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                topBar = {
                    TopAppBar(
                        modifier = Modifier.statusBarsPadding(),
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        ),
                        navigationIcon = {
                            if (!isExpanded) {
                                IconButton(
                                    onClick = {
                                        audioManager.playClick()
                                        scope.launch { drawerState.open() }
                                    },
                                    modifier = Modifier.testTag("open_sidebar_button")
                                ) {
                                    Icon(Icons.Rounded.Menu, contentDescription = "Open menu")
                                }
                            }
                        },
                        title = {
                            Column {
                                Text(
                                    text = currentSection.title,
                                    style = MaterialTheme.typography.titleLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "MASTER ADVERTISERS & PRINTERS",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.tertiary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        },
                        actions = {
                            IconButton(
                                onClick = {
                                    audioManager.playClick()
                                    onToggleBgMusic(!prefs.bgMusicEnabled)
                                },
                                modifier = Modifier.testTag("topbar_music_toggle")
                            ) {
                                Icon(
                                    imageVector = if (prefs.bgMusicEnabled) Icons.Rounded.MusicNote else Icons.Rounded.MusicOff,
                                    contentDescription = if (prefs.bgMusicEnabled) "Turn background music off" else "Turn background music on",
                                    tint = if (prefs.bgMusicEnabled) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = {
                                    audioManager.playClick()
                                    onToggleDarkMode(!prefs.darkMode)
                                },
                                modifier = Modifier.testTag("topbar_theme_toggle")
                            ) {
                                Icon(
                                    imageVector = if (prefs.darkMode) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                                    contentDescription = if (prefs.darkMode) "Switch to Light Mode" else "Switch to Dark Mode"
                                )
                            }
                        }
                    )
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                        .padding(innerPadding)
                        .navigationBarsPadding()
                ) {
                    when (val state = uiState) {
                        is UiState.Loading -> {
                            Column(
                                modifier = Modifier.align(Alignment.Center),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CircularProgressIndicator(color = MaterialTheme.colorScheme.tertiary)
                                Text(
                                    "Syncing office workspace…",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        is UiState.Error -> {
                            Column(
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Rounded.ErrorOutline, contentDescription = "Error", tint = ExpenseRose, modifier = Modifier.size(48.dp))
                                Text("Could not load office data", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    state.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        is UiState.Success -> {
                            val snap: OfficeSnapshot = state.data
                            Crossfade(
                                targetState = currentSection,
                                animationSpec = tween(220),
                                label = "sectionTransition"
                            ) { section ->
                                when (section) {
                                    NavSection.DASHBOARD -> DashboardScreen(
                                        snapshot = snap,
                                        onNavigate = ::navigateTo
                                    )
                                    NavSection.DAILY_RECORDS -> DailyRecordsScreen(
                                        snapshot = snap,
                                        onSaveOrder = { audioManager.playClick(); viewModel.saveOrder(it) },
                                        onDeleteOrder = { audioManager.playClick(); viewModel.deleteOrder(it) },
                                        onMessage = { viewModel.emitMessage(it) }
                                    )
                                    NavSection.SALES_ORDERS -> SalesOrdersScreen(
                                        snapshot = snap,
                                        onSaveOrder = { audioManager.playClick(); viewModel.saveOrder(it) },
                                        onDeleteOrder = { audioManager.playClick(); viewModel.deleteOrder(it) }
                                    )
                                    NavSection.OFFICE_EXPENSES -> ExpensesScreen(
                                        snapshot = snap,
                                        onSaveExpense = { audioManager.playClick(); viewModel.saveExpense(it) },
                                        onDeleteExpense = { audioManager.playClick(); viewModel.deleteExpense(it) }
                                    )
                                    NavSection.PURCHASING -> PurchasingScreen(
                                        snapshot = snap,
                                        onSavePurchase = { rec, sync, inv ->
                                            audioManager.playClick()
                                            viewModel.savePurchase(rec, sync, inv)
                                        },
                                        onDeletePurchase = { audioManager.playClick(); viewModel.deletePurchase(it) }
                                    )
                                    NavSection.INVENTORY -> InventoryScreen(
                                        snapshot = snap,
                                        onSaveItem = { audioManager.playClick(); viewModel.saveInventoryItem(it) },
                                        onAdjustStock = { id, stock ->
                                            audioManager.playClick()
                                            viewModel.adjustStock(id, stock)
                                        },
                                        onDeleteItem = { audioManager.playClick(); viewModel.deleteInventoryItem(it) },
                                        onSendToPurchaseList = { req ->
                                            audioManager.playClick()
                                            viewModel.savePurchaseRequest(req)
                                        }
                                    )
                                    NavSection.THINGS_TO_PURCHASE -> ThingsToPurchaseScreen(
                                        snapshot = snap,
                                        onSaveRequest = { audioManager.playClick(); viewModel.savePurchaseRequest(it) },
                                        onMarkPurchased = { req, inv, price ->
                                            audioManager.playClick()
                                            viewModel.markRequestPurchased(req, inv, price)
                                        },
                                        onDeleteRequest = { audioManager.playClick(); viewModel.deletePurchaseRequest(it) }
                                    )
                                    NavSection.CUSTOMERS -> CustomersScreen(
                                        snapshot = snap,
                                        onSaveCustomer = { audioManager.playClick(); viewModel.saveCustomer(it) },
                                        onDeleteCustomer = { audioManager.playClick(); viewModel.deleteCustomer(it) }
                                    )
                                    NavSection.PROFIT_LOSS -> ProfitLossScreen(snapshot = snap)
                                    NavSection.DAILY_CLOSING -> DailyClosingScreen(
                                        snapshot = snap,
                                        onSaveClosing = { audioManager.playClick(); viewModel.saveDailyClosing(it) },
                                        onDeleteClosing = { audioManager.playClick(); viewModel.deleteDailyClosing(it) }
                                    )
                                    NavSection.SETTINGS -> SettingsScreen(
                                        snapshot = snap,
                                        prefs = prefs,
                                        onSaveSettings = { audioManager.playClick(); viewModel.saveSettings(it) },
                                        onToggleDarkMode = { audioManager.playClick(); onToggleDarkMode(it) },
                                        onToggleBgMusic = { audioManager.playClick(); onToggleBgMusic(it) },
                                        onToggleClickSfx = { audioManager.playClick(); onToggleClickSfx(it) },
                                        onBuildBackupJson = { viewModel.buildBackupJson(snap) },
                                        onRestoreBackupJson = { viewModel.restoreBackupJson(it) },
                                        onSignOut = {
                                            audioManager.setMusicEnabled(false)
                                            signOutUser(credentialManager, scope)
                                        },
                                        onMessage = { viewModel.emitMessage(it) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (isExpanded) {
            PermanentNavigationDrawer(
                drawerContent = {
                    PermanentDrawerSheet(
                        modifier = Modifier.width(276.dp),
                        drawerContainerColor = Navy950
                    ) {
                        SidebarContent(
                            currentSection = currentSection,
                            alertCount = alertCount,
                            purchaseNeedCount = purchaseNeedCount,
                            onSelect = ::navigateTo
                        )
                    }
                },
                content = mainScaffold
            )
        } else {
            ModalNavigationDrawer(
                drawerState = drawerState,
                drawerContent = {
                    ModalDrawerSheet(
                        modifier = Modifier.width(292.dp),
                        drawerContainerColor = Navy950
                    ) {
                        SidebarContent(
                            currentSection = currentSection,
                            alertCount = alertCount,
                            purchaseNeedCount = purchaseNeedCount,
                            onSelect = ::navigateTo
                        )
                    }
                },
                content = mainScaffold
            )
        }
    }
}

@Composable
private fun SidebarContent(
    currentSection: NavSection,
    alertCount: Int,
    purchaseNeedCount: Int,
    onSelect: (NavSection) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxHeight()
            .background(
                Brush.verticalGradient(listOf(Navy900, Navy950))
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        // Brand Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.brand_logo),
                contentDescription = "Master Advertiser & Printers logo",
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(12.dp)),
                contentScale = androidx.compose.ui.layout.ContentScale.Crop
            )
            Column {
                Text(
                    "MASTER PRINTERS",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                    maxLines = 1
                )
                Text(
                    "Advertisers & Office OS",
                    style = MaterialTheme.typography.labelSmall,
                    color = Cyan400
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        NavSection.entries.forEach { section ->
            val selected = currentSection == section
            val badge = when (section) {
                NavSection.INVENTORY -> alertCount.takeIf { it > 0 }?.let { it.toString() to ExpenseRose }
                NavSection.THINGS_TO_PURCHASE -> purchaseNeedCount.takeIf { it > 0 }?.let { it.toString() to WarningAmber }
                else -> null
            }

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onSelect(section) }
                    .testTag("nav_${section.name.lowercase()}"),
                shape = RoundedCornerShape(14.dp),
                color = if (selected) Navy800 else Color.Transparent
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            if (selected) Brush.horizontalGradient(
                                listOf(Cyan400.copy(alpha = 0.22f), Purple500.copy(alpha = 0.20f))
                            ) else Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
                        )
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (selected) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(Cyan400)
                        )
                    }
                    Icon(
                        imageVector = section.navIcon(),
                        contentDescription = section.title,
                        tint = if (selected) Cyan400 else Color.White.copy(alpha = 0.72f),
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = section.title,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (selected) Color.White else Color.White.copy(alpha = 0.78f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (badge != null) {
                        StatusBadge(label = badge.first, color = badge.second)
                    }
                }
            }
        }
    }
}

private fun NavSection.navIcon(): ImageVector = when (this) {
    NavSection.DASHBOARD -> Icons.Rounded.Dashboard
    NavSection.DAILY_RECORDS -> Icons.Rounded.EditNote
    NavSection.SALES_ORDERS -> Icons.Rounded.ShoppingBag
    NavSection.OFFICE_EXPENSES -> Icons.Rounded.ReceiptLong
    NavSection.PURCHASING -> Icons.Rounded.LocalShipping
    NavSection.INVENTORY -> Icons.Rounded.Inventory2
    NavSection.THINGS_TO_PURCHASE -> Icons.Rounded.PlaylistAddCheck
    NavSection.CUSTOMERS -> Icons.Rounded.Groups
    NavSection.PROFIT_LOSS -> Icons.Rounded.Assessment
    NavSection.DAILY_CLOSING -> Icons.Rounded.Summarize
    NavSection.SETTINGS -> Icons.Rounded.Settings
}
