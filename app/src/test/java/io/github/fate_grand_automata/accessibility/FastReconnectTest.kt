package io.github.fate_grand_automata.accessibility

import io.github.fate_grand_automata.BuildConfig
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FastReconnectTest {
    private val fga = "${BuildConfig.APPLICATION_ID}/${TapperService::class.java.name}"

    @Test fun directReconnectKeepsOtherServicesInOrder() = runBlocking {
        val original = "first/.Service:$fga:last/.Service"
        var value = original
        val writes = mutableListOf<String>()
        assertTrue(refreshRegisteredTapper({ value }, { value = it; writes.add(it) }))
        assertEquals(listOf("first/.Service:last/.Service", original), writes)
    }

    @Test fun directReconnectMergesAConcurrentEditWithoutRestoringRemovedApps() = runBlocking {
        var value = "first/.Service:$fga:last/.Service"
        val writes = mutableListOf<String>()
        assertTrue(refreshRegisteredTapper({ value }, {
            writes.add(it)
            value = if (writes.size == 1) "first/.Service:new/.Service" else it
            true
        }))
        assertEquals(listOf("first/.Service:last/.Service", "first/.Service:$fga:new/.Service"), writes)
    }

    @Test fun directReconnectSkipsMissingOrChangedRegistration() = runBlocking {
        assertFalse(refreshRegisteredTapper({ fga }, { error("unexpected write") }, connected = { true }))
        for (value in listOf(null, "", "null", "other/.Service", "$fga:$fga")) {
            assertFalse(refreshRegisteredTapper({ value }, { error("unexpected write") }))
        }
        var reads = 0
        assertFalse(refreshRegisteredTapper({ if (++reads == 1) fga else "other/.Service" }, { error("unexpected write") }))
    }

    @Test fun onlyRefreshesAnExistingRegistrationWhenDisconnected() {
        for (value in listOf(null, "", "null", "other/.Service", "$fga:$fga")) {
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
            read = { if (++reads == 3) null else enabled },
            write = {
                if (++writes != 2) enabled = it
                writes != 2
            },
        )
        assertTrue(result)
        assertEquals(fga, enabled)
    }

    @Test fun failedPreflightReadStopsBeforeRemoval() {
        var reads = 0
        assertFalse(refreshTapper({ if (++reads == 1) fga else null }, { error("unexpected write") }))
    }

    @Test fun restoreRechecksAfterConcurrentChangeAndNeverReplaysStaleEntries() {
        var enabled = "first/.Service:$fga:last/.Service"
        var reads = 0
        val writes = mutableListOf<String>()
        assertTrue(refreshTapper(
            read = {
                if (++reads == 4) enabled = "new/.Service:last/.Service"
                enabled
            },
            write = { enabled = it; writes.add(it) },
        ))
        assertEquals(listOf("first/.Service:last/.Service", "new/.Service:$fga:last/.Service"), writes)
    }

    @Test fun failedRemovalRestoresOnlyOurEntryIfTheWriteActuallyLanded() {
        var enabled = "first/.Service:$fga"
        assertFalse(refreshTapper({ enabled }, {
            enabled = it
            it.contains(fga)
        }))
        assertEquals("first/.Service:$fga", enabled)
    }

    @Test fun cancellationDuringRemovalStillRestoresTheRegistration() = runBlocking {
        var enabled = "other/.Service:$fga"
        val job = launch(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) {
            refreshRegisteredTapper({ enabled }, { enabled = it; true })
        }
        assertEquals("other/.Service", enabled)
        job.cancel()
        job.join()
        assertEquals("other/.Service:$fga", enabled)
    }

    @Test fun neverWritesWhenTheListBecomesUnreadable() {
        for (other in listOf("null", null)) {
            var enabled: String? = fga
            assertFalse(refreshTapper({ enabled }, { assertEquals("", it); enabled = other; true }))
            assertEquals(other, enabled)
        }
    }
}
