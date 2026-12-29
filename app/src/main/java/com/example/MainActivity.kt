package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Book
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.CandlestickChart
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.core.PreferencesRepository
import com.example.core.configureAppCheck
import com.example.data.firestore.Cart3rFirestoreRepository
import com.example.ui.components.AuthScreen
import com.example.ui.components.signOutUser
import com.example.ui.screens.AiAnalyzerScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.JournalScreen
import com.example.ui.screens.LiveChartsScreen
import com.example.ui.screens.MarketScannerScreen
import com.example.ui.screens.RiskCalculatorScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SignalsScreen
import com.example.ui.screens.TradePlanScreen
import com.example.ui.theme.Cart3rTheme
import com.example.ui.theme.DeepNavyBg
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.NavyBorder
import com.example.ui.theme.NavySurface
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.AiAnalyzerViewModel
import com.example.ui.viewmodel.MarketViewModel
import com.example.ui.viewmodel.WorkspaceViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

private data class NavDestination(
    val route: String,
    val label: String,
    val icon: ImageVector
)

private val primaryBottomDestinations = listOf(
    NavDestination("dashboard", "Home", Icons.Rounded.Dashboard),
    NavDestination("analyzer", "AI Scan", Icons.Rounded.AutoAwesome),
    NavDestination("charts", "Charts", Icons.Rounded.CandlestickChart),
    NavDestination("scanner", "Scanner", Icons.Rounded.Radar),
    NavDestination("signals", "Signals", Icons.Rounded.TrendingUp)
)

private val allDrawerDestinations = listOf(
    NavDestination("dashboard", "Main Dashboard", Icons.Rounded.Dashboard),
    NavDestination("analyzer", "AI Chart Analyzer", Icons.Rounded.AutoAwesome),
    NavDestination("charts", "Live Trading Charts", Icons.Rounded.CandlestickChart),
    NavDestination("scanner", "Market Scanner", Icons.Rounded.Radar),
    NavDestination("signals", "BUY / SELL Signals", Icons.Rounded.TrendingUp),
    NavDestination("plan", "Complete Trade Plans", Icons.Rounded.Description),
    NavDestination("history", "Analysis History", Icons.Rounded.History),
    NavDestination("journal", "Trading Journal", Icons.Rounded.Book),
    NavDestination("risk", "Risk Calculator", Icons.Rounded.Calculate),
    NavDestination("settings", "Settings & Alerts", Icons.Rounded.Settings)
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Required: Configure App Check with launch intent BEFORE Compose UI, ViewModels, or Firebase calls
        configureAppCheck(this, intent)
        enableEdgeToEdge()

        setContent {
            Cart3rTheme {
                Cart3rAppRoot()
            }
        }
    }
}

@Composable
private fun Cart3rAppRoot() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    if (currentUser == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        val uid = currentUser!!.uid
        val email = currentUser!!.email.orEmpty()
        key(uid) {
            AuthenticatedTerminal(userId = uid, userEmail = email)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedTerminal(userId: String, userEmail: String) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val marketVm: MarketViewModel = viewModel(
        key = "market_$userId",
        factory = viewModelFactory { initializer { MarketViewModel() } }
    )
    val aiVm: AiAnalyzerViewModel = viewModel(
        key = "ai_$userId",
        factory = viewModelFactory { initializer { AiAnalyzerViewModel() } }
    )
    val workspaceVm: WorkspaceViewModel = viewModel(
        key = "workspace_$userId",
        factory = viewModelFactory {
            initializer {
                WorkspaceViewModel(
                    firestoreRepository = Cart3rFirestoreRepository(context),
                    preferencesRepository = PreferencesRepository(context.applicationContext)
                )
            }
        }
    )

    val marketState by marketVm.state.collectAsStateWithLifecycle()
    val aiState by aiVm.state.collectAsStateWithLifecycle()
    val settings by workspaceVm.settings.collectAsStateWithLifecycle()
    val analysesState by workspaceVm.analysesState.collectAsStateWithLifecycle()
    val journalState by workspaceVm.journalState.collectAsStateWithLifecycle()
    val alertsState by workspaceVm.alertsState.collectAsStateWithLifecycle()
    val toast by workspaceVm.toastMessage.collectAsStateWithLifecycle()

    LaunchedEffect(toast) {
        toast?.let {
            snackbarHostState.showSnackbar(it)
            workspaceVm.clearToast()
        }
    }

    LaunchedEffect(settings.useWebSocket) {
        marketVm.setUseWebSocket(settings.useWebSocket)
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: "dashboard"

    fun navigateTo(route: String) {
        if (currentRoute == route) return
        navController.navigate(route) {
            launchSingleTop = true
            restoreState = true
        }
    }

    if (drawerState.isOpen) {
        BackHandler { scope.launch { drawerState.close() } }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = NavySurface,
                modifier = Modifier.width(280.dp)
            ) {
                Text(
                    text = "CART3R.JAILBREAK",
                    style = MaterialTheme.typography.labelSmall,
                    color = ElectricCyan,
                    modifier = Modifier.padding(start = 18.dp, top = 22.dp)
                )
                Text(
                    text = "CART3R AI ANALYZER",
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp)
                )
                HorizontalDivider(color = NavyBorder, modifier = Modifier.padding(vertical = 8.dp))
                allDrawerDestinations.forEach { dest ->
                    NavigationDrawerItem(
                        label = { Text(dest.label) },
                        selected = currentRoute == dest.route,
                        onClick = {
                            scope.launch { drawerState.close() }
                            navigateTo(dest.route)
                        },
                        icon = { Icon(dest.icon, contentDescription = null) },
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
                    )
                }
            }
        }
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize().background(DeepNavyBg)) {
            val isExpanded = maxWidth >= 600.dp

            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = DeepNavyBg,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                topBar = {
                    TopAppBar(
                        title = {
                            Text(
                                text = allDrawerDestinations.firstOrNull { it.route == currentRoute }?.label ?: "CART3R AI",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                        },
                        navigationIcon = {
                            IconButton(
                                onClick = { scope.launch { drawerState.open() } },
                                modifier = Modifier.testTag("open_menu_button")
                            ) {
                                Icon(Icons.Rounded.Menu, contentDescription = "Open navigation menu", tint = ElectricCyan)
                            }
                        },
                        actions = {
                            IconButton(
                                onClick = { navigateTo("settings") },
                                modifier = Modifier.testTag("top_settings_button")
                            ) {
                                Icon(Icons.Rounded.Settings, contentDescription = "Settings", tint = TextSecondary)
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(containerColor = NavySurface)
                    )
                },
                bottomBar = {
                    if (!isExpanded) {
                        NavigationBar(containerColor = NavySurface) {
                            primaryBottomDestinations.forEach { dest ->
                                val selected = currentRoute == dest.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateTo(dest.route) },
                                    icon = { Icon(dest.icon, contentDescription = dest.label) },
                                    label = { Text(dest.label, style = MaterialTheme.typography.labelSmall) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = ElectricCyan,
                                        selectedTextColor = ElectricCyan,
                                        indicatorColor = ElectricCyan.copy(alpha = 0.14f),
                                        unselectedIconColor = TextSecondary,
                                        unselectedTextColor = TextSecondary
                                    ),
                                    modifier = Modifier.testTag("nav_${dest.route}")
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                    if (isExpanded) {
                        NavigationRail(
                            containerColor = NavySurface,
                            modifier = Modifier.fillMaxHeight()
                        ) {
                            allDrawerDestinations.take(7).forEach { dest ->
                                NavigationRailItem(
                                    selected = currentRoute == dest.route,
                                    onClick = { navigateTo(dest.route) },
                                    icon = { Icon(dest.icon, contentDescription = dest.label) },
                                    label = { Text(dest.label.substringBefore(" ")) }
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        NavHost(
                            navController = navController,
                            startDestination = "dashboard"
                        ) {
                            composable("dashboard") {
                                DashboardScreen(
                                    marketState = marketState,
                                    analysesState = analysesState,
                                    onRefresh = {
                                        marketVm.refreshChart()
                                        marketVm.refreshPulse()
                                    },
                                    onNavigateTo = ::navigateTo,
                                    onOpenActivePlan = {
                                        marketState.activePlan?.let { marketVm.selectTradePlan(it) }
                                        navigateTo("plan")
                                    }
                                )
                            }
                            composable("analyzer") {
                                AiAnalyzerScreen(
                                    aiState = aiState,
                                    marketState = marketState,
                                    onImagePicked = aiVm::onImageSelected,
                                    onClearImage = aiVm::clearSelection,
                                    onSymbolHintChange = aiVm::updateSymbolHint,
                                    onTimeframeHintChange = aiVm::updateTimeframeHint,
                                    onNotesChange = aiVm::updateNotes,
                                    onRunScreenshotAnalysis = aiVm::analyzeScreenshot,
                                    onRunLiveBriefing = aiVm::synthesizeLivePlan,
                                    onSavePlan = workspaceVm::saveAnalysis,
                                    onOpenFullTradePlan = { plan ->
                                        marketVm.selectTradePlan(plan)
                                        navigateTo("plan")
                                    }
                                )
                            }
                            composable("charts") {
                                LiveChartsScreen(
                                    state = marketState,
                                    onExchangeSelected = marketVm::setExchange,
                                    onSymbolSelected = marketVm::setSymbol,
                                    onTimeframeSelected = marketVm::setTimeframe,
                                    onToggleOverlay = marketVm::toggleOverlay,
                                    onRefresh = marketVm::refreshChart,
                                    onSavePlan = workspaceVm::saveAnalysis,
                                    onOpenTradePlan = { plan ->
                                        marketVm.selectTradePlan(plan)
                                        navigateTo("plan")
                                    }
                                )
                            }
                            composable("scanner") {
                                MarketScannerScreen(
                                    state = marketState,
                                    onRunScan = marketVm::runScanner,
                                    onOpenPair = { row ->
                                        marketVm.openChartFor(row.exchange, row.symbol, row.timeframe)
                                        marketVm.selectTradePlan(row.tradePlan)
                                        navigateTo("charts")
                                    },
                                    onPinAlert = workspaceVm::saveAlert
                                )
                            }
                            composable("signals") {
                                SignalsScreen(
                                    state = marketState,
                                    onOpenPlan = { plan ->
                                        marketVm.selectTradePlan(plan)
                                        navigateTo("plan")
                                    }
                                )
                            }
                            composable("plan") {
                                TradePlanScreen(
                                    plan = marketState.selectedTradePlan ?: marketState.activePlan,
                                    onSaveToHistory = workspaceVm::saveAnalysis,
                                    onLogToJournal = { entry ->
                                        workspaceVm.saveJournalEntry(entry)
                                        navigateTo("journal")
                                    },
                                    onOpenRiskCalc = { navigateTo("risk") }
                                )
                            }
                            composable("history") {
                                HistoryScreen(
                                    analysesState = analysesState,
                                    onDeleteAnalysis = workspaceVm::deleteAnalysis
                                )
                            }
                            composable("journal") {
                                JournalScreen(
                                    journalState = journalState,
                                    onAddEntry = workspaceVm::saveJournalEntry,
                                    onUpdateOutcome = workspaceVm::updateJournalOutcome,
                                    onDeleteEntry = workspaceVm::deleteJournalEntry
                                )
                            }
                            composable("risk") {
                                RiskCalculatorScreen(
                                    settings = settings,
                                    activePlan = marketState.selectedTradePlan ?: marketState.activePlan
                                )
                            }
                            composable("settings") {
                                SettingsScreen(
                                    userEmail = userEmail,
                                    settings = settings,
                                    alertsState = alertsState,
                                    onExchangeChange = {
                                        workspaceVm.updateDefaultExchange(it)
                                        marketVm.setExchange(it)
                                    },
                                    onTimeframeChange = {
                                        workspaceVm.updateDefaultTimeframe(it)
                                        marketVm.setTimeframe(it)
                                    },
                                    onBalanceChange = workspaceVm::updateAccountBalance,
                                    onRiskChange = workspaceVm::updateRiskPercent,
                                    onWebSocketChange = workspaceVm::updateUseWebSocket,
                                    onToggleAlert = workspaceVm::toggleAlert,
                                    onDeleteAlert = workspaceVm::deleteAlert,
                                    onSignOut = {
                                        signOutUser(credentialManager, scope)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
