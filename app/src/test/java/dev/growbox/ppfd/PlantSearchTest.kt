package dev.growbox.ppfd

import dev.growbox.ppfd.ui.screens.findPlants
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlantSearchTest {
    private fun ids(query: String, category: PlantCategory? = null) = findPlants(query, category).map { it.id }

    @Test
    fun diacriticsAndCaseDoNotMatterInEitherDirection() {
        val expected = ids("Skrzydłokwiat")
        assertTrue(expected.isNotEmpty())
        for (query in listOf("skrzydlokwiat", "SKRZYDLOKWIAT", "SKRZYDŁOKWIAT", "  skrzydłOkwiat ")) {
            assertEquals(query, expected, ids(query))
        }
        // Diacritics typed where the text has none.
        assertEquals(ids("monstera"), ids("Mónstęra"))
    }

    @Test
    fun everyPlantIsFoundByItsNameWithoutDiacritics() {
        val plain = "ąćęłńóśźż".zip("acelnoszz").toMap()
        for (plant in PLANTS) {
            val typed = plant.name.lowercase().map { plain[it] ?: it }.joinToString("")
            assertTrue(typed, plant.id in ids(typed))
        }
    }

    @Test
    fun synonymsAreFoundWithoutDiacritics() {
        assertEquals(listOf("nefrolepis"), ids("paproc bostonska"))
        assertEquals(listOf("fiolek_afrykanski"), ids("sepolia"))
        assertEquals(listOf("aspidistra"), ids("zelazny lisc"))
    }
}
