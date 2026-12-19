package io.github.fate_grand_automata.accessibility

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.compose.runtime.MutableState
import androidx.test.core.app.ApplicationProvider
import io.github.fate_grand_automata.util.AutomataApplication
import io.github.fate_grand_automata.widget.WidgetRestoreReceiver
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSystemClock
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [32])
class TapperReconnectTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val service = ComponentName(context, TapperService::class.java)
    private val key = Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
    private val other = "other.app/.OtherService"

    @After fun clearRequest() = clearTapperRequest()

    @Test
    @Config(sdk = [35])
    fun bootRequestsReconnectOnlyForConfiguredAccessibilityMode() {
        val enabled = "$other:${service.flattenToString()}"
        val shizuku = (context.applicationContext as AutomataApplication).prefsCore.useShizuku
        val receiver = WidgetRestoreReceiver()
        val pm = context.packageManager
        Settings.Secure.putString(context.contentResolver, key, enabled)
        shizuku.set(true)
        receiver.onReceive(context, Intent(Intent.ACTION_BOOT_COMPLETED))
        assertEquals(PackageManager.COMPONENT_ENABLED_STATE_DEFAULT, pm.getComponentEnabledSetting(service))

        shizuku.set(false)
        receiver.onReceive(context, Intent(Intent.ACTION_MY_PACKAGE_REPLACED))
        assertEquals(PackageManager.COMPONENT_ENABLED_STATE_DEFAULT, pm.getComponentEnabledSetting(service))
        receiver.onReceive(context, Intent(Intent.ACTION_BOOT_COMPLETED))
        assertEquals(PackageManager.COMPONENT_ENABLED_STATE_ENABLED, pm.getComponentEnabledSetting(service))
        assertEquals(enabled, Settings.Secure.getString(context.contentResolver, key))
    }

    @Test
    fun disabledServiceIsLeftAlone() {
        Settings.Secure.putString(context.contentResolver, key, other)
        assertFalse(requestTapperReconnect(context))
        val state = context.packageManager.getComponentEnabledSetting(service)
        assertEquals(PackageManager.COMPONENT_ENABLED_STATE_DEFAULT, state)
        assertEquals(other, Settings.Secure.getString(context.contentResolver, key))
    }

    @Test
    fun connectedServiceSkipsBothReconnectPaths() {
        Settings.Secure.putString(context.contentResolver, key, service.flattenToString())
        val connected = TapperService.serviceStarted as MutableState<Boolean>
        connected.value = true
        try {
            assertFalse(requestTapperReconnect(context))
            assertFalse(takeFastReconnect())
            assertEquals(0L, tapperWaitRemaining())
            assertEquals(PackageManager.COMPONENT_ENABLED_STATE_DEFAULT, context.packageManager.getComponentEnabledSetting(service))
        } finally {
            connected.value = false
        }
    }

    @Test
    fun homeReusesTheOriginalDeadlineAndDoesNotRetryUntilTheNextDisconnect() {
        val enabled = "$other:${service.flattenToString()}"
        Settings.Secure.putString(context.contentResolver, key, enabled)
        val pm = context.packageManager
        assertTrue(requestTapperReconnect(context))
        assertTrue(takeFastReconnect())
        assertEquals(PackageManager.COMPONENT_ENABLED_STATE_ENABLED, pm.getComponentEnabledSetting(service))
        ShadowSystemClock.advanceBy(Duration.ofSeconds(1))
        assertTrue(requestTapperReconnect(context))
        assertFalse(takeFastReconnect())
        assertEquals(PackageManager.COMPONENT_ENABLED_STATE_ENABLED, pm.getComponentEnabledSetting(service))
        assertTrue(tapperWaitRemaining() in 1..14_000L)
        ShadowSystemClock.advanceBy(Duration.ofSeconds(14))
        assertEquals(0L, tapperWaitRemaining())
        assertFalse(requestTapperReconnect(context))
        assertFalse(takeFastReconnect())
        clearTapperRequest()
        assertTrue(requestTapperReconnect(context))
        assertTrue(takeFastReconnect())
        assertEquals(PackageManager.COMPONENT_ENABLED_STATE_DEFAULT, pm.getComponentEnabledSetting(service))
        assertEquals(enabled, Settings.Secure.getString(context.contentResolver, key))
        assertFalse(TapperService.serviceStarted.value)
    }
}
