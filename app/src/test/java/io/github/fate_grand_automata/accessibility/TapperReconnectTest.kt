package io.github.fate_grand_automata.accessibility

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [32])
class TapperReconnectTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val service = ComponentName(context, TapperService::class.java)
    private val key = Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
    private val other = "other.app/.OtherService"

    @Test
    fun disabledServiceIsLeftAlone() {
        Settings.Secure.putString(context.contentResolver, key, other)
        assertFalse(requestTapperReconnect(context))
        val state = context.packageManager.getComponentEnabledSetting(service)
        assertEquals(PackageManager.COMPONENT_ENABLED_STATE_DEFAULT, state)
        assertEquals(other, Settings.Secure.getString(context.contentResolver, key))
    }

    @Test
    fun registeredServiceCanRetryWithoutChangingTheUsersList() {
        val enabled = "$other:${service.flattenToString()}"
        Settings.Secure.putString(context.contentResolver, key, enabled)
        val pm = context.packageManager
        assertTrue(requestTapperReconnect(context))
        assertEquals(PackageManager.COMPONENT_ENABLED_STATE_ENABLED, pm.getComponentEnabledSetting(service))
        assertTrue(requestTapperReconnect(context))
        assertEquals(PackageManager.COMPONENT_ENABLED_STATE_DEFAULT, pm.getComponentEnabledSetting(service))
        assertEquals(enabled, Settings.Secure.getString(context.contentResolver, key))
        assertFalse(TapperService.serviceStarted.value)
    }
}
