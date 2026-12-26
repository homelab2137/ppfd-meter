package dev.growbox.ppfd

import dev.growbox.ppfd.ui.screens.findPlants
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StoreCatalogueTest {
    @Test
    fun onlyHousePlants() {
        assertEquals(28, PLANTS.size)
        assertTrue(GUIDE_STAGES.isEmpty())
        assertFalse(PLANTS.any { it.hasStages })
        assertEquals(PlantCategory.entries - PlantCategory.STAGED, USED_CATEGORIES)
    }

    @Test
    fun theDefaultAndFirstPlantExist() {
        assertEquals("monstera", PLANTS.first().id)
        assertTrue(LEGACY_PLANT_IDS.all { findPlantById(it) != null })
    }

    @Test
    fun theGuideCannotBeFound() {
        assertEquals(null, findPlantById("cannabis"))
        assertTrue(findPlants("cannabis", null).isEmpty())
        // The snake plant's fibre is "konopie cięciwne" in Polish, but its text is not searched.
        assertTrue(findPlants("konopie", null).isEmpty())
    }
}
