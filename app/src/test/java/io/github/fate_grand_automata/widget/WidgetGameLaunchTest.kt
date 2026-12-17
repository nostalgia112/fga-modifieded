package io.github.fate_grand_automata.widget

import android.content.Intent
import io.github.fate_grand_automata.prefs.core.PrefsCore
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertNull

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [32])
class WidgetGameLaunchTest {
    private val kr = "com.netmarble.fgok"
    private val jp = "com.aniplex.fategrandorder"

    private fun launch(server: String, vararg installed: String) =
        widgetGameIntent(server) { pkg -> if (pkg in installed) Intent().setPackage(pkg) else null }

    @Test
    fun fixedServerNeverFallsBackToAnotherGame() {
        assertEquals(kr, launch("Kr", jp, kr)?.`package`)
        assertEquals(jp, launch("Jp", jp, kr)?.`package`)
        assertNull(launch("Kr", jp))
        assertNull(launch("En", kr, jp))
    }

    @Test
    fun autoDetectAsksOnlyWhenBothGamesAreInstalled() {
        val auto = PrefsCore.GAME_SERVER_AUTO_DETECT
        assertNull(launch(auto))
        assertEquals(jp, launch(auto, jp)?.`package`)
        assertEquals(kr, launch(auto, kr)?.`package`)
        assertEquals(Intent.ACTION_CHOOSER, launch(auto, kr, jp)?.action)
    }
}
