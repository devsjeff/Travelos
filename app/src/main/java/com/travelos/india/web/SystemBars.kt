package com.travelos.india.web

import android.view.View
import android.view.Window
import androidx.core.graphics.ColorUtils
import androidx.core.view.WindowCompat

/**
 * The strips behind the phone's status bar (top) and navigation bar (bottom).
 *
 * The website draws its own top bar and bottom tab bar. These two strips are painted the same colour as those
 * (the page reports them, see shim.js), so the page looks continuous to the very edge of the screen, in every
 * theme and accent colour. The icons in the bars switch between light and dark to stay readable.
 */
class SystemBars(window: Window, private val top: View, private val bottom: View) {

    private val controller = WindowCompat.getInsetsController(window, window.decorView)

    /** The colour of the strip behind the status bar right now (the overlay toolbar uses it too). */
    var topColor: Int = WebConfig.BACKGROUND
        private set

    init {
        setColors(WebConfig.BACKGROUND, WebConfig.BACKGROUND)
    }

    fun setColors(topColor: Int, bottomColor: Int) {
        this.topColor = topColor
        top.setBackgroundColor(topColor)
        bottom.setBackgroundColor(bottomColor)
        controller.isAppearanceLightStatusBars = isLight(topColor)
        controller.isAppearanceLightNavigationBars = isLight(bottomColor)
    }

    /** True for light colours (dark text/icons are readable on them). */
    fun isLight(color: Int): Boolean = ColorUtils.calculateLuminance(color) > 0.5

    /** Heights of the two strips in pixels (status bar / cutout, and navigation bar or keyboard). */
    fun setHeights(topPx: Int, bottomPx: Int) {
        set(top, topPx)
        set(bottom, bottomPx)
    }

    private fun set(v: View, px: Int) {
        val lp = v.layoutParams
        if (lp.height != px) {
            lp.height = px
            v.layoutParams = lp
        }
    }
}
