package com.pulselink.app.monitoring

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.pulselink.app.MainActivity
import com.pulselink.domain.ConnectionState
import com.pulselink.domain.MonitoringRepository
import com.pulselink.domain.SettingsRepository
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

@AndroidEntryPoint
class MonitoringService : Service() {
    @Inject lateinit var repository: MonitoringRepository
    @Inject lateinit var settings: SettingsRepository
    @Inject lateinit var controller: MonitoringSessionController
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var started = false
    private var explicitlyStopped = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == STOP) {
            serviceScope.launch {
                try { repository.disconnect(); explicitlyStopped = true }
                catch (cancelled: CancellationException) { throw cancelled }
                catch (error: Exception) { android.util.Log.e("PulseLink", "Could not stop monitoring", error) }
                finally { stopSelfResult(startId) }
            }
            return START_NOT_STICKY
        }
        if (intent?.action != START) { stopSelf(startId); return START_NOT_STICKY }
        if (started) return START_NOT_STICKY
        createChannels()
        try {
            val type = if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0
            ServiceCompat.startForeground(this, NOTIFICATION_ID, monitoringNotification(), type)
        } catch (_: RuntimeException) {
            controller.promotionFailed()
            stopSelf(startId)
            return START_NOT_STICKY
        }
        started = true
        controller.started()
        serviceScope.launch {
            try {
                when (repository.connection.value) {
                    ConnectionState.Disconnected, is ConnectionState.Failed -> repository.connect("PL-1042")
                    else -> Unit // Reuse an existing session, including an in-progress connection.
                }
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { stopSelf() }
        }
        serviceScope.launch {
            var observedSession = false
            repository.connection.collect { connection ->
                if (connection !is ConnectionState.Disconnected) observedSession = true
                if (observedSession && connection is ConnectionState.Disconnected) stopSelf()
            }
        }
        serviceScope.launch {
            combine(repository.connection, settings.settings) { connection, preferences ->
                (connection as? ConnectionState.Failed)?.reason to preferences.notificationsEnabled
            }.distinctUntilChanged().catch { error -> android.util.Log.e("PulseLink", "Could not observe alert settings", error) }.collect { (reason, enabled) ->
                if (reason != null && enabled && notificationsAllowed()) {
                    try {
                        NotificationManagerCompat.from(this@MonitoringService).notify(ERROR_ID, failureNotification(reason.name))
                    } catch (error: SecurityException) {
                        // Permission can be revoked after the check.
                        android.util.Log.w("PulseLink", "Notification permission was revoked", error)
                    }
                }
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        controller.stopped()
        // Explicit stop already disconnects; unexpected service destruction also releases its session.
        if (started && !explicitlyStopped && repository.connection.value !is ConnectionState.Disconnected) {
            // The singleton's process-owned scope remains alive after serviceScope is cancelled.
            controller.releaseSessionAfterService()
        }
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun notificationsAllowed(): Boolean = Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private fun createChannels() {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(CHANNEL, "Simulated monitoring", NotificationManager.IMPORTANCE_LOW))
        manager.createNotificationChannel(NotificationChannel(ALERT_CHANNEL, "Monitoring alerts", NotificationManager.IMPORTANCE_DEFAULT))
    }
    private fun monitoringNotification(): android.app.Notification {
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val stop = PendingIntent.getService(this, 1, Intent(this, MonitoringService::class.java).setAction(STOP), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_menu_info_details)
            .setContentTitle("PulseLink monitoring")
            .setContentText("Simulated wearable session is active")
            .setContentIntent(open).setOngoing(true).setOnlyAlertOnce(true)
            .addAction(0, "Stop", stop).build()
    }
    private fun failureNotification(reason: String) = NotificationCompat.Builder(this, ALERT_CHANNEL)
        .setSmallIcon(android.R.drawable.ic_dialog_alert)
        .setContentTitle("Simulated device disconnected")
        .setContentText("Connection ended: $reason")
        .setAutoCancel(true).build()

    companion object {
        const val START = "com.pulselink.monitoring.START"
        const val STOP = "com.pulselink.monitoring.STOP"
        private const val CHANNEL = "monitoring"
        private const val ALERT_CHANNEL = "monitoring_alerts"
        private const val NOTIFICATION_ID = 101
        private const val ERROR_ID = 102
    }
}
