package dev.growbox.ppfd

import org.junit.Assert.assertEquals
import org.junit.Test

class HomeGuideTest {
    @Test
    fun theStagedGuideLeadsTheCatalogue() {
        assertEquals("cannabis", PLANTS.first().id)
        assertEquals(29, PLANTS.size)
        assertEquals(
            listOf("seedling", "clone", "vegetative", "early_flowering", "late_flowering", "mother"),
            GUIDE_STAGES.map { it.id },
        )
        assertEquals("vegetative", PLANTS.first().defaultStage().id)
        assertEquals(PlantCategory.entries, USED_CATEGORIES)
    }
}
