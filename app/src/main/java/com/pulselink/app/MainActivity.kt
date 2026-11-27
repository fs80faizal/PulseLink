package com.pulselink.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pulselink.app.monitoring.MonitoringSessionController
import com.pulselink.designsystem.PulseLinkTheme
import com.pulselink.domain.ThemeMode
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var sessionController: MonitoringSessionController
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val vm: AppViewModel = hiltViewModel()
            val settings by vm.settings.collectAsStateWithLifecycle()
            val foregroundMode by sessionController.mode.collectAsStateWithLifecycle()
            val foregroundError by sessionController.error.collectAsStateWithLifecycle()
            val startService = {
                if (!sessionController.start()) Toast.makeText(this, "Could not start background monitoring. See Settings.", Toast.LENGTH_LONG).show()
            }
            val settingsPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
            val requestNotifications = {
                if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                    settingsPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
            // Notification permission is optional for service startup; ask when alerts are enabled.
            val startFromUser = startService
            val dark = when (settings.theme) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            PulseLinkTheme(darkTheme = dark) {
                PulseLinkApp(foregroundMode = foregroundMode, foregroundError = foregroundError, onStartForeground = startFromUser, onStopForeground = sessionController::requestStop, onRequestNotifications = requestNotifications)
            }
        }
    }
}
