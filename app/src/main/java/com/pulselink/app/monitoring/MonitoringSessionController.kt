package com.pulselink.app.monitoring

import android.content.Context
import android.content.Intent
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import com.pulselink.data.ApplicationScope
import com.pulselink.domain.MonitoringRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class ForegroundSession { STOPPED, STARTING, RUNNING }

/** Process lifecycle owns UI-only sessions; the service owns explicitly promoted sessions. */
@Singleton
class MonitoringSessionController @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repository: MonitoringRepository,
    @ApplicationScope private val scope: CoroutineScope,
) : DefaultLifecycleObserver {
    private val mutableMode = MutableStateFlow(ForegroundSession.STOPPED)
    val mode = mutableMode.asStateFlow()
    val connection get() = repository.connection
    private val mutableError = MutableStateFlow<String?>(null)
    val error = mutableError.asStateFlow()
    private var backgroundStop: Job? = null

    override fun onStart(owner: LifecycleOwner) { backgroundStop?.cancel(); backgroundStop = null }
    override fun onStop(owner: LifecycleOwner) {
        backgroundStop = scope.launch(Dispatchers.Main.immediate) {
            if (mutableMode.value == ForegroundSession.STOPPED && !ProcessLifecycleOwner.get().lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                try { repository.disconnect() } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
                catch (error: Exception) { android.util.Log.e("PulseLink", "Could not stop UI-only session", error) }
            }
        }
    }
    /** Call only in response to a visible user interaction. */
    fun start(): Boolean {
        if (!ProcessLifecycleOwner.get().lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
            mutableError.value = "Open the app before starting background monitoring."
            return false
        }
        if (mutableMode.value != ForegroundSession.STOPPED) return true
        mutableError.value = null
        mutableMode.value = ForegroundSession.STARTING
        return try {
            context.startForegroundService(Intent(context, MonitoringService::class.java).setAction(MonitoringService.START))
            true
        } catch (_: IllegalStateException) {
            mutableMode.value = ForegroundSession.STOPPED; mutableError.value = "Android did not allow the service to start."; false
        } catch (_: SecurityException) {
            mutableMode.value = ForegroundSession.STOPPED; mutableError.value = "Android did not allow the service to start."; false
        }
    }
    fun requestStop() {
        if (mutableMode.value != ForegroundSession.STOPPED) {
            try {
                context.startService(Intent(context, MonitoringService::class.java).setAction(MonitoringService.STOP))
            } catch (error: IllegalStateException) {
                mutableError.value = "Android could not stop the service. Try again."
                android.util.Log.e("PulseLink", "Could not request service stop", error)
            } catch (error: SecurityException) {
                mutableError.value = "Android could not stop the service. Try again."
                android.util.Log.e("PulseLink", "Could not request service stop", error)
            }
        }
    }
    internal fun releaseSessionAfterService() { scope.launch(Dispatchers.Main.immediate) {
        if (mutableMode.value != ForegroundSession.STOPPED || ProcessLifecycleOwner.get().lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) return@launch
        try { repository.disconnect() } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
        catch (error: Exception) { android.util.Log.e("PulseLink", "Could not release service session", error) }
    } }
    internal fun promotionFailed() { mutableError.value = "Android could not promote the monitoring service."; stopped() }
    internal fun started() { mutableMode.value = ForegroundSession.RUNNING }
    internal fun stopped() { mutableMode.value = ForegroundSession.STOPPED }
}
