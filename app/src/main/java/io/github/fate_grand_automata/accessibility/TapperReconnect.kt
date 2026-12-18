package io.github.fate_grand_automata.accessibility

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.SystemClock
import android.provider.Settings
import timber.log.Timber

private var reconnectDeadline = 0L

internal fun tapperWaitRemaining() = (reconnectDeadline - SystemClock.elapsedRealtime()).coerceAtLeast(0L)

internal fun clearTapperRequest() {
    reconnectDeadline = 0L
}

internal fun isTapperConfigured(context: Context): Boolean {
    val service = ComponentName(context, TapperService::class.java)
    val list = Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
    return list.orEmpty().split(':').any { ComponentName.unflattenFromString(it) == service }
}

internal fun requestTapperReconnect(context: Context): Boolean {
    if (TapperService.serviceStarted.value || !isTapperConfigured(context)) {
        clearTapperRequest()
        return false
    }
    // Boot, widgets and the home screen share one pending system request.
    if (tapperWaitRemaining() > 0) return true

    val service = ComponentName(context, TapperService::class.java)
    val pm = context.packageManager
    val state = when (pm.getComponentEnabledSetting(service)) {
        PackageManager.COMPONENT_ENABLED_STATE_DEFAULT -> PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> PackageManager.COMPONENT_ENABLED_STATE_DEFAULT
        else -> return false
    }
    return try {
        pm.setComponentEnabledSetting(service, state, PackageManager.DONT_KILL_APP)
        reconnectDeadline = SystemClock.elapsedRealtime() + 15_000L
        true
    } catch (e: SecurityException) {
        Timber.w(e, "Cannot refresh the accessibility service")
        false
    }
}
