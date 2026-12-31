package com.capgo.plugins.nativemap

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NativeMapSurfaceCameraTest {
    @Test
    fun cameraNumbersMustBeFinite() {
        for (value in listOf("NaN", "Infinity", "-Infinity", "1e999", "invalid")) {
            assertNull(value.toFiniteDoubleOrNull())
        }
        assertEquals(-122.4194, "-122.4194".toFiniteDoubleOrNull())
        assertEquals(0.0, "0".toFiniteDoubleOrNull())
    }
}
