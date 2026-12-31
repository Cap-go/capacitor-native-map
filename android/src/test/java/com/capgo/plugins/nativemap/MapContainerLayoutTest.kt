@file:Suppress("DEPRECATION") // AbsoluteLayout exercises a host without margin support.

package com.capgo.plugins.nativemap

import android.content.Context
import android.view.View
import android.view.ViewGroup
import android.widget.AbsoluteLayout
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.RelativeLayout
import androidx.coordinatorlayout.widget.CoordinatorLayout
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class MapContainerLayoutTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun create_returnsCoordinatorLayoutParamsForCoordinatorHost() {
        val params = MapContainerLayout.createContainerLayoutParams(CoordinatorLayout(context), 50, 60, 1, 2)
        assertTrue(params is CoordinatorLayout.LayoutParams)
        params as CoordinatorLayout.LayoutParams
        assertEquals(50, params.width)
        assertEquals(60, params.height)
        assertEquals(1, params.leftMargin)
        assertEquals(2, params.topMargin)
    }

    @Test
    fun update_preservesCoordinatorLayoutParams() = checkResize(CoordinatorLayout(context))

    @Test
    fun update_preservesFrameLayoutParams() = checkResize(FrameLayout(context))

    @Test
    fun update_preservesLinearLayoutParams() = checkResize(LinearLayout(context))

    @Test
    fun update_preservesRelativeLayoutParams() = checkResize(RelativeLayout(context))

    @Test
    fun update_preservesAbsoluteLayoutCoordinatesWithoutMargins() {
        val host = AbsoluteLayout(context)
        val child = attach(host)
        val params = child.layoutParams as AbsoluteLayout.LayoutParams
        params.x = 7
        params.y = 11

        resizeAndLayout(host, child)

        assertSame(params, child.layoutParams)
        assertBounds(child, 7, 11)
    }

    @Test
    fun update_replacesIncompatibleFrameLayoutParamsOnCoordinatorChild() {
        val host = CoordinatorLayout(context)
        val child = attach(host)
        child.layoutParams = FrameLayout.LayoutParams(100, 200)

        resizeAndLayout(host, child)

        assertTrue(child.layoutParams is CoordinatorLayout.LayoutParams)
        assertBounds(child, 20, 30)
    }

    private fun checkResize(host: ViewGroup) {
        val child = attach(host)
        val params = child.layoutParams

        resizeAndLayout(host, child)

        assertSame(params, child.layoutParams)
        assertBounds(child, 20, 30)
    }

    private fun attach(host: ViewGroup): FrameLayout {
        val child = FrameLayout(context)
        host.addView(child, MapContainerLayout.createContainerLayoutParams(host, 100, 200, 5, 10))
        return child
    }

    private fun resizeAndLayout(host: ViewGroup, child: View) {
        MapContainerLayout.updateContainerLayoutParams(child, host, 300, 400, 20, 30)
        val spec = View.MeasureSpec.makeMeasureSpec(800, View.MeasureSpec.EXACTLY)
        host.measure(spec, spec)
        host.layout(0, 0, 800, 800)
    }

    private fun assertBounds(child: View, left: Int, top: Int) {
        assertEquals(left, child.left)
        assertEquals(top, child.top)
        assertEquals(left + 300, child.right)
        assertEquals(top + 400, child.bottom)
    }
}
