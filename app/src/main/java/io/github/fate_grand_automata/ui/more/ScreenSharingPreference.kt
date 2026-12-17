package io.github.fate_grand_automata.ui.more

import android.app.AppOpsManager
import android.content.Context
import android.os.Build
import android.os.Process
import android.widget.Toast
import androidx.annotation.RequiresApi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import io.github.fate_grand_automata.R
import io.github.fate_grand_automata.capture.chaldea.runShell
import io.github.fate_grand_automata.ui.OnResume
import io.github.fate_grand_automata.ui.prefs.Preference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
    var confirm by remember { mutableStateOf(false) }
    OnResume { allowed = screenSharingAllowed(context) }

    val title = stringResource(R.string.screen_share_title)
    val summary = stringResource(
        when {
            busy -> R.string.screen_share_busy
            allowed == null -> R.string.screen_share_failed
            allowed == true -> R.string.screen_share_allowed
            else -> R.string.screen_share_prompt
        }
    )
    Preference(
        title = title,
        summary = summary,
        enabled = !busy && allowed != null,
        onClick = { confirm = true }
    )
    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text(title) },
            text = { Text(summary) },
            confirmButton = {
                TextButton(onClick = {
                    confirm = false
                    val enable = allowed == false
                    busy = true
                    scope.launch {
                        val mode = if (enable) "allow" else "default"
                        val result = withContext(Dispatchers.IO) {
                            val command = "cmd appops set ${context.packageName} PROJECT_MEDIA $mode"
                            runShell(arrayOf("su", "-c", command), timeoutMs = 30_000L)
                        }
                        allowed = screenSharingAllowed(context)
                        busy = false
                        if (result.exit != 0 || allowed != enable) {
                            Toast.makeText(context, R.string.screen_share_failed, Toast.LENGTH_LONG).show()
                        }
                    }
                }) { Text(stringResource(android.R.string.ok)) }
            },
            dismissButton = {
                TextButton(onClick = { confirm = false }) { Text(stringResource(android.R.string.cancel)) }
            }
        )
    }
}
