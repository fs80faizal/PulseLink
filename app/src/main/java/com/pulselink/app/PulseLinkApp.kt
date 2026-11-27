package com.pulselink.app

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pulselink.dashboard.DashboardViewModel
import com.pulselink.devices.DevicesViewModel
import com.pulselink.history.HistoryViewModel
import com.pulselink.settings.SettingsViewModel
import com.pulselink.app.monitoring.ForegroundSession
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.pulselink.dashboard.DashboardScreen
import com.pulselink.devices.DevicesScreen
import com.pulselink.history.HistoryScreen
import com.pulselink.settings.SettingsScreen

private enum class Destination(val route: String, val label: String, val symbol: String) {
    Dashboard("dashboard", "Dashboard", "♡"), Devices("devices", "Devices", "◉"),
    History("history", "History", "▤"), Settings("settings", "Settings", "⚙")
}

@Composable
fun PulseLinkApp(foregroundMode: ForegroundSession, foregroundError: String?, onStartForeground: () -> Unit, onStopForeground: () -> Unit, onRequestNotifications: () -> Unit) {
    val navController = rememberNavController()
    val currentRoute = navController.currentBackStackEntryAsState().value?.destination?.route
    val navigate: (Destination) -> Unit = { destination ->
        navController.navigate(destination.route) {
            popUpTo(navController.graph.startDestinationId) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth >= 600.dp
        Scaffold(bottomBar = {
            if (!wide) NavigationBar {
                Destination.entries.forEach { destination ->
                    NavigationBarItem(selected = currentRoute == destination.route, onClick = { navigate(destination) },
                        icon = { Text(destination.symbol, style = MaterialTheme.typography.titleLarge) },
                        label = { Text(destination.label) })
                }
            }
        }) { padding ->
            Row(Modifier.fillMaxSize().padding(padding)) {
                if (wide) NavigationRail {
                    Spacer(Modifier.height(24.dp))
                    Destination.entries.forEach { destination ->
                        NavigationRailItem(selected = currentRoute == destination.route, onClick = { navigate(destination) },
                            icon = { Text(destination.symbol, style = MaterialTheme.typography.titleLarge) },
                            label = { Text(destination.label) })
                    }
                }
                NavHost(navController, startDestination = Destination.Dashboard.route, modifier = Modifier.weight(1f)) {
                    composable(Destination.Dashboard.route) {
                        val vm: DashboardViewModel = hiltViewModel()
                        val state by vm.uiState.collectAsStateWithLifecycle()
                        DashboardScreen(state, vm::start, vm::stop)
                    }
                    composable(Destination.Devices.route) {
                        val vm: DevicesViewModel = hiltViewModel()
                        val state by vm.uiState.collectAsStateWithLifecycle()
                        DevicesScreen(state, vm::scan, vm::connect, vm::disconnect)
                    }
                    composable(Destination.History.route) {
                        val vm: HistoryViewModel = hiltViewModel()
                        val state by vm.uiState.collectAsStateWithLifecycle()
                        HistoryScreen(state, vm::selectDate, vm::toggleSort, vm::retry)
                    }
                    composable(Destination.Settings.route) {
                        val vm: SettingsViewModel = hiltViewModel()
                        val state by vm.uiState.collectAsStateWithLifecycle()
                        SettingsScreen(state, vm, foregroundMode.name, foregroundMode != ForegroundSession.STOPPED, foregroundError, onStartForeground, onStopForeground, onRequestNotifications)
                    }
                }
            }
        }
    }
}
