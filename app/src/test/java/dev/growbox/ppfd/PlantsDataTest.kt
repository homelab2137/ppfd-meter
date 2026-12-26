package dev.growbox.ppfd

import dev.growbox.ppfd.model.LightNeeds
import dev.growbox.ppfd.model.SourceType
import dev.growbox.ppfd.model.ToxicityLevel
import dev.growbox.ppfd.model.speciesCount
import dev.growbox.ppfd.ui.screens.findPlants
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
        assumeStagedGuide()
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
            assertTrue("${stage.id} has autoflower note", stage.stageNote.isNotBlank())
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
        if (hasStagedGuide) {
            val fallback = findPlantById("cannabis")!!.resolveTarget("non_existent_stage")
            assertEquals("vegetative", fallback.stage?.id)
        }

        val monstera = findPlantById("monstera")!!
        val monsteraTarget = monstera.resolveTarget("vegetative")
        assertNull(monsteraTarget.stage)
        assertEquals(70, monsteraTarget.minPpfd)
        assertEquals(150, monsteraTarget.maxPpfd)
    }

    private val allNeeds: Map<String, LightNeeds> =
        PLANTS.associate { it.id to it.light } + GUIDE_STAGES.associate { it.id to it.light }

    @Test
    fun dailyLightAlwaysFollowsFromPpfdAndHours() {
        val targets = PLANTS.flatMap { plant ->
            if (plant.hasStages) plant.stages.map { plant.resolveTarget(it.id) } else listOf(plant.resolveTarget(null))
        }
        assertEquals(if (hasStagedGuide) 34 else 28, targets.size)
        targets.forEach { target ->
            assertEquals(Math.round(target.minPpfd * target.hours * 0.0036).toInt(), target.minDli)
            assertEquals(Math.round(target.maxPpfd * target.hours * 0.0036).toInt(), target.maxDli)
        }
        if (hasStagedGuide) {
            val cannabis = findPlantById("cannabis")!!
            assertEquals(cannabis.stages.minOf { it.minDli }, cannabis.minDli)
            assertEquals(cannabis.stages.maxOf { it.maxDli }, cannabis.maxDli)
        }
    }

    @Test
    fun everyFigureHasASourceOrAnExplicitMark() {
        allNeeds.forEach { (id, needs) ->
            listOf(needs.min, needs.max, needs.hours).forEach { figure ->
                if (figure.type == SourceType.NONE) {
                    assertNull(id, figure.url)
                } else {
                    assertTrue(id, figure.url!!.startsWith("https://"))
                }
            }
        }
        val unsourced = allNeeds.filterKeys { it != "cannabis" }.flatMap { (id, needs) ->
            listOfNotNull(
                "$id min".takeIf { needs.min.type == SourceType.NONE },
                "$id max".takeIf { needs.max.type == SourceType.NONE },
                "$id hours".takeIf { needs.hours.type == SourceType.NONE },
            )
        }
        val unsourcedStages = setOf(
            "seedling hours", "clone min",
            "vegetative min", "vegetative max", "mother min", "mother max", "mother hours",
            "early_flowering min", "early_flowering max",
            "late_flowering min", "late_flowering max",
        )
        assertEquals(
            setOf("zamiokulkas min", "zamiokulkas max") + if (hasStagedGuide) unsourcedStages else emptySet(),
            unsourced.toSet(),
        )
    }

    @Test
    fun theRangesAreTheSourcedOnes() {
        val expected = mapOf(
            "monstera" to (70 to 150), "fikus_sprezysty" to (70 to 150), "fikus_lirolistny" to (70 to 150),
            "epipremnum" to (40 to 150), "filodendron" to (40 to 150), "zielistka" to (40 to 150),
            "sansewieria" to (40 to 150), "skrzydlokwiat" to (40 to 150), "kalatea" to (30 to 150),
            "aloes" to (150 to 370), "zamiokulkas" to (50 to 150),
            "aglaonema" to (40 to 150), "difenbachia" to (70 to 150), "dracena_obrzezona" to (40 to 150),
            "dracena_wonna" to (40 to 150), "fikus_benjamina" to (70 to 150), "zroslicha" to (40 to 150),
            "peperomia" to (70 to 150), "chamedora" to (40 to 150), "nefrolepis" to (70 to 150),
            "bluszcz" to (70 to 150), "szeflera" to (70 to 150), "grubosz" to (150 to 370),
            "anturium" to (30 to 150), "storczyk" to (30 to 150), "fiolek_afrykanski" to (70 to 150),
            "hoja" to (70 to 150), "aspidistra" to (40 to 150),
        )
        val expectedStages = mapOf(
            "seedling" to (100 to 250),
            "clone" to (150 to 250), "vegetative" to (300 to 600), "mother" to (250 to 400),
            "early_flowering" to (600 to 850), "late_flowering" to (700 to 950), "cannabis" to (100 to 950),
        )
        assertEquals(expected + if (hasStagedGuide) expectedStages else emptyMap(), allNeeds.mapValues { it.value.min.value to it.value.max.value })
    }

    @Test
    fun categoriesFollowTheRanges() {
        fun of(category: PlantCategory) = PLANTS.filter { it.category == category }.map { it.id }.toSet()

        assertEquals(if (hasStagedGuide) setOf("cannabis") else emptySet(), of(PlantCategory.STAGED))
        assertEquals(
            setOf(
                "monstera", "fikus_sprezysty", "fikus_lirolistny", "difenbachia", "fikus_benjamina", "peperomia",
                "nefrolepis", "bluszcz", "szeflera", "fiolek_afrykanski", "hoja",
            ),
            of(PlantCategory.MEDIUM_LIGHT),
        )
        assertEquals(setOf("aloes", "grubosz"), of(PlantCategory.HIGH_LIGHT))
        assertEquals(
            setOf(
                "epipremnum", "filodendron", "zielistka", "sansewieria", "zamiokulkas", "skrzydlokwiat", "kalatea",
                "aglaonema", "dracena_obrzezona", "dracena_wonna", "zroslicha", "chamedora", "anturium",
                "storczyk", "aspidistra",
            ),
            of(PlantCategory.LOW_LIGHT),
        )
    }

    @Test
    fun anUnknownToxicityAlwaysComesWithANote() {
        PLANTS.filter { ToxicityLevel.UNKNOWN in listOf(it.toxicity.cats, it.toxicity.dogs) }.forEach { plant ->
            assertTrue(plant.id, !plant.toxicity.note.isNullOrBlank())
        }
    }

    @Test
    fun everyPlantSaysWhatItDoesToCatsAndDogs() {
        val expected = PLANTS.associate { it.id to ToxicityLevel.TOXIC } + mapOf(
            "kalatea" to ToxicityLevel.NOT_TOXIC,
            "zielistka" to ToxicityLevel.NOT_TOXIC,
            "peperomia" to ToxicityLevel.NOT_TOXIC,
            "chamedora" to ToxicityLevel.NOT_TOXIC,
            "nefrolepis" to ToxicityLevel.NOT_TOXIC,
            "storczyk" to ToxicityLevel.NOT_TOXIC,
            "fiolek_afrykanski" to ToxicityLevel.NOT_TOXIC,
            "hoja" to ToxicityLevel.NOT_TOXIC,
            "aspidistra" to ToxicityLevel.NOT_TOXIC,
            "zamiokulkas" to ToxicityLevel.UNKNOWN,
        )
        PLANTS.forEach { plant ->
            assertEquals(plant.id, expected[plant.id], plant.toxicity.cats)
            assertEquals(plant.id, expected[plant.id], plant.toxicity.dogs)
            assertEquals(plant.id, plant.toxicity.cats == ToxicityLevel.UNKNOWN, plant.toxicity.sourceUrl == null)
        }
        assertTrue("haworsja nie" in findPlantById("aloes")!!.toxicity.note!!)
    }

    @Test
    fun newPlantsHaveLightToxicityCareAndSynonyms() {
        val added = PLANTS.takeLast(17)
        assertEquals("aglaonema", added.first().id)
        assertEquals("aspidistra", added.last().id)
        added.forEach { plant ->
            assertEquals(plant.id, if (plant.id == "fiolek_afrykanski") 16 else 12, plant.hours)
            listOf(plant.light.min, plant.light.max).forEach { assertEquals(plant.id, SourceType.CONVERTED, it.type) }
            assertTrue(plant.id, plant.synonyms.isNotEmpty())
        }
    }

    @Test
    fun everyHousePlantCareTextNamesItsSources() {
        PLANTS.filterNot { it.hasStages }.forEach { plant ->
            assertTrue(plant.id, plant.summary.isNotBlank() && plant.summarySources.isNotEmpty())
            plant.care.forEach { note ->
                assertTrue("${plant.id} ${note.title}", note.sources.isNotEmpty())
                assertTrue(note.sources.all { it.startsWith("https://") })
            }
            // Only the aspidistra pages say nothing about indoor air.
            assertEquals(plant.id, plant.id != "aspidistra", plant.care.any { it.kind == CareKind.AIR })
        }
    }

    @Test
    fun plantsAreFoundByPolishSynonyms() {
        fun ids(query: String) = findPlants(query, null).map { it.id }

        PLANTS.forEach { plant ->
            plant.synonyms.forEach { assertTrue("${plant.id}: $it", plant.id in ids(it.uppercase())) }
        }
        assertEquals(listOf("fiolek_afrykanski"), ids("sępolia"))
        assertEquals(listOf("chamedora"), ids("palma koralowa"))
        assertEquals(listOf("aloes"), ids("haworsja"))
        listOf("chińska zieleń", "flamingowy kwiat", "pieprzówka", "palma salonowa", "paproć domowa")
            .forEach { assertTrue(it, ids(it).isEmpty()) }
    }

    @Test
    fun theSpeciesCountUsesThePolishPlural() {
        assertEquals(if (hasStagedGuide) 29 else 28, PLANTS.size)
        assertEquals(
            listOf("1 gatunek", "2 gatunki", "5 gatunków", "12 gatunków", "22 gatunki", "29 gatunków", "112 gatunków"),
            listOf(1, 2, 5, 12, 22, 29, 112).map(::speciesCount),
        )
    }

    @Test
    fun theReworkedNotesReadAsAsked() {
        val orchid = findPlantById("storczyk")!!.care.single { it.kind == CareKind.WATER }
        assertTrue(orchid.body.startsWith("Podlewaj zwykle raz w tygodniu"))
        assertTrue(findPlantById("fikus_sprezysty")!!.toxicity.note!!.startsWith("Źródło ocenia fikusa benjamina"))
        assertTrue("cieniu" in findPlantById("kalatea")!!.light.note!!)
    }
}
