package dev.growbox.ppfd

import dev.growbox.ppfd.model.Figure
import dev.growbox.ppfd.model.LightMeterMath
import dev.growbox.ppfd.model.LightNeeds
import dev.growbox.ppfd.model.Toxicity
import dev.growbox.ppfd.model.ToxicityLevel
import kotlin.math.roundToInt

enum class PlantCategory(val label: String) {
    /** Plants guided stage by stage; only the flavor's own plants can be of this kind. */
    STAGED(GUIDE_CATEGORY_LABEL),
    MEDIUM_LIGHT("Średnie światło"),
    LOW_LIGHT("Mało światła"),
    HIGH_LIGHT("Dużo światła"),
}

enum class CareKind {
    LIGHT,
    DISTANCE,
    TOO_LOW,
    TOO_HIGH,
    WATER,
    AIR,
    SOIL,
    TIP,
}

data class CareNote(
    val title: String,
    val body: String,
    val kind: CareKind,
    val sources: List<String> = emptyList(),
)

/** A care text and the pages it rests on. */
internal class Sourced(val text: String, val sources: List<String>)

internal fun sourced(text: String, vararg sources: String) = Sourced(text, sources.toList())

/** What the guide says about one house plant. [air] is missing where no source covers it. */
internal class PlantText(
    description: Sourced,
    light: Sourced,
    water: Sourced,
    air: Sourced? = null,
    soil: Sourced,
    tip: Sourced,
) {
    val summary = description.text
    val summarySources = description.sources
    val care = listOfNotNull(
        careNote("Światło", CareKind.LIGHT, light),
        careNote("Woda", CareKind.WATER, water),
        air?.let { careNote("Powietrze i temperatura", CareKind.AIR, it) },
        careNote("Ziemia i nawóz", CareKind.SOIL, soil),
        careNote("Wskazówki", CareKind.TIP, tip),
    )
}

private fun careNote(title: String, kind: CareKind, note: Sourced) = CareNote(title, note.text, kind, note.sources)

/**
 * Single growth phase for multi-stage plants.
 * Target ranges are horticultural values without supplemental CO2.
 */
data class GrowthStage(
    val id: String,
    val name: String,
    val shortLabel: String,
    val subtitle: String,
    val photoperiod: String,
    val light: LightNeeds,
    val lightDistanceHint: String,
    val stageNote: String,
    val care: List<CareNote>,
) {
    val minPpfd: Int get() = light.min.value
    val maxPpfd: Int get() = light.max.value
    val hours: Int get() = light.hours.value
    val minDli: Int get() = dailyLight(minPpfd, hours)
    val maxDli: Int get() = dailyLight(maxPpfd, hours)
}

/**
 * Resolved target specification used uniformly by the live meter, gauge, and detail screen.
 */
data class TargetSpec(
    val minPpfd: Int,
    val maxPpfd: Int,
    val minDli: Int,
    val maxDli: Int,
    val photoperiod: String,
    val hours: Int,
    val light: LightNeeds,
    val lightDistanceHint: String?,
    val stageNote: String?,
    val care: List<CareNote>,
    val stage: GrowthStage?,
)

/**
 * Target PPFD in µmol/m²/s at canopy level: a band for good growth, not a limit of harm.
 * For a plant with stages [light] spans all of them; the meter always uses one stage.
 */
data class Plant(
    val id: String,
    val name: String,
    val latin: String,
    val light: LightNeeds,
    val toxicity: Toxicity,
    val photoperiod: String = "${light.hours.value} h/dobę",
    val summary: String,
    val care: List<CareNote>,
    val stages: List<GrowthStage> = emptyList(),
    val summarySources: List<String> = emptyList(),
    /** Other Polish and trade names the search also finds. */
    val synonyms: List<String> = emptyList(),
) {
    val hasStages: Boolean get() = stages.isNotEmpty()
    val minPpfd: Int get() = light.min.value
    val maxPpfd: Int get() = light.max.value
    val hours: Int get() = light.hours.value
    val minDli: Int get() = stages.minOfOrNull { it.minDli } ?: dailyLight(minPpfd, hours)
    val maxDli: Int get() = stages.maxOfOrNull { it.maxDli } ?: dailyLight(maxPpfd, hours)
    val category: PlantCategory
        get() = when {
            hasStages -> PlantCategory.STAGED
            minPpfd >= HIGH_LIGHT_FROM -> PlantCategory.HIGH_LIGHT
            minPpfd <= LOW_LIGHT_UP_TO -> PlantCategory.LOW_LIGHT
            else -> PlantCategory.MEDIUM_LIGHT
        }

    fun resolveTarget(stageId: String?): TargetSpec {
        if (stages.isEmpty()) {
            return TargetSpec(
                minPpfd = minPpfd,
                maxPpfd = maxPpfd,
                minDli = minDli,
                maxDli = maxDli,
                photoperiod = photoperiod,
                hours = hours,
                light = light,
                lightDistanceHint = null,
                stageNote = null,
                care = care,
                stage = null,
            )
        }
        val stage = stages.firstOrNull { it.id == stageId } ?: defaultStage()
        return TargetSpec(
            minPpfd = stage.minPpfd,
            maxPpfd = stage.maxPpfd,
            minDli = stage.minDli,
            maxDli = stage.maxDli,
            photoperiod = stage.photoperiod,
            hours = stage.hours,
            light = stage.light,
            lightDistanceHint = stage.lightDistanceHint,
            stageNote = stage.stageNote,
            care = stage.care,
            stage = stage,
        )
    }

    fun defaultStage(): GrowthStage =
        stages.firstOrNull { it.id == DEFAULT_STAGE_ID } ?: stages.first()
}

// Plants whose good-growth band starts this low or this high, in µmol/m²/s.
private const val LOW_LIGHT_UP_TO = 50
private const val HIGH_LIGHT_FROM = 150

/** Daily light total in mol/m²/d, always worked out from PPFD and hours. */
private fun dailyLight(ppfd: Int, hours: Int): Int =
    LightMeterMath.calculateDli(ppfd.toDouble(), hours).roundToInt()

// Pages behind the figures below.
internal const val IOWA_SUPPLEMENTAL_LIGHT =
    "https://yardandgarden.extension.iastate.edu/how-to/growing-indoor-plants-under-supplemental-lights/important-considerations-providing-supplemental-light-indoor-plants"
private const val MISSOURI_HOUSEPLANTS =
    "https://web.archive.org/web/20231130204757/https://extension.missouri.edu/publications/g6515"
private const val ASPCA_SWISS_CHEESE_PLANT =
    "https://www.aspca.org/pet-care/animal-poison-control/toxic-and-non-toxic-plants/swiss-cheese-plant"
private const val ASPCA_GOLDEN_POTHOS =
    "https://www.aspca.org/pet-care/animal-poison-control/toxic-and-non-toxic-plants/golden-pothos"
private const val ASPCA_HEARTLEAF_PHILODENDRON =
    "https://www.aspca.org/pet-care/animal-poison-control/toxic-and-non-toxic-plants/heartleaf-philodendron"
private const val ASPCA_INDIAN_RUBBER_PLANT =
    "https://www.aspca.org/pet-care/animal-poison-control/toxic-and-non-toxic-plants/indian-rubber-plant"
private const val ASPCA_WEEPING_FIG =
    "https://www.aspca.org/pet-care/animal-poison-control/toxic-and-non-toxic-plants/weeping-fig"
private const val ASPCA_SNAKE_PLANT =
    "https://www.aspca.org/pet-care/animal-poison-control/toxic-and-non-toxic-plants/snake-plant"
private const val ASPCA_PEACE_LILY =
    "https://www.aspca.org/pet-care/animal-poison-control/toxic-and-non-toxic-plants/peace-lily"
private const val FLORIDA_CALATHEA =
    "https://ask.ifas.ufl.edu/publication/EP285"
private const val ASPCA_CALATHEA =
    "https://www.aspca.org/pet-care/animal-poison-control/toxic-and-non-toxic-plants/calathea"
private const val ASPCA_SPIDER_PLANT =
    "https://www.aspca.org/pet-care/animal-poison-control/toxic-and-non-toxic-plants/spider-plant"
private const val ASPCA_ALOE =
    "https://www.aspca.org/pet-care/animal-poison-control/toxic-and-non-toxic-plants/aloe"
private const val ASPCA_CHINESE_EVERGREEN =
    "https://www.aspca.org/pet-care/animal-poison-control/toxic-and-non-toxic-plants/chinese-evergreen"
private const val ASPCA_DIEFFENBACHIA =
    "https://www.aspca.org/pet-care/animal-poison-control/toxic-and-non-toxic-plants/dieffenbachia"
private const val ASPCA_DRACAENA =
    "https://www.aspca.org/pet-care/animal-poison-control/toxic-and-non-toxic-plants/dracaena"
private const val ASPCA_CORN_PLANT =
    "https://www.aspca.org/pet-care/animal-poison-control/toxic-and-non-toxic-plants/corn-plant"
private const val ASPCA_FIG =
    "https://www.aspca.org/pet-care/animal-poison-control/toxic-and-non-toxic-plants/fig"
private const val ASPCA_ARROWHEAD_VINE =
    "https://www.aspca.org/pet-care/animal-poison-control/toxic-and-non-toxic-plants/arrow-head-vine"
private const val ASPCA_BABY_RUBBER_PLANT =
    "https://www.aspca.org/pet-care/animal-poison-control/toxic-and-non-toxic-plants/baby-rubber-plant"
private const val ASPCA_PARLOR_PALM =
    "https://www.aspca.org/pet-care/animal-poison-control/toxic-and-non-toxic-plants/parlor-palm"
private const val ASPCA_BOSTON_FERN =
    "https://www.aspca.org/pet-care/animal-poison-control/toxic-and-non-toxic-plants/boston-fern"
private const val ASPCA_ENGLISH_IVY =
    "https://www.aspca.org/pet-care/animal-poison-control/toxic-and-non-toxic-plants/english-ivy"
private const val ASPCA_SCHEFFLERA =
    "https://www.aspca.org/pet-care/animal-poison-control/toxic-and-non-toxic-plants/schefflera"
private const val ASPCA_JADE_PLANT =
    "https://www.aspca.org/pet-care/animal-poison-control/toxic-and-non-toxic-plants/jade-plant"
private const val ASPCA_FLAMINGO_FLOWER =
    "https://www.aspca.org/pet-care/animal-poison-control/toxic-and-non-toxic-plants/flamingo-flower"
private const val ASPCA_PHALAENOPSIS =
    "https://www.aspca.org/pet-care/animal-poison-control/toxic-and-non-toxic-plants/phalaenopsis-orchid"
private const val ASPCA_AFRICAN_VIOLET =
    "https://www.aspca.org/pet-care/animal-poison-control/toxic-and-non-toxic-plants/african-violet"
private const val ASPCA_WAX_PLANT =
    "https://www.aspca.org/pet-care/animal-poison-control/toxic-and-non-toxic-plants/wax-plant"
private const val ASPCA_CAST_IRON_PLANT =
    "https://www.aspca.org/pet-care/animal-poison-control/toxic-and-non-toxic-plants/cast-iron-plant"
private const val TENNESSEE_LIGHT =
    "https://uthort.tennessee.edu/wp-content/uploads/sites/228/2023/11/W1128A.pdf"

internal val HOUSEPLANT_HOURS = Figure.direct(12, IOWA_SUPPLEMENTAL_LIGHT)

/** A house plant range with the general advice on hours. */
private fun houseplantLight(min: Figure, max: Figure) = LightNeeds(min, max, HOUSEPLANT_HOURS)

/** A range with both bounds converted from the Missouri light classes. */
private fun missouriLight(min: Int, max: Int) = houseplantLight(
    Figure.converted(min, MISSOURI_HOUSEPLANTS),
    Figure.converted(max, MISSOURI_HOUSEPLANTS),
)

private fun succulentLight() = houseplantLight(
    min = Figure.converted(150, MISSOURI_HOUSEPLANTS),
    max = Figure.converted(370, IOWA_SUPPLEMENTAL_LIGHT),
)

/** Flowering plants whose lower bound comes from the Tennessee foot-candle list. */
private fun floweringShadeLight() = houseplantLight(
    min = Figure.converted(30, TENNESSEE_LIGHT),
    max = Figure.converted(150, MISSOURI_HOUSEPLANTS),
)

private fun housePlant(
    id: String,
    name: String,
    latin: String,
    light: LightNeeds,
    toxicity: Toxicity,
    text: PlantText,
    synonyms: List<String> = emptyList(),
) = Plant(
    id = id,
    name = name,
    latin = latin,
    light = light,
    toxicity = toxicity,
    summary = text.summary,
    care = text.care,
    summarySources = text.summarySources,
    synonyms = synonyms,
)

private fun toxicToPets(sourceUrl: String, note: String? = null) =
    Toxicity(ToxicityLevel.TOXIC, ToxicityLevel.TOXIC, sourceUrl, note)

private fun safeForPets(sourceUrl: String, note: String? = null) =
    Toxicity(ToxicityLevel.NOT_TOXIC, ToxicityLevel.NOT_TOXIC, sourceUrl, note)

/**
 * Legacy order of the original 11 houseplants so existing SharedPreferences
 * `plant` integer indices migrate cleanly on upgrade.
 */
val LEGACY_PLANT_IDS: List<String> = listOf(
    "monstera",
    "epipremnum",
    "filodendron",
    "fikus_sprezysty",
    "fikus_lirolistny",
    "sansewieria",
    "zamiokulkas",
    "skrzydlokwiat",
    "kalatea",
    "zielistka",
    "aloes",
)

val PLANTS: List<Plant> = GUIDE_PLANTS + listOf(
    housePlant(
        id = "monstera",
        name = "Monstera",
        latin = "Monstera deliciosa",
        light = missouriLight(70, 150),
        toxicity = toxicToPets(ASPCA_SWISS_CHEESE_PLANT),
        text = MONSTERA_TEXT,
    ),
    housePlant(
        id = "epipremnum",
        name = "Epipremnum (pothos)",
        latin = "Epipremnum aureum",
        light = missouriLight(40, 150),
        toxicity = toxicToPets(ASPCA_GOLDEN_POTHOS),
        text = EPIPREMNUM_TEXT,
    ),
    housePlant(
        id = "filodendron",
        name = "Filodendron",
        latin = "Philodendron hederaceum",
        light = missouriLight(40, 150),
        toxicity = toxicToPets(ASPCA_HEARTLEAF_PHILODENDRON),
        text = FILODENDRON_TEXT,
    ),
    housePlant(
        id = "fikus_sprezysty",
        name = "Fikus sprężysty",
        latin = "Ficus elastica",
        light = missouriLight(70, 150),
        toxicity = toxicToPets(
            ASPCA_INDIAN_RUBBER_PLANT,
            note = "Źródło ocenia fikusa benjamina (Ficus benjamina), nie ten gatunek.",
        ),
        text = FIKUS_SPREZYSTY_TEXT,
    ),
    housePlant(
        id = "fikus_lirolistny",
        name = "Fikus lirolistny",
        latin = "Ficus lyrata",
        light = missouriLight(70, 150),
        toxicity = toxicToPets(
            ASPCA_WEEPING_FIG,
            note = "Ocena dla rodzaju Ficus, nie dla tego gatunku.",
        ),
        text = FIKUS_LIROLISTNY_TEXT,
    ),
    housePlant(
        id = "sansewieria",
        name = "Sansewieria",
        latin = "Dracaena trifasciata",
        light = missouriLight(40, 150),
        toxicity = toxicToPets(ASPCA_SNAKE_PLANT),
        text = SANSEWIERIA_TEXT,
    ),
    housePlant(
        id = "zamiokulkas",
        name = "Zamiokulkas",
        latin = "Zamioculcas zamiifolia",
        light = houseplantLight(
            min = Figure.unsourced(50),
            max = Figure.unsourced(150),
        ),
        toxicity = Toxicity(
            cats = ToxicityLevel.UNKNOWN,
            dogs = ToxicityLevel.UNKNOWN,
            note = "Nie znaleźliśmy pewnych danych. Na wszelki wypadek trzymaj ją z dala od zwierząt.",
        ),
        text = ZAMIOKULKAS_TEXT,
    ),
    housePlant(
        id = "skrzydlokwiat",
        name = "Skrzydłokwiat",
        latin = "Spathiphyllum",
        light = missouriLight(40, 150),
        toxicity = toxicToPets(ASPCA_PEACE_LILY),
        text = SKRZYDLOKWIAT_TEXT,
    ),
    housePlant(
        id = "kalatea",
        name = "Kalatea / maranta",
        latin = "Goeppertia / Maranta",
        light = houseplantLight(
            min = Figure.converted(30, FLORIDA_CALATHEA),
            max = Figure.converted(150, FLORIDA_CALATHEA),
        ).copy(note = "Górna granica pochodzi z upraw handlowych w cieniu, nie z zaleceń dla mieszkania."),
        toxicity = safeForPets(
            ASPCA_CALATHEA,
            note = "Marantę opisuje osobna strona ASPCA „Prayer Plant”: też nietrująca.",
        ),
        text = KALATEA_TEXT,
    ),
    housePlant(
        id = "zielistka",
        name = "Zielistka",
        latin = "Chlorophytum comosum",
        light = missouriLight(40, 150),
        toxicity = safeForPets(ASPCA_SPIDER_PLANT),
        text = ZIELISTKA_TEXT,
    ),
    housePlant(
        id = "aloes",
        name = "Aloes / sukulenty",
        latin = "Aloe vera, Haworthia",
        light = succulentLight(),
        toxicity = toxicToPets(
            ASPCA_ALOE,
            note = "Aloes jest trujący dla kotów i psów, haworsja nie (ocena z osobnej strony ASPCA „Haworthia”).",
        ),
        text = ALOES_TEXT,
        synonyms = listOf("haworsja"),
    ),
    housePlant(
        id = "aglaonema",
        name = "Aglaonema",
        latin = "Aglaonema commutatum / modestum",
        light = missouriLight(40, 150),
        toxicity = toxicToPets(ASPCA_CHINESE_EVERGREEN),
        text = AGLAONEMA_TEXT,
        synonyms = listOf("aglaonema zmienna", "aglaonema skromna"),
    ),
    housePlant(
        id = "difenbachia",
        name = "Difenbachia",
        latin = "Dieffenbachia",
        light = missouriLight(70, 150),
        toxicity = toxicToPets(ASPCA_DIEFFENBACHIA),
        text = DIFENBACHIA_TEXT,
        synonyms = listOf("diffenbachia", "dieffenbachia"),
    ),
    housePlant(
        id = "dracena_obrzezona",
        name = "Dracena obrzeżona",
        latin = "Dracaena marginata",
        light = missouriLight(40, 150),
        toxicity = toxicToPets(
            ASPCA_DRACAENA,
            note = "Ocena dla rodzaju Dracaena, nie dla tego gatunku.",
        ),
        text = DRACENA_OBRZEZONA_TEXT,
        synonyms = listOf("dracena marginata", "dracena obrzeżona marginata", "smokowiec obrzeżony"),
    ),
    housePlant(
        id = "dracena_wonna",
        name = "Dracena wonna",
        latin = "Dracaena fragrans",
        light = missouriLight(40, 150),
        toxicity = toxicToPets(ASPCA_CORN_PLANT),
        text = DRACENA_WONNA_TEXT,
        synonyms = listOf("dracena fragrans", "dracena deremeńska", "smokowiec wonny"),
    ),
    housePlant(
        id = "fikus_benjamina",
        name = "Fikus benjamina",
        latin = "Ficus benjamina",
        light = missouriLight(70, 150),
        toxicity = toxicToPets(ASPCA_FIG),
        text = FIKUS_BENJAMINA_TEXT,
        synonyms = listOf("figowiec benjamina", "fikus beniaminek", "beniaminek"),
    ),
    housePlant(
        id = "zroslicha",
        name = "Zroślicha",
        latin = "Syngonium podophyllum",
        light = missouriLight(40, 150),
        toxicity = toxicToPets(ASPCA_ARROWHEAD_VINE),
        text = ZROSLICHA_TEXT,
        synonyms = listOf("syngonium", "zroślicha stopowcowa", "syngonium stopowcowe"),
    ),
    housePlant(
        id = "peperomia",
        name = "Peperomia tępolistna",
        latin = "Peperomia obtusifolia",
        light = missouriLight(70, 150),
        toxicity = safeForPets(ASPCA_BABY_RUBBER_PLANT),
        text = PEPEROMIA_TEXT,
        synonyms = listOf("peperomia", "peperomia obtusifolia"),
    ),
    housePlant(
        id = "chamedora",
        name = "Chamedora wytworna",
        latin = "Chamaedorea elegans",
        light = missouriLight(40, 150),
        toxicity = safeForPets(ASPCA_PARLOR_PALM),
        text = CHAMEDORA_TEXT,
        synonyms = listOf("palma koralowa", "chamedora"),
    ),
    housePlant(
        id = "nefrolepis",
        name = "Nefrolepis",
        latin = "Nephrolepis exaltata",
        light = missouriLight(70, 150),
        toxicity = safeForPets(ASPCA_BOSTON_FERN),
        text = NEFROLEPIS_TEXT,
        synonyms = listOf("paproć bostońska", "nefrolepis wyniosły"),
    ),
    housePlant(
        id = "bluszcz",
        name = "Bluszcz pospolity",
        latin = "Hedera helix",
        light = missouriLight(70, 150),
        toxicity = toxicToPets(ASPCA_ENGLISH_IVY),
        text = BLUSZCZ_TEXT,
        synonyms = listOf("bluszcz", "bluszcz zwyczajny", "hedera"),
    ),
    housePlant(
        id = "szeflera",
        name = "Szeflera drzewkowata",
        latin = "Schefflera arboricola",
        light = missouriLight(70, 150),
        toxicity = toxicToPets(ASPCA_SCHEFFLERA),
        text = SZEFLERA_TEXT,
        synonyms = listOf("szeflera", "schefflera", "drzewko parasolowe"),
    ),
    housePlant(
        id = "grubosz",
        name = "Grubosz jajowaty",
        latin = "Crassula ovata",
        light = succulentLight(),
        toxicity = toxicToPets(ASPCA_JADE_PLANT),
        text = GRUBOSZ_TEXT,
        synonyms = listOf("grubosz", "drzewko szczęścia", "crassula"),
    ),
    housePlant(
        id = "anturium",
        name = "Anturium",
        latin = "Anthurium",
        light = floweringShadeLight(),
        toxicity = toxicToPets(
            ASPCA_FLAMINGO_FLOWER,
            note = "Ocena dotyczy gatunku Anthurium scherzeranum.",
        ),
        text = ANTURIUM_TEXT,
        synonyms = listOf("anturium Andreego"),
    ),
    housePlant(
        id = "storczyk",
        name = "Storczyk falenopsis",
        latin = "Phalaenopsis",
        light = floweringShadeLight(),
        toxicity = safeForPets(ASPCA_PHALAENOPSIS),
        text = STORCZYK_TEXT,
        synonyms = listOf("storczyk", "falenopsis", "storczyk ćmówka", "Phalaenopsis"),
    ),
    housePlant(
        id = "fiolek_afrykanski",
        name = "Fiołek afrykański",
        latin = "Saintpaulia (Streptocarpus sect. Saintpaulia)",
        light = LightNeeds(
            min = Figure.converted(70, MISSOURI_HOUSEPLANTS),
            max = Figure.converted(150, MISSOURI_HOUSEPLANTS),
            hours = Figure.direct(16, MISSOURI_HOUSEPLANTS),
        ),
        toxicity = safeForPets(ASPCA_AFRICAN_VIOLET),
        text = FIOLEK_AFRYKANSKI_TEXT,
        synonyms = listOf("sępolia", "sępolia fiołkowa", "saintpaulia"),
    ),
    housePlant(
        id = "hoja",
        name = "Hoja różowa",
        latin = "Hoya carnosa",
        light = missouriLight(70, 150),
        toxicity = safeForPets(ASPCA_WAX_PLANT),
        text = HOJA_TEXT,
        synonyms = listOf("hoja", "woskownica", "kwiat woskowy", "hoya"),
    ),
    housePlant(
        id = "aspidistra",
        name = "Aspidistra",
        latin = "Aspidistra elatior",
        light = missouriLight(40, 150),
        toxicity = safeForPets(ASPCA_CAST_IRON_PLANT),
        text = ASPIDISTRA_TEXT,
        synonyms = listOf("aspidistra wyniosła", "żelazny liść"),
    ),
)

/** The category filters that have at least one plant. */
val USED_CATEGORIES: List<PlantCategory> = PlantCategory.entries.filter { category ->
    PLANTS.any { it.category == category }
}

fun findPlantById(id: String?): Plant? = PLANTS.firstOrNull { it.id == id }
