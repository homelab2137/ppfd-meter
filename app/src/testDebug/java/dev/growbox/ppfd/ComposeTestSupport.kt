package dev.growbox.ppfd

import android.app.Activity
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.test.core.app.ApplicationProvider
import dev.growbox.ppfd.model.PlantPages
import kotlin.math.abs
import kotlin.math.roundToInt

/** A screen tall enough that a whole screen is composed and clickable without scrolling. */
const val TALL_SCREEN = "w411dp-h2400dp"

/**
 * The app reads plant pages on a background thread that the compose rule does not wait for. A screen
 * test that looks at a page reads them all first, so the page is there on the first frame.
 */
fun readAllPlantPages() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    PLANTS.forEach { PlantPages.get(context, it.id) }
}

/**
 * Number of pixels of this colour (with a little tolerance) drawn inside the node. The window is
 * drawn into a bitmap directly, because captureToImage never gets a frame under Robolectric.
 */
fun SemanticsNodeInteraction.pixelsOf(activity: Activity, color: Color): Int {
    val bounds = fetchSemanticsNode().boundsInWindow
    val view = activity.findViewById<View>(android.R.id.content)
    val window = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
    view.draw(Canvas(window))
    val width = bounds.width.roundToInt()
    val height = bounds.height.roundToInt()
    val pixels = IntArray(width * height)
    window.getPixels(pixels, 0, width, bounds.left.roundToInt(), bounds.top.roundToInt(), width, height)
    val wanted = color.toArgb()
    fun channel(value: Int, shift: Int) = (value shr shift) and 0xFF
    return pixels.count { pixel ->
        listOf(0, 8, 16).all { abs(channel(pixel, it) - channel(wanted, it)) <= 3 }
    }
}
