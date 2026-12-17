package io.github.fate_grand_automata.ui.settings

import android.app.AppOpsManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Process
import android.widget.Toast
import androidx.annotation.RequiresApi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import io.github.fate_grand_automata.R
import io.github.fate_grand_automata.capture.chaldea.ChaldeaSyncClient
import io.github.fate_grand_automata.ui.OnResume
import io.github.fate_grand_automata.ui.icon
import io.github.fate_grand_automata.ui.prefs.Preference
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
internal fun ScreenSharingPreference() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var allowed by remember { mutableStateOf(screenSharingAllowed(context)) }
    var busy by remember { mutableStateOf(false) }
    var requested by remember { mutableStateOf<Boolean?>(null) }
    OnResume { allowed = screenSharingAllowed(context) }

    var pending by remember { mutableStateOf<Boolean?>(null) }

    fun failed(message: Int = R.string.screen_share_failed) {
        pending = null
        busy = false
        Toast.makeText(context, message, Toast.LENGTH_LONG).show()
    }

    fun applySetting(enable: Boolean) {
        scope.launch {
            val success = try {
                val session = ChaldeaSyncClient(context).open() ?: return@launch failed()
                try {
                    session.setScreenSharing(enable)
                } finally {
                    session.close()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                false
            }
            allowed = screenSharingAllowed(context)
            busy = false
            when {
                allowed != enable -> failed()
                !success -> failed(R.string.screen_share_save_failed)
            }
        }
    }

    DisposableEffect(context) {
        val listener = Shizuku.OnRequestPermissionResultListener { code, result ->
            val enable = pending
            if (code == 3552 && enable != null) {
                pending = null
                if (result == PackageManager.PERMISSION_GRANTED) applySetting(enable) else failed(R.string.shizuku_permission_denied)
            }
        }
        Shizuku.addRequestPermissionResultListener(listener)
        onDispose { Shizuku.removeRequestPermissionResultListener(listener) }
    }

    val title = stringResource(R.string.screen_share_title)
    val summary = stringResource(
        when {
            busy -> R.string.screen_share_busy
            allowed == null -> R.string.screen_share_failed
            allowed == true -> R.string.screen_share_allowed
            else -> R.string.screen_share_prompt
        },
    )
    val enabled = !busy && allowed != null
    val openDialog = { requested = allowed == false }
    Preference(
        title = title,
        summary = summary,
        icon = icon(R.drawable.ic_key),
        enabled = enabled,
        onClick = openDialog,
    ) {
        FilledTonalButton(onClick = openDialog, enabled = enabled) {
            Text(stringResource(if (allowed == true) R.string.screen_share_restore else R.string.screen_share_guide))
        }
    }
    requested?.let { enable ->
        AlertDialog(
            onDismissRequest = { requested = null },
            title = { Text(if (enable) title else stringResource(R.string.screen_share_restore)) },
            text = {
                Text(
                    if (enable) {
                        stringResource(R.string.screen_share_methods, stringResource(R.string.p_root_screenshot))
                    } else {
                        summary
                    },
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    requested = null
                    busy = true
                    try {
                        if (!Shizuku.pingBinder()) {
                            failed(R.string.shizuku_not_running)
                        } else if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
                            applySetting(enable)
                        } else {
                            pending = enable
                            Shizuku.requestPermission(3552)
                        }
                    } catch (_: Exception) {
                        failed()
                    }
                }) {
                    Text(stringResource(if (enable) R.string.screen_share_apply else R.string.screen_share_restore))
                }
            },
            dismissButton = {
                TextButton(onClick = { requested = null }) { Text(stringResource(android.R.string.cancel)) }
            },
        )
    }
}
