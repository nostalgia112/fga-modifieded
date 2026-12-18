package io.github.fate_grand_automata.accessibility

import io.github.fate_grand_automata.BuildConfig
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FastReconnectTest {
    private val fga = "${BuildConfig.APPLICATION_ID}/${TapperService::class.java.name}"

    @Test fun onlyRefreshesAnExistingSoleRegistrationWhenDisconnected() {
        for (value in listOf(null, "", "null", "other/.Service", "$fga:other/.Service")) {
            assertFalse(refreshTapper({ value }, { error("unexpected write") }))
        }
        var enabled = fga
        val changes = mutableListOf<String>()
        assertTrue(refreshTapper({ enabled }, { enabled = it; changes.add(it) }))
        assertEquals(listOf("", fga), changes)
        assertEquals(fga, enabled)
    }

    @Test fun retriesTransientFailuresDuringRestore() {
        var enabled = fga
        var reads = 0
        var writes = 0
        val result = refreshTapper(
            read = { if (++reads == 2) null else enabled },
            write = {
                if (++writes != 2) enabled = it
                writes != 2
            },
        )
        assertTrue(result)
        assertEquals(fga, enabled)
    }

    @Test fun neverOverwritesAnotherSelectionOrRestoresAfterFailedRead() {
        for (other in listOf("other/.Service", "null", null)) {
            var enabled: String? = fga
            assertFalse(refreshTapper({ enabled }, { assertEquals("", it); enabled = other; true }))
            assertEquals(other, enabled)
        }
    }
}
