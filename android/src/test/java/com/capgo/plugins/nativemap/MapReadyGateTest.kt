package com.capgo.plugins.nativemap

import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.ConcurrentLinkedQueue

class MapReadyGateTest {
    @Test
    fun awaitReadyBlocksUntilOnMapReadySignals() = runBlocking {
        val gate = MapReadyGate()
        var ready = false

        val waiter = async {
            gate.awaitReady()
            ready = true
        }

        delay(50)
        assertFalse(ready)

        gate.completeReady()
        waiter.await()
        assertTrue(ready)
    }

    @Test
    fun awaitReadyThrowsWhenCreateFailsBeforeReady() = runBlocking {
        val gate = MapReadyGate()

        val waiter = async {
            try {
                gate.awaitReady()
                false
            } catch (e: NativeMapsError) {
                e is NativeMapNotAvailable
            }
        }

        delay(20)
        gate.completeFailed(NativeMapNotAvailable())

        assertTrue(waiter.await())
    }

    /**
     * Mirrors [CapacitorNativeMapPlugin.create]: the PluginCall must not resolve until
     * [CapacitorNativeMapView.onMapReady] opens [MapReadyGate].
     */
    @Test
    fun createDoesNotResolveBeforeMapReadyCallback() = runBlocking {
        val gate = MapReadyGate()
        val events = ConcurrentLinkedQueue<String>()

        val createJob = async {
            gate.awaitReady()
            events.add("create_resolve")
        }

        delay(50)
        assertFalse(events.contains("create_resolve"))

        events.add("onMapReady")
        gate.completeReady()

        createJob.await()
        assertEquals(listOf("onMapReady", "create_resolve"), events.toList())
    }
}
