package dev.growbox.ppfd.ui.components

import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import dev.growbox.ppfd.model.PHOTO_DIR
import java.io.InputStream
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Decoded photos, so scrolling back does not read them again. An eighth of the app's memory. */
private val photoCache = object : LruCache<String, Bitmap>((Runtime.getRuntime().maxMemory() / 8 / 1024).toInt()) {
    override fun sizeOf(key: String, value: Bitmap) = value.allocationByteCount / 1024
}

/**
 * The bitmap no wider than needed to fill [widthPx] by [heightPx] with a crop. Null where there is
 * nothing to fill (neither size above zero) or the file is missing or not a picture.
 */
internal fun decodePhoto(assets: AssetManager, file: String, widthPx: Int, heightPx: Int): Bitmap? =
    decodePhoto(widthPx, heightPx) { assets.open("$PHOTO_DIR/$file") }

/** [open] is called once for the picture's size and once for the picture. */
internal fun decodePhoto(widthPx: Int, heightPx: Int, open: () -> InputStream): Bitmap? = runCatching {
    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    open().use { BitmapFactory.decodeStream(it, null, options) }
    // An unreadable picture leaves both at -1.
    if (options.outWidth <= 0 || options.outHeight <= 0) return null
    val scale = maxOf(widthPx.toFloat() / options.outWidth, heightPx.toFloat() / options.outHeight)
    // At zero or below, halving would never catch up.
    if (scale <= 0f) return null
    var sample = 1
    while (scale * sample * 2 <= 1f) sample *= 2
    options.inJustDecodeBounds = false
    options.inSampleSize = sample
    // The sample size only halves; the density pair takes it the rest of the way down.
    if (scale * sample < 1f) {
        options.inScaled = true
        options.inDensity = 10_000
        options.inTargetDensity = (10_000 * scale * sample).roundToInt()
    }
    open().use { BitmapFactory.decodeStream(it, null, options) }
}.getOrNull()

/**
 * A bundled photo, decoded off the main thread at the size it is shown. It fills [modifier], which must
 * give it a size; until the picture is there, the space is a plain surface. What the picture shows is for
 * the caller to say on [modifier].
 */
@Composable
fun AssetPhoto(
    file: String,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    alignment: Alignment = Alignment.Center,
) {
    val assets = LocalContext.current.assets
    BoxWithConstraints(modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh)) {
        val width = constraints.maxWidth
        val height = if (constraints.hasBoundedHeight) constraints.maxHeight else width
        val cacheKey = "$file ${width}x$height"
        key(cacheKey) {
            val bitmap by produceState(photoCache.get(cacheKey)) {
                if (value == null) {
                    value = withContext(Dispatchers.IO) {
                        decodePhoto(assets, file, width, height)?.also { photoCache.put(cacheKey, it) }
                    }
                }
            }
            bitmap?.let {
                Image(
                    it.asImageBitmap(),
                    contentDescription = null,
                    Modifier.fillMaxSize(),
                    alignment = alignment,
                    contentScale = contentScale,
                )
            } ?: Box(Modifier.fillMaxSize())
        }
    }
}
