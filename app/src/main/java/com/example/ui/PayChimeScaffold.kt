package com.example.ui

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.service.NotificationAccessHelper

const val ROUTE_DASHBOARD = "dashboard"
const val ROUTE_FILTERS = "filters"
const val ROUTE_VOICE = "voice"

private data class PayChimeDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val destinations = listOf(
    PayChimeDestination(
        route = ROUTE_DASHBOARD,
        labelRes = R.string.nav_dashboard,
        selectedIcon = Icons.Filled.NotificationsActive,
        unselectedIcon = Icons.Outlined.NotificationsActive,
        testTag = "nav_tab_dashboard"
    ),
    PayChimeDestination(
        route = ROUTE_FILTERS,
        labelRes = R.string.nav_filters,
        selectedIcon = Icons.Filled.Tune,
        unselectedIcon = Icons.Outlined.Tune,
        testTag = "nav_tab_filters"
    ),
    PayChimeDestination(
        route = ROUTE_VOICE,
        labelRes = R.string.nav_voice,
        selectedIcon = Icons.Filled.GraphicEq,
        unselectedIcon = Icons.Outlined.GraphicEq,
        testTag = "nav_tab_voice"
    )
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PayChimeAppScaffold(
    uiState: PayChimeUiState,
    viewModel: PayChimeViewModel
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_DASHBOARD
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.testFeedbackMessage) {
        val msg = uiState.testFeedbackMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearTestFeedback()
        }
    }

    val navigateTo: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.headlineMedium
                        )
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar {
                        destinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            val label = stringResource(dest.labelRes)
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTo(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label) },
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail {
                        destinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            val label = stringResource(dest.labelRes)
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTo(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label) },
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = ROUTE_DASHBOARD,
                    modifier = Modifier.weight(1f)
                ) {
                    composable(ROUTE_DASHBOARD) {
                        DashboardScreen(
                            uiState = uiState,
                            onGrantNotificationAccess = {
                                NotificationAccessHelper.openNotificationAccessSettings(context)
                            },
                            onOpenBatterySettings = {
                                NotificationAccessHelper.openBatteryOptimizationSettings(context)
                            },
                            onRefreshSystemStatus = viewModel::refreshSystemStatus,
                            onToggleService = viewModel::setServiceEnabled,
                            onToggleKeepAlive = viewModel::setKeepAliveServiceEnabled,
                            onQuickPresetTest = viewModel::runQuickPresetTest,
                            onSimulateNotification = viewModel::simulateIncomingNotification,
                            onStopSpeaking = viewModel::stopSpeaking,
                            onReplayAlert = viewModel::replayAlert,
                            onToggleShowAllLogs = viewModel::setShowAllLogs,
                            onClearLogs = viewModel::clearLogs
                        )
                    }

                    composable(ROUTE_FILTERS) {
                        FiltersScreen(
                            uiState = uiState,
                            onSetAppEnabled = viewModel::setAppEnabled,
                            onSetAppUpiOnly = viewModel::setAppUpiOnly,
                            onAddApp = viewModel::addApp,
                            onRemoveApp = viewModel::removeApp,
                            onAddContact = viewModel::addContact,
                            onSetContactEnabled = viewModel::setContactEnabled,
                            onDeleteContact = viewModel::deleteContact,
                            onSetContactFilterMode = viewModel::setContactFilterMode,
                            onSetUpiBypassContactFilter = viewModel::setUpiBypassContactFilter,
                            onSetReceivedPaymentsOnly = viewModel::setReceivedPaymentsOnly,
                            onSetBlockPromoAndOtp = viewModel::setBlockPromoAndOtp,
                            onSetMinimumAmountRupees = viewModel::setMinimumAmountRupees,
                            onSetBlockedKeywords = viewModel::setBlockedKeywords
                        )
                    }

                    composable(ROUTE_VOICE) {
                        VoiceSettingsScreen(
                            uiState = uiState,
                            onSetSpeechRate = viewModel::setSpeechRate,
                            onSetSpeechPitch = viewModel::setSpeechPitch,
                            onSetSpeechStyle = viewModel::setSpeechStyle,
                            onSetSelectedVoiceName = viewModel::setSelectedVoiceName,
                            onSetOfflineOnly = viewModel::setOfflineOnly,
                            onSetReadInSilentMode = viewModel::setReadInSilentMode,
                            onSetDuckAudio = viewModel::setDuckAudio,
                            onPreviewVoice = viewModel::previewCurrentVoiceSettings,
                            onStopSpeaking = viewModel::stopSpeaking,
                            onOpenSystemTtsSettings = {
                                NotificationAccessHelper.openTtsSettings(context)
                            }
                        )
                    }
                }
            }
        }
    }
}
