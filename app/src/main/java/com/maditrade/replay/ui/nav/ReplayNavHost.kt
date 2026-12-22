package com.maditrade.replay.ui.nav

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.maditrade.replay.ui.ReplayViewModel
import com.maditrade.replay.ui.components.HonestyDisclaimerDialog
import com.maditrade.replay.ui.screens.HistoryScreen
import com.maditrade.replay.ui.screens.HomeScreen
import com.maditrade.replay.ui.screens.ReplayScreen
import com.maditrade.replay.ui.screens.SettingsScreen
import com.maditrade.replay.ui.screens.StatsScreen
import com.maditrade.replay.ui.screens.SymbolPickerDialog
import com.maditrade.replay.ui.theme.AmberDim
import com.maditrade.replay.ui.theme.AmberPrimary
import com.maditrade.replay.ui.theme.BgObsidian
import com.maditrade.replay.ui.theme.BgSurface0
import com.maditrade.replay.ui.theme.TextSecondary

object Routes {
    const val HOME = "home"
    const val REPLAY = "replay"
    const val HISTORY = "history"
    const val STATS = "stats"
    const val SETTINGS = "settings"
}

private data class NavTab(
    val route: String,
    val labelRes: Int,
    val iconRes: Int
)

private val bottomTabs = listOf(
    NavTab(Routes.HOME, R.string.nav_home, R.drawable.ic_flag),
    NavTab(Routes.REPLAY, R.string.nav_replay, R.drawable.ic_chart_line),
    NavTab(Routes.HISTORY, R.string.nav_history, R.drawable.ic_save),
    NavTab(Routes.STATS, R.string.nav_stats, R.drawable.ic_trophy),
    NavTab(Routes.SETTINGS, R.string.nav_settings, R.drawable.ic_settings)
)

@Composable
fun ReplayNavHost(viewModel: ReplayViewModel) {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route ?: Routes.REPLAY

    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val prefs by viewModel.prefs.collectAsStateWithLifecycle()
    val sessions by viewModel.sessions.collectAsStateWithLifecycle()
    val stats by viewModel.statistics.collectAsStateWithLifecycle()
    val cachedSymbols by viewModel.cachedSymbols.collectAsStateWithLifecycle()

    var showSymbolPicker by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = BgObsidian,
        bottomBar = {
            NavigationBar(
                containerColor = BgSurface0,
                windowInsets = WindowInsets.navigationBars
            ) {
                bottomTabs.forEach { tab ->
                    val selected = currentRoute == tab.route
                    NavigationBarItem(
                        selected = selected,
                        onClick = {
                            if (currentRoute != tab.route) {
                                navController.navigate(tab.route) {
                                    popUpTo(Routes.HOME) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        },
                        icon = {
                            Icon(
                                painter = painterResource(tab.iconRes),
                                contentDescription = stringResource(tab.labelRes),
                                modifier = Modifier.size(21.dp)
                            )
                        },
                        label = { Text(stringResource(tab.labelRes)) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = AmberPrimary,
                            selectedTextColor = AmberPrimary,
                            unselectedIconColor = TextSecondary,
                            unselectedTextColor = TextSecondary,
                            indicatorColor = AmberDim
                        )
                    )
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Routes.REPLAY,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(Routes.HOME) {
                HomeScreen(
                    stats = stats,
                    currentSymbol = state.symbolSpec.symbol,
                    currentTimeframe = state.timeframe,
                    onStartReplay = { symbol, tf ->
                        viewModel.loadSession(symbol, tf, forceRefresh = false)
                        navController.navigate(Routes.REPLAY) {
                            launchSingleTop = true
                        }
                    }
                )
            }
            composable(Routes.REPLAY) {
                ReplayScreen(
                    state = state,
                    defaultBalance = prefs.defaultBalance,
                    viewModel = viewModel,
                    onOpenSymbolPicker = { showSymbolPicker = true }
                )
            }
            composable(Routes.HISTORY) {
                HistoryScreen(
                    sessions = sessions,
                    selectedDetails = state.selectedSessionDetails,
                    onSelectSession = { viewModel.loadSessionDetails(it) },
                    onDismissDetails = { viewModel.loadSessionDetails(-1L) },
                    onDeleteSession = { viewModel.deleteSession(it) }
                )
            }
            composable(Routes.STATS) {
                StatsScreen(
                    stats = stats,
                    onExportCsv = { viewModel.buildStatsCsvExport() }
                )
            }
            composable(Routes.SETTINGS) {
                SettingsScreen(
                    prefs = prefs,
                    hasTwelveDataKey = state.hasTwelveDataKey,
                    viewModel = viewModel,
                    onCsvImported = {
                        navController.navigate(Routes.REPLAY) {
                            launchSingleTop = true
                        }
                    }
                )
            }
        }
    }

    if (showSymbolPicker) {
        SymbolPickerDialog(
            selectedSymbol = state.symbolSpec.symbol,
            selectedTimeframe = state.timeframe,
            cachedCustomSymbols = cachedSymbols,
            onSelect = { sym, tf -> viewModel.loadSession(sym, tf, forceRefresh = false) },
            onDismiss = { showSymbolPicker = false }
        )
    }

    if (!prefs.disclaimerAccepted) {
        HonestyDisclaimerDialog(onAccept = { viewModel.acceptDisclaimer() })
    }
}
