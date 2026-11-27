package com.pulselink.app.ui

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.pulselink.app.MainActivity
import com.pulselink.domain.ConnectionState
import androidx.lifecycle.Lifecycle
import org.junit.Rule
import org.junit.Test

class NavigationTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun uiOnlySessionStopsWhenAppBackgrounds() {
        compose.onNodeWithText("Start monitoring · PulseLink One").performClick()
        compose.waitUntil(15_000) { compose.activity.sessionController.connection.value is ConnectionState.Connected }
        compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        compose.waitUntil(15_000) { compose.activity.sessionController.connection.value is ConnectionState.Disconnected }
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        compose.onNodeWithText("Start monitoring · PulseLink One").assertExists()
    }

    @Test fun selectedDestinationSurvivesActivityRecreation() {
        compose.onNodeWithText("History").performClick()
        compose.onNodeWithText("Saved synthetic readings · not for medical use").assertExists()
        compose.activityRule.scenario.recreate()
        compose.onNodeWithText("Saved synthetic readings · not for medical use").assertExists()
    }

    @Test fun navigatesAcrossTopLevelDestinations() {
        compose.onNodeWithText("History").performClick()
        compose.onNodeWithText("Saved synthetic readings · not for medical use").assertExists()
        compose.onNodeWithText("Devices").performClick()
        compose.onNodeWithText("Simulated devices · no Bluetooth hardware needed").assertExists()
    }
}
