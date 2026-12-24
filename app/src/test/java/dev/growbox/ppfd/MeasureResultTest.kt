package dev.growbox.ppfd

import dev.growbox.ppfd.model.LightMode
import dev.growbox.ppfd.model.MeasureResult
import dev.growbox.ppfd.model.Measurement
import dev.growbox.ppfd.model.RESULT_MAX_AGE_MS
import dev.growbox.ppfd.model.ResultIcon
import dev.growbox.ppfd.model.ResultTone
import dev.growbox.ppfd.model.addRecent
import dev.growbox.ppfd.model.measureResult
import dev.growbox.ppfd.model.parseRecents
import dev.growbox.ppfd.model.recentLabel
import dev.growbox.ppfd.model.scaleMarker
import java.util.Calendar
import java.util.GregorianCalendar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MeasureResultTest {
    /** A plant that wants 150–300 over 12 hours; with a factor of 0.01, lux / 100 is the PPFD. */
    private fun judge(
        ppfd: Int,
        mode: LightMode = LightMode.WINDOW,
        saturated: Boolean = false,
        hours: Int = 12,
    ): MeasureResult = measureResult(ppfd * 100f, saturated, mode, 0.01, 150, 300, 12, hours)

    private fun assertAnswer(result: MeasureResult, headline: String, advice: String) {
        assertEquals(headline, result.headline)
        assertEquals(advice, result.advice)
    }

    @Test
    fun windowAnswers() {
        assertAnswer(
            judge(50),
            "Teraz za ciemno dla tej rośliny",
            "Przysuń ją bliżej okna i zmierz jeszcze raz.",
        )
        assertAnswer(
            judge(100),
            "Teraz trochę za ciemno dla tej rośliny",
            "Przysuń ją bliżej okna i zmierz jeszcze raz.",
        )
        assertAnswer(
            judge(200),
            "Teraz światła jest w sam raz",
            "Na razie nic nie zmieniaj. Sprawdź też o innej porze dnia.",
        )
        listOf(judge(301), judge(350), judge(900)).forEach {
            assertAnswer(
                it,
                "Teraz światła jest pod dostatkiem",
                "Nie musisz jej przestawiać. Odsuń ją od okna, jeśli liście bledną lub brązowieją.",
            )
            assertEquals(ResultTone.GOOD, it.tone)
            assertTrue(it.marker!! > 2 / 3f)
        }
        assertEquals(listOf("Szacunek. Dotyczy tej chwili, nie całego dnia."), judge(200).notes)
    }

    @Test
    fun lampAnswers() {
        assertAnswer(
            judge(50, LightMode.LAMP),
            "Za ciemno dla tej rośliny",
            "Przysuń lampę bliżej rośliny i zmierz jeszcze raz.",
        )
        assertEquals("Trochę za ciemno dla tej rośliny", judge(100, LightMode.LAMP).headline)
        assertAnswer(
            judge(200, LightMode.LAMP),
            "Światła jest w sam raz",
            "Zostaw lampę tam, gdzie jest, i świeć 12 h na dobę.",
        )
        listOf(judge(350, LightMode.LAMP), judge(900, LightMode.LAMP)).forEach {
            assertAnswer(it, "Światła jest więcej, niż potrzeba", "Możesz odsunąć lampę albo ją przyciemnić.")
            assertEquals(ResultTone.GOOD, it.tone)
            assertTrue(it.marker!! > 2 / 3f)
        }
        assertEquals(
            listOf("Szacunek z czujnika telefonu, dla miejsca pomiaru."),
            judge(200, LightMode.LAMP).notes,
        )
    }

    @Test
    fun aShorterLampDayAsksForMoreLightOrMoreHours() {
        val result = judge(100, LightMode.LAMP, hours = 10)

        assertEquals("Przysuń lampę bliżej albo świeć 12 h na dobę.", result.advice)
        assertEquals(180, result.target.minPpfd)
    }

    @Test
    fun tooFewLampHoursComeBeforeAnyVerdict() {
        val result = judge(200, LightMode.LAMP, hours = 2)

        assertAnswer(
            result,
            "Lampa świeci za krótko dla tej rośliny",
            "Ustaw 12 h na dobę i zmierz jeszcze raz.",
        )
        assertEquals(ResultIcon.CLOCK, result.icon)
        assertNull(result.marker)
    }

    @Test
    fun aWindowDoesNotCareAboutLampHours() {
        assertEquals("Teraz światła jest w sam raz", judge(200, hours = 2).headline)
    }

    @Test
    fun atTheSensorMaximumOnlyAClearlyBrightReadingIsJudged() {
        val bright = judge(400, saturated = true)
        assertEquals("Teraz światła jest pod dostatkiem", bright.headline)
        assertEquals(ResultTone.GOOD, bright.tone)
        assertTrue("Czujnik jest na maksimum, światła może być dużo więcej." in bright.notes)
        assertEquals("Światła jest więcej, niż potrzeba", judge(400, LightMode.LAMP, saturated = true).headline)

        val unknown = judge(200, saturated = true)
        assertAnswer(
            unknown,
            "Nie da się ocenić: czujnik jest na maksimum",
            "Światła może być dużo więcej, niż pokazuje ten telefon.",
        )
        assertNull(unknown.marker)
        assertFalse(unknown.notes.any { it.startsWith("Czujnik") })
    }

    @Test
    fun theScaleHasThreeEqualParts() {
        assertEquals(0f, scaleMarker(0.0, 150, 300), 0.001f)
        assertEquals(1 / 6f, scaleMarker(75.0, 150, 300), 0.001f)
        assertEquals(1 / 3f, scaleMarker(150.0, 150, 300), 0.001f)
        assertEquals(0.5f, scaleMarker(225.0, 150, 300), 0.001f)
        assertEquals(2 / 3f, scaleMarker(300.0, 150, 300), 0.001f)
        assertEquals(1f, scaleMarker(5_000.0, 150, 300), 0.001f)
        assertEquals(0.5f, scaleMarker(300.0, 300, 300), 0.001f)
    }

    @Test
    fun aResultExpires() {
        val held = Measurement.Held(100f, saturated = false, early = false, atMs = 1_000)

        assertTrue(held.isCurrent(1_000 + RESULT_MAX_AGE_MS))
        assertFalse(held.isCurrent(1_001 + RESULT_MAX_AGE_MS))
        // The clock starts again after a reboot, so a time in the future is old too.
        assertFalse(held.isCurrent(500))
    }

    @Test
    fun recentPlantsAreNewestFirstWithoutRepeats() {
        var stored = addRecent(null, "monstera", 1)
        stored = addRecent(stored, "aloes", 2)
        stored = addRecent(stored, "monstera", 3)
        stored = addRecent(stored, "kalatea", 4)
        stored = addRecent(stored, "zielistka", 5)

        assertEquals(listOf("zielistka", "kalatea", "monstera"), parseRecents(stored).map { it.plantId })
        assertEquals(emptyList<String>(), parseRecents("rubbish,also:bad").map { it.plantId })
    }

    @Test
    fun recentPlantsSayWhenTheyWereMeasured() {
        fun at(day: Int, hour: Int) = GregorianCalendar(2026, Calendar.MARCH, day, hour, 0).timeInMillis
        val now = at(5, 12)

        assertEquals("przed chwilą", recentLabel(now - 60_000, now))
        assertEquals("dziś", recentLabel(at(5, 8), now))
        assertEquals("wczoraj", recentLabel(at(4, 23), now))
        assertEquals("01.03", recentLabel(at(1, 12), now))
    }
}
