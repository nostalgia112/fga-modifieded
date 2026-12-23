package io.github.fate_grand_automata.ui.settings

import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Process
import android.provider.Settings
import android.widget.Toast
import androidx.annotation.RequiresApi
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.net.toUri
import io.github.fate_grand_automata.R
import io.github.fate_grand_automata.accessibility.TapperService
import io.github.fate_grand_automata.accessibility.clearTapperRequest
import io.github.fate_grand_automata.accessibility.hasReconnectPermission
import io.github.fate_grand_automata.accessibility.isTapperConfigured
import io.github.fate_grand_automata.capture.chaldea.ChaldeaSyncClient
import io.github.fate_grand_automata.prefs.core.PrefsCore
import io.github.fate_grand_automata.ui.OnResume
import io.github.fate_grand_automata.ui.icon
import io.github.fate_grand_automata.ui.more.isIgnoringBatteryOptimizations
import io.github.fate_grand_automata.ui.more.requestBatteryExclusion
import io.github.fate_grand_automata.ui.prefs.Preference
import io.github.fate_grand_automata.ui.prefs.remember
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import rikka.shizuku.Shizuku

@RequiresApi(Build.VERSION_CODES.Q)
private fun screenSharingAllowed(context: Context): Boolean? = runCatching {
    val ops = context.getSystemService(AppOpsManager::class.java) ?: return null
    ops.unsafeCheckOpNoThrow("android:project_media", Process.myUid(), context.packageName) == AppOpsManager.MODE_ALLOWED
}.getOrNull()

@RequiresApi(Build.VERSION_CODES.Q)
@Composable
internal fun ScreenSharingPreference(prefs: PrefsCore) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var granted by remember { mutableStateOf(hasReconnectPermission(context)) }
    var allowed by remember { mutableStateOf(screenSharingAllowed(context)) }
    var showSetup by rememberSaveable { mutableStateOf(false) }
    var reconnect by rememberSaveable { mutableStateOf(false) }
    var sharing by rememberSaveable { mutableStateOf<Boolean?>(null) }
    var pending by rememberSaveable { mutableStateOf(false) }
    var applying by remember { mutableStateOf(false) }
    val busy = pending || applying

    fun refresh() {
        granted = hasReconnectPermission(context)
        allowed = screenSharingAllowed(context)
    }
    OnResume { refresh() }

    fun failed(message: Int = R.string.screen_share_failed) {
        pending = false
        Toast.makeText(context, message, Toast.LENGTH_LONG).show()
    }

    fun applySettings() {
        applying = true
        scope.launch {
            val success = try {
                val session = ChaldeaSyncClient(context).open() ?: return@launch failed()
                try {
                    session.applyServiceSettings(reconnect, sharing)
                } finally {
                    session.close()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                false
            } finally {
                applying = false
                refresh()
            }
            if (reconnect && granted) clearTapperRequest()
            when {
                reconnect && !granted -> failed(R.string.reconnect_setup_failed)
                sharing != null && allowed != sharing -> failed()
                sharing != null && !success -> failed(R.string.screen_share_save_failed)
            }
        }
    }

    DisposableEffect(context) {
        val listener = Shizuku.OnRequestPermissionResultListener { code, result ->
            if (code == 3552 && pending) {
                pending = false
                if (result == PackageManager.PERMISSION_GRANTED) applySettings() else failed(R.string.shizuku_permission_denied)
            }
        }
        Shizuku.addRequestPermissionResultListener(listener)
        onDispose { Shizuku.removeRequestPermissionResultListener(listener) }
    }

    val title = stringResource(R.string.screen_share_title)
    val reconnectStatus = stringResource(if (granted) R.string.reconnect_setup_done else R.string.reconnect_setup_incomplete)
    val sharingStatus = stringResource(
        when (allowed) {
            null -> R.string.screen_share_failed
            true -> R.string.screen_share_allowed
            false -> R.string.screen_share_prompt
        },
    )
    val openDialog = {
        refresh()
        reconnect = false
        sharing = null
        showSetup = true
    }
    Preference(
        title = title,
        summary = if (busy) stringResource(R.string.screen_share_busy) else "$reconnectStatus\n$sharingStatus",
        icon = icon(R.drawable.ic_key),
        enabled = !busy,
        onClick = openDialog,
    ) {
        FilledTonalButton(onClick = openDialog, enabled = !busy) {
            Text(stringResource(R.string.screen_share_guide))
        }
    }
    if (showSetup) {
        val requestReconnect = reconnect && !granted
        val changeSharing = sharing != null && allowed != null && sharing != allowed
        AlertDialog(
            onDismissRequest = { showSetup = false },
            title = { Text(title) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text(stringResource(R.string.service_setup_intro))
                    ShizukuSetup(prefs, showAlternative = !granted && !requestReconnect)
                    Preference(
                        title = reconnectStatus,
                        summary = stringResource(if (granted) R.string.reconnect_setup_ready else R.string.reconnect_setup_detail),
                        onClick = if (granted) null else ({ reconnect = !reconnect }),
                    ) {
                        Checkbox(checked = granted || reconnect, onCheckedChange = { reconnect = it }, enabled = !granted)
                    }
                    val skipPrompt = sharing ?: (allowed == true)
                    Preference(
                        title = stringResource(R.string.screen_share_skip),
                        summary = when {
                            allowed == null -> sharingStatus
                            changeSharing && !skipPrompt -> stringResource(R.string.screen_share_restore)
                            else -> stringResource(R.string.screen_share_methods)
                        },
                        enabled = allowed != null,
                        onClick = { sharing = !skipPrompt },
                    ) {
                        Checkbox(checked = skipPrompt, onCheckedChange = { sharing = it }, enabled = allowed != null)
                    }
                    HorizontalDivider()
                    ServicePermissions(prefs)
                }
            },
            confirmButton = {
                TextButton(enabled = requestReconnect || changeSharing, onClick = {
                    reconnect = requestReconnect
                    if (!changeSharing) sharing = null
                    showSetup = false
                    try {
                        if (!Shizuku.pingBinder()) {
                            failed(R.string.shizuku_not_running)
                        } else if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
                            applySettings()
                        } else {
                            pending = true
                            Shizuku.requestPermission(3552)
                        }
                    } catch (_: Exception) {
                        failed(R.string.shizuku_not_running)
                    }
                }) {
                    Text(stringResource(R.string.screen_share_apply))
                }
            },
            dismissButton = {
                TextButton(onClick = { showSetup = false }) { Text(stringResource(R.string.setup_permissions_close)) }
            },
        )
    }
}

@Composable
private fun ServicePermissions(prefs: PrefsCore) {
    val context = LocalContext.current
    val useShizuku by prefs.useShizuku.remember()
    val connected by TapperService.serviceStarted
    var configured by remember { mutableStateOf(isTapperConfigured(context)) }
    var overlay by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    var exempt by remember { mutableStateOf(isIgnoringBatteryOptimizations(context)) }
    OnResume {
        configured = isTapperConfigured(context)
        overlay = Settings.canDrawOverlays(context)
        exempt = isIgnoringBatteryOptimizations(context)
    }

    fun open(intent: Intent) {
        runCatching { context.startActivity(intent) }.onFailure {
            Toast.makeText(context, R.string.setup_settings_unavailable, Toast.LENGTH_SHORT).show()
        }
    }

    if (!useShizuku) {
        TextButton(onClick = { open(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }) {
            Text(stringResource(when {
                connected -> R.string.accessibility_status_enabled
                configured -> R.string.setup_accessibility_waiting
                else -> R.string.accessibility_status_disabled
            }))
        }
    }
    TextButton(onClick = {
        open(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, "package:${context.packageName}".toUri()))
    }) {
        Text(stringResource(if (overlay) R.string.setup_overlay_on else R.string.setup_overlay_off))
    }
    TextButton(onClick = {
        if (exempt) open(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        else requestBatteryExclusion(context)
    }) {
        Text(stringResource(if (exempt) R.string.setup_battery_on else R.string.setup_battery_off))
    }
}
