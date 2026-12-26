package dev.growbox.ppfd

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import dev.growbox.ppfd.model.PlantPages
import dev.growbox.ppfd.ui.components.decodePhoto
import java.io.IOException
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

/** The sizes and files that once kept the decoder halving for ever. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PhotoDecodeTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val file = PlantPages.get(context, "monstera")!!.photos.first().file

    private fun decode(width: Int, height: Int) = decodePhoto(context.assets, file, width, height)

    @Test(timeout = 60_000)
    fun nothingToFillGivesNoPicture() {
        assertNull(decode(0, 0))
        assertNull(decode(-150, -150))
        assertNull(decode(0, -1))
    }

    @Test(timeout = 60_000)
    fun oneUsableSizeStillGivesAPicture() {
        assertNotNull(decode(0, 150))
        assertNotNull(decode(150, -1))
        assertNotNull(decode(1, 1))
    }

    @Test(timeout = 60_000)
    fun aFileThatIsNotAPictureGivesNone() {
        assertNull(decodePhoto(150, 150) { "not a picture".byteInputStream() })
        assertNull(decodePhoto(150, 150) { ByteArray(0).inputStream() })
        assertNull(decodePhoto(0, 0) { "not a picture".byteInputStream() })
        assertNull(decodePhoto(150, 150) { throw IOException("unreadable") })
    }
}
