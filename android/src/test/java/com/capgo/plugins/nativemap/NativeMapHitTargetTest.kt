package com.capgo.plugins.nativemap

import com.capgo.plugins.nativemap.NativeMapSurfaceProducer.HitTarget
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class NativeMapHitTargetTest {
    @Test
    fun picksClosestTargetRegardlessOfDrawOrder() {
        val cluster = HitTarget(20f, 20f, 3, "cluster", null)
        val pin = HitTarget(26f, 0f, 1, "pin", null)
        assertSame(pin, HitTarget.nearest(listOf(cluster, pin), 0f, 0f))
        assertSame(pin, HitTarget.nearest(listOf(pin, cluster), 0f, 0f))
        assertNull(HitTarget.nearest(listOf(pin), 70f, 0f))
        assertNull(HitTarget.nearest(emptyList(), 0f, 0f))
    }
}
