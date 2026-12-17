package io.github.fate_grand_automata.accessibility

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.provider.Settings
import timber.log.Timber

internal fun isTapperConfigured(context: Context): Boolean {
    val service = ComponentName(context, TapperService::class.java)
    val list = Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
    return list.orEmpty().split(':').any { ComponentName.unflattenFromString(it) == service }
}

internal fun requestTapperReconnect(context: Context): Boolean {
    if (TapperService.serviceStarted.value || !isTapperConfigured(context)) return false

    val service = ComponentName(context, TapperService::class.java)
    val pm = context.packageManager
    val state = when (pm.getComponentEnabledSetting(service)) {
        PackageManager.COMPONENT_ENABLED_STATE_DEFAULT -> PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> PackageManager.COMPONENT_ENABLED_STATE_DEFAULT
        else -> return false
    }
    return try {
        pm.setComponentEnabledSetting(service, state, PackageManager.DONT_KILL_APP)
        true
    } catch (e: SecurityException) {
        Timber.w(e, "Cannot refresh the accessibility service")
        false
    }
}
