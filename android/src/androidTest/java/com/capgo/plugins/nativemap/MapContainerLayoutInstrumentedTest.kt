package com.capgo.plugins.nativemap

import android.content.Context
import android.view.View
import android.widget.FrameLayout
import androidx.coordinatorlayout.widget.CoordinatorLayout
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MapContainerLayoutInstrumentedTest {
    @Test
    fun resize_positionsContainerInCoordinatorAndFrameHosts() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val spec = View.MeasureSpec.makeMeasureSpec(800, View.MeasureSpec.EXACTLY)
            for (host in listOf(CoordinatorLayout(context), FrameLayout(context))) {
                val child = FrameLayout(context)
                host.addView(child, MapContainerLayout.createContainerLayoutParams(host, 100, 200, 5, 10))

                MapContainerLayout.updateContainerLayoutParams(child, host, 300, 400, 20, 30)
                host.measure(spec, spec)
                host.layout(0, 0, 800, 800)

                assertEquals(20, child.left)
                assertEquals(30, child.top)
                assertEquals(320, child.right)
                assertEquals(430, child.bottom)
            }
        }
    }
}
