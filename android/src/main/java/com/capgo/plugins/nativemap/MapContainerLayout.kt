package com.capgo.plugins.nativemap

import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.coordinatorlayout.widget.CoordinatorLayout

/**
 * Layout helpers for the map container [FrameLayout] attached under Capacitor's bridge
 * (often a [CoordinatorLayout]). [ViewGroup.addView] converts [FrameLayout.LayoutParams],
 * but [View.setLayoutParams] does not.
 */
internal object MapContainerLayout {
    fun createContainerLayoutParams(
        hostParent: ViewGroup,
        widthPx: Int,
        heightPx: Int,
        leftMarginPx: Int,
        topMarginPx: Int,
    ): ViewGroup.LayoutParams {
        val params = marginLayoutParamsForHost(hostParent, widthPx, heightPx)
        applySizeAndMargins(params, widthPx, heightPx, leftMarginPx, topMarginPx)
        return params
    }

    fun updateContainerLayoutParams(
        container: View,
        hostParent: ViewGroup,
        widthPx: Int,
        heightPx: Int,
        leftMarginPx: Int,
        topMarginPx: Int,
    ) {
        val existing = container.layoutParams
        val params =
            if (existing != null && layoutParamsValidForHost(container, existing, hostParent)) {
                existing
            } else {
                marginLayoutParamsForHost(hostParent, widthPx, heightPx)
            }
        applySizeAndMargins(params, widthPx, heightPx, leftMarginPx, topMarginPx)
        container.layoutParams = params
    }

    private fun marginLayoutParamsForHost(
        hostParent: ViewGroup,
        widthPx: Int,
        heightPx: Int,
    ): ViewGroup.MarginLayoutParams {
        return when (hostParent) {
            is CoordinatorLayout -> CoordinatorLayout.LayoutParams(widthPx, heightPx)
            is FrameLayout -> FrameLayout.LayoutParams(widthPx, heightPx)
            else -> ViewGroup.MarginLayoutParams(widthPx, heightPx)
        }
    }

    private fun layoutParamsValidForHost(
        container: View,
        params: ViewGroup.LayoutParams,
        hostParent: ViewGroup,
    ): Boolean {
        return when (hostParent) {
            is CoordinatorLayout -> params is CoordinatorLayout.LayoutParams
            is FrameLayout -> params is FrameLayout.LayoutParams
            else -> container.parent === hostParent || params is ViewGroup.MarginLayoutParams
        }
    }

    private fun applySizeAndMargins(
        params: ViewGroup.LayoutParams,
        widthPx: Int,
        heightPx: Int,
        leftMarginPx: Int,
        topMarginPx: Int,
    ) {
        params.width = widthPx
        params.height = heightPx
        if (params is ViewGroup.MarginLayoutParams) {
            params.leftMargin = leftMarginPx
            params.topMargin = topMarginPx
        }
    }
}
