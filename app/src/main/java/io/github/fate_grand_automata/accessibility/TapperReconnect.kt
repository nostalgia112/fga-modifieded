package io.github.fate_grand_automata.accessibility

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.SystemClock
import android.provider.Settings
import timber.log.Timber

private var reconnectDeadline = 0L
private var backgroundRequest = false

internal fun tapperWaitRemaining() = (reconnectDeadline - SystemClock.elapsedRealtime()).coerceAtLeast(0L)

internal fun clearTapperRequest() {
    reconnectDeadline = 0L
    backgroundRequest = false
}

internal fun isTapperConfigured(context: Context): Boolean {
    val service = ComponentName(context, TapperService::class.java)
    val list = Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
    return list.orEmpty().split(':').any { ComponentName.unflattenFromString(it) == service }
}

internal fun requestTapperReconnect(context: Context, background: Boolean = false): Boolean {
    if (TapperService.serviceStarted.value || !isTapperConfigured(context)) {
        clearTapperRequest()
        return false
    }
    // Some launchers block the background bind. Retry once when the user opens FGA.
    if (tapperWaitRemaining() > 0 && (background || !backgroundRequest)) return true

    val service = ComponentName(context, TapperService::class.java)
    val pm = context.packageManager
    val state = when (pm.getComponentEnabledSetting(service)) {
        PackageManager.COMPONENT_ENABLED_STATE_DEFAULT -> PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> PackageManager.COMPONENT_ENABLED_STATE_DEFAULT
        else -> return false
    }
    return try {
        pm.setComponentEnabledSetting(service, state, PackageManager.DONT_KILL_APP)
        backgroundRequest = background
        reconnectDeadline = SystemClock.elapsedRealtime() + 15_000L
        true
    } catch (e: SecurityException) {
        Timber.w(e, "Cannot refresh the accessibility service")
        false
    }
}
