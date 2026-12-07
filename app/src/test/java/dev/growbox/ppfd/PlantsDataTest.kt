package dev.growbox.ppfd

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlantsDataTest {

    @Test
    fun allPlantsHaveUniqueIdsAndValidRanges() {
        val ids = PLANTS.map { it.id }
        assertEquals(ids.size, ids.toSet().size)

        PLANTS.forEach { plant ->
            assertTrue("Plant ${plant.id} minPpfd > 0", plant.minPpfd > 0)
            assertTrue("Plant ${plant.id} maxPpfd > minPpfd", plant.maxPpfd > plant.minPpfd)
            assertTrue("Plant ${plant.id} hours in 1..24", plant.hours in 1..24)
            assertTrue("Plant ${plant.id} maxDli >= minDli", plant.maxDli >= plant.minDli)
            if (!plant.hasStages) {
                assertTrue("Plant ${plant.id} has care notes", plant.care.isNotEmpty())
            }
        }
    }

    @Test
    fun legacyPlantIdsAllExist() {
        assertEquals(11, LEGACY_PLANT_IDS.size)
        LEGACY_PLANT_IDS.forEach { legacyId ->
            assertNotNull("Legacy plant $legacyId must exist", findPlantById(legacyId))
        }
    }

    @Test
    fun cannabisHasAllExpectedGrowthStagesWithValidHorticulturalRanges() {
        val cannabis = findPlantById("cannabis")
        assertNotNull(cannabis)
        assertTrue(cannabis!!.hasStages)

        val expectedIds = listOf(
            "seedling",
            "clone",
            "vegetative",
            "early_flowering",
            "late_flowering",
            "mother",
        )
        assertEquals(expectedIds, cannabis.stages.map { it.id })

        cannabis.stages.forEach { stage ->
            assertTrue("${stage.id} minPpfd > 0", stage.minPpfd > 0)
            assertTrue("${stage.id} maxPpfd > minPpfd", stage.maxPpfd > stage.minPpfd)
            assertTrue("${stage.id} maxPpfd <= 1000 without CO2", stage.maxPpfd <= 1000)
            assertTrue("${stage.id} minDli > 0", stage.minDli > 0)
            assertTrue("${stage.id} maxDli > minDli", stage.maxDli > stage.minDli)
            assertTrue("${stage.id} has autoflower note", stage.autoflowerNote.isNotBlank())
            assertTrue("${stage.id} has light distance note", stage.care.any { it.kind == CareKind.DISTANCE })
            assertTrue("${stage.id} has too-low light signs", stage.care.any { it.kind == CareKind.TOO_LOW })
            assertTrue("${stage.id} has too-high light signs", stage.care.any { it.kind == CareKind.TOO_HIGH })
        }

        // Verify Polish horticultural terminology: seedling = Siewka, clone = Klon
        assertEquals("Siewka", cannabis.resolveTarget("seedling").stage?.shortLabel)
        assertEquals("Siewka / kiełkowanie", cannabis.resolveTarget("seedling").stage?.name)
        assertEquals("Klon", cannabis.resolveTarget("clone").stage?.shortLabel)

        // Verify photoperiods match standard veg (18/6) and flower (12/12)
        assertEquals("18/6", cannabis.resolveTarget("vegetative").photoperiod)
        assertEquals(18, cannabis.resolveTarget("vegetative").hours)
        assertEquals("12/12", cannabis.resolveTarget("early_flowering").photoperiod)
        assertEquals(12, cannabis.resolveTarget("early_flowering").hours)
        assertEquals("12/12", cannabis.resolveTarget("late_flowering").photoperiod)
        assertEquals(12, cannabis.resolveTarget("late_flowering").hours)
    }

    @Test
    fun resolveTargetFallsBackGracefully() {
        val cannabis = findPlantById("cannabis")!!
        val fallback = cannabis.resolveTarget("non_existent_stage")
        assertEquals("vegetative", fallback.stage?.id)

        val monstera = findPlantById("monstera")!!
        val monsteraTarget = monstera.resolveTarget("vegetative")
        assertNull(monsteraTarget.stage)
        assertEquals(150, monsteraTarget.minPpfd)
        assertEquals(300, monsteraTarget.maxPpfd)
    }
}
