package com.pulselink.app.ui

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.pulselink.dashboard.DashboardScreen
import com.pulselink.dashboard.DashboardUiState
import com.pulselink.designsystem.PulseLinkTheme
import com.pulselink.devices.DevicesScreen
import com.pulselink.devices.DevicesUiState
import com.pulselink.devices.ScanState
import com.pulselink.domain.ConnectionState
import com.pulselink.domain.SensorReading
import com.pulselink.domain.SimulatedDevice
import com.pulselink.history.HistoryScreen
import com.pulselink.history.HistoryUiState
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class FeatureScreensTest {
    @get:Rule val compose = createComposeRule()

    @Test fun dashboardRendersEmptyAndUpdatesWithReading() {
        val state = mutableStateOf(DashboardUiState())
        compose.setContent { PulseLinkTheme { DashboardScreen(state.value, onStart = {}, onStop = {}) } }
        compose.onNodeWithText("No live readings yet.").assertExists()
        compose.runOnIdle {
            val device = SimulatedDevice("id", "Band", -50, 80)
            state.value = DashboardUiState(ConnectionState.Connected(device), listOf(SensorReading("id", 72, 80, -50, Instant.EPOCH, 1)))
        }
        compose.onNodeWithText("No live readings yet.").assertDoesNotExist()
        compose.onAllNodesWithText("72 bpm").onFirst().assertExists()
        compose.onNodeWithText("Connected · Band").assertExists()
    }

    @Test fun deviceConnectButtonForwardsDeviceId() {
        var selected: String? = null
        val device = SimulatedDevice("device-1", "Test Band", -55, 77)
        compose.setContent { PulseLinkTheme { DevicesScreen(DevicesUiState(ScanState(listOf(device))), {}, { selected = it }, {}) } }
        compose.onNodeWithText("Test Band").assertExists()
        compose.onNodeWithText("Connect").performClick()
        compose.runOnIdle { assertEquals("device-1", selected) }
    }

    @Test fun historyLoadingErrorAndRetryAreRendered() {
        val state = mutableStateOf(HistoryUiState())
        var retried = false
        compose.setContent { PulseLinkTheme { HistoryScreen(state.value, {}, {}, { retried = true }) } }
        compose.onNodeWithText("No readings saved for this date.").assertDoesNotExist()
        compose.onNode(hasProgressBarRangeInfo(ProgressBarRangeInfo.Indeterminate)).assertExists()
        compose.runOnIdle { state.value = HistoryUiState(loading = false, error = "Could not load history. Please retry.") }
        compose.onNodeWithText("Could not load history. Please retry.").assertExists()
        compose.onNodeWithText("Retry").performClick()
        compose.runOnIdle { assertEquals(true, retried) }
        compose.runOnIdle { state.value = HistoryUiState(loading = false) }
        compose.onNodeWithText("No readings saved for this date.").assertExists()
    }
}
