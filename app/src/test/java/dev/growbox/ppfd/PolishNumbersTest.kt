package dev.growbox.ppfd

import dev.growbox.ppfd.model.formatPl
import dev.growbox.ppfd.model.parseDecimal
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PolishNumbersTest {
    @Test
    fun decimalsUseACommaWhateverThePhoneLanguageIs() {
        val before = Locale.getDefault()
        try {
            for (tag in listOf("en-US", "de-CH", "ar-EG")) {
                Locale.setDefault(Locale.forLanguageTag(tag))
                assertEquals("8,6 i 0,0185 i 12000", formatPl("%.1f i %.4f i %.0f", 8.64, 0.0185, 12_000.0))
            }
        } finally {
            Locale.setDefault(before)
        }
    }

    @Test
    fun numberFieldsTakeACommaAndADot() {
        assertEquals(200.5, parseDecimal(" 200,5 ")!!, 0.0)
        assertEquals(200.5, parseDecimal("200.5")!!, 0.0)
        assertNull(parseDecimal("1,2,3"))
        assertNull(parseDecimal(""))
    }
}
