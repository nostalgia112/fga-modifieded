package io.github.fate_grand_automata.accessibility

import android.Manifest
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.SystemClock
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import timber.log.Timber

private const val RECONNECT_TIMEOUT_MS = 15_000L
private var reconnectDeadline = 0L
private var fastRequested = false
private var restoring: Deferred<Boolean>? = null

internal fun hasReconnectPermission(context: Context) =
    context.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED

internal suspend fun awaitTapperRestore(): Boolean = restoring?.await() ?: false

internal fun stopTapperWait() {
    if (reconnectDeadline != 0L) reconnectDeadline = -1L
}

internal fun tapperWaitRemaining() = (reconnectDeadline - SystemClock.elapsedRealtime()).coerceAtLeast(0L)

internal fun clearTapperRequest() {
    reconnectDeadline = 0L
    fastRequested = false
}

internal fun takeFastReconnect(): Boolean {
    if (TapperService.serviceStarted.value || fastRequested || tapperWaitRemaining() == 0L) return false
    fastRequested = true
    return true
}

internal fun isTapperConfigured(context: Context): Boolean {
    val service = ComponentName(context, TapperService::class.java)
    val list = Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
    return list.orEmpty().split(':').any { ComponentName.unflattenFromString(it) == service }
}

internal fun requestTapperReconnect(context: Context, fastAvailable: Boolean = false): Boolean {
    if (TapperService.serviceStarted.value) return false
    if (restoring?.isActive == true) return tapperWaitRemaining() > 0
    if (!isTapperConfigured(context)) {
        clearTapperRequest()
        return false
    }
    if (reconnectDeadline != 0L) return tapperWaitRemaining() > 0

    val service = ComponentName(context, TapperService::class.java)
    if (hasReconnectPermission(context)) {
        reconnectDeadline = SystemClock.elapsedRealtime() + RECONNECT_TIMEOUT_MS
        fastRequested = true
        val app = context.applicationContext
        restoring = CoroutineScope(Dispatchers.IO).async {
            val key = Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            try {
                val manager = app.getSystemService(AccessibilityManager::class.java)
                val bound = manager?.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
                    ?.any { it.id?.let(ComponentName::unflattenFromString) == service } == true
                if (bound || TapperService.serviceStarted.value) return@async true
                val restored = refreshRegisteredTapper(
                    read = { Settings.Secure.getString(app.contentResolver, key) },
                    write = { Settings.Secure.putString(app.contentResolver, key, it) },
                    connected = { TapperService.serviceStarted.value },
                )
                if (!restored) Timber.w("Could not refresh FGA accessibility registration")
                restored
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: RuntimeException) {
                Timber.w(e, "Cannot refresh the accessibility service list")
                false
            }
        }
        return true
    }

    if (!fastAvailable) return false
    reconnectDeadline = SystemClock.elapsedRealtime() + RECONNECT_TIMEOUT_MS
    return true
}
