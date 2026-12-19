package com.capgo.plugins.nativemap

import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.coordinatorlayout.widget.CoordinatorLayout
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class MapContainerLayoutTest {
    @Test
    fun create_usesHostGenerateLayoutParams() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val coordinator = CoordinatorLayout(context)
        val params = MapContainerLayout.createContainerLayoutParams(coordinator, 50, 60, 1, 2)
        assertTrue(params is CoordinatorLayout.LayoutParams)
        val margin = params as ViewGroup.MarginLayoutParams
        assertEquals(50, margin.width)
        assertEquals(60, margin.height)
        assertEquals(1, margin.leftMargin)
        assertEquals(2, margin.topMargin)
    }

    @Test
    fun update_doesNotAssignFrameLayoutParamsToCoordinatorLayoutChild() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val coordinator = CoordinatorLayout(context)
        val container = FrameLayout(context)
        val initial = MapContainerLayout.createContainerLayoutParams(coordinator, 100, 200, 5, 10)
        coordinator.addView(container, initial)

        MapContainerLayout.updateContainerLayoutParams(container, coordinator, 300, 400, 20, 30)

        assertTrue(container.layoutParams is CoordinatorLayout.LayoutParams)
        val margin = container.layoutParams as ViewGroup.MarginLayoutParams
        assertEquals(300, margin.width)
        assertEquals(400, margin.height)
        assertEquals(20, margin.leftMargin)
        assertEquals(30, margin.topMargin)

        coordinator.measure(
            View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY),
        )
    }
}