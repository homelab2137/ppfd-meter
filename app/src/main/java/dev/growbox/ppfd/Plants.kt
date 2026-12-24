package dev.growbox.ppfd

import dev.growbox.ppfd.model.Figure
import dev.growbox.ppfd.model.LightMeterMath
import dev.growbox.ppfd.model.LightNeeds
import dev.growbox.ppfd.model.Toxicity
import dev.growbox.ppfd.model.ToxicityLevel
import kotlin.math.roundToInt

enum class PlantCategory(val label: String) {
    CANNABIS("Konopie · fazy"),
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
 * Single growth phase for multi-stage crops (e.g. Cannabis).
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
    val autoflowerNote: String,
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
    val autoflowerNote: String?,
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
            hasStages -> PlantCategory.CANNABIS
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
                autoflowerNote = null,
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
            autoflowerNote = stage.autoflowerNote,
            care = stage.care,
            stage = stage,
        )
    }

    fun defaultStage(): GrowthStage =
        stages.firstOrNull { it.id == "vegetative" } ?: stages.first()
}

// Plants whose good-growth band starts this low or this high, in µmol/m²/s.
private const val LOW_LIGHT_UP_TO = 50
private const val HIGH_LIGHT_FROM = 150

/** Daily light total in mol/m²/d, always worked out from PPFD and hours. */
private fun dailyLight(ppfd: Int, hours: Int): Int =
    LightMeterMath.calculateDli(ppfd.toDouble(), hours).roundToInt()

// Pages behind the figures below.
private const val IOWA_SUPPLEMENTAL_LIGHT =
    "https://yardandgarden.extension.iastate.edu/how-to/growing-indoor-plants-under-supplemental-lights/important-considerations-providing-supplemental-light-indoor-plants"
private const val RODRIGUEZ_MORRISON_2021 =
    "https://www.frontiersin.org/journals/plant-science/articles/10.3389/fpls.2021.646020/full"
private const val ASPCA_MARIJUANA =
    "https://www.aspca.org/pet-care/animal-poison-control/toxic-and-non-toxic-plants/marijuana"
private const val WAGENINGEN_THESIS =
    "https://edepot.wur.nl/706571"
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

/** A growth stage's care notes: three under the same titles for every stage, then its own. */
private fun stageCare(distance: String, tooLow: String, tooHigh: String, last: CareNote) = listOf(
    CareNote("Odległość i ustawienie lampy", distance, CareKind.DISTANCE),
    CareNote("Objawy za małej ilości światła", tooLow, CareKind.TOO_LOW),
    CareNote("Objawy za dużej ilości światła", tooHigh, CareKind.TOO_HIGH),
    last,
)

/** Day length taken from the cannabis flowering study. */
private fun studyHours(hours: Int) = Figure.direct(hours, RODRIGUEZ_MORRISON_2021)

/** A stage range that no source states as a recommendation. */
private fun untestedLight(min: Int, max: Int, hours: Figure) =
    LightNeeds(Figure.unsourced(min), Figure.unsourced(max), hours)

val CANNABIS_STAGES: List<GrowthStage> = listOf(
    GrowthStage(
        id = "seedling",
        name = "Siewka / kiełkowanie",
        shortLabel = "Siewka",
        subtitle = "Pierwsze 1–2 tygodnie po wykiełkowaniu",
        photoperiod = "18/6",
        light = LightNeeds(
            min = Figure.converted(100, IOWA_SUPPLEMENTAL_LIGHT),
            max = Figure.converted(250, IOWA_SUPPLEMENTAL_LIGHT),
            hours = Figure.unsourced(18),
        ),
        lightDistanceHint = "LED na 50–70 cm lub ściemniona do 25–40% mocy; zwiększaj natężenie stopniowo.",
        autoflowerNote = "Odmiany automatyczne (autoflower): zwykle 18/6 lub 20/4 od pierwszego dnia. Przy 20/4 celuj w 150–250 µmol/m²/s, aby nie przekroczyć DLI.",
        care = stageCare(
            distance = "Zawieś panel LED wysoko (ok. 50–70 cm) albo ściemnij do 25–40% mocy. Mierz na poziomie pierwszych liści i podnoś natężenie stopniowo co 2–3 dni w miarę rozwoju siewki.",
            tooLow = "Wyciąganie się cienkiej, wiotkiej łodygi, przewracanie siewki, długie międzywęźla i bladozielony kolor liści.",
            tooHigh = "Zwijanie krawędzi liścieni lub pierwszych liści ku górze („łódeczki”), blednięcie, matowienie i zahamowanie wzrostu.",
            last = CareNote("Warunki i nawadnianie", "Temperatura 22–26 °C, wilgotność 65–75%. Delikatny ruch powietrza wzmacnia łodygę. Podlewaj oszczędnie wokół siewki, bez zalewania podłoża.", CareKind.AIR),
        ),
    ),
    GrowthStage(
        id = "clone",
        name = "Klon / ukorzenianie",
        shortLabel = "Klon",
        subtitle = "Szczepki w trakcie budowania bryły korzeniowej",
        photoperiod = "18/6",
        light = LightNeeds(
            min = Figure.unsourced(150),
            max = Figure.direct(250, WAGENINGEN_THESIS),
            hours = studyHours(18),
        ),
        lightDistanceHint = "Rozproszone światło (świetlówka/pasek LED lub panel na 15–25% z 60–80 cm).",
        autoflowerNote = "Odmiany automatyczne z reguły nie nadają się do klonowania — zakwitają zgodnie z wiekiem rośliny matecznej.",
        care = stageCare(
            distance = "Stosuj łagodne, rozproszone oświetlenie (15–25% mocy z 60–80 cm lub słaby pasek LED). Zbyt silne światło zmusza szczepkę do intensywnej transpiracji, zanim powstaną korzenie.",
            tooLow = "Bardzo powolne ukorzenianie, stopniowe żółknięcie dolnych liści mimo stabilnej wilgotności.",
            tooHigh = "Szybkie więdnięcie mimo wilgotnego podłoża, zasychanie i brązowienie brzegów liści.",
            last = CareNote("Warunki w propagatorze", "Wilgotność 75–85% pod kopułą, temperatura 22–25 °C (ciepłe podłoże przyspiesza ukorzenianie). Po pojawieniu się korzeni stopniowo wietrz i zwiększaj PPFD.", CareKind.AIR),
        ),
    ),
    GrowthStage(
        id = "vegetative",
        name = "Wegetacja",
        shortLabel = "Wegetacja",
        subtitle = "Budowa masy zielonej, pędów i systemu korzeniowego",
        photoperiod = "18/6",
        light = untestedLight(300, 600, studyHours(18)),
        lightDistanceHint = "Zwykle 40–60 cm przy 50–75% mocy panelu LED; utrzymuj równą wysokość korony.",
        autoflowerNote = "Odmiany automatyczne: 18/6 lub 20/4. Przy 20/4 trzymaj 300–500 µmol/m²/s.",
        care = stageCare(
            distance = "Najczęściej 40–60 cm przy 50–75% mocy LED. Mierz PPFD na wysokości najwyższych szczytów i wyrównuj koronę (np. LST), żeby dolne pędy dostawały zbliżoną ilość światła.",
            tooLow = "Długie odstępy między węzłami, cienkie gałęzie, luźny pokrój i słabe rozkrzewianie.",
            tooHigh = "Podwijanie brzegów liści ku górze („taco”), rozjaśnianie górnych partii oraz opadanie liści na 1–2 godziny przed końcem dnia (przekroczone DLI).",
            last = CareNote("Warunki i nawożenie", "Temperatura 22–28 °C, wilgotność 55–70%. Przy wyższym PPFD rośnie tempo transpiracji oraz zapotrzebowanie na wodę, wapń i magnez.", CareKind.AIR),
        ),
    ),
    GrowthStage(
        id = "early_flowering",
        name = "Wczesne kwitnienie",
        shortLabel = "Wcz. kwitnienie",
        subtitle = "Tygodnie 1–4 kwitnienia · intensywne wyciąganie (stretch)",
        photoperiod = "12/12",
        light = untestedLight(600, 850, studyHours(12)),
        lightDistanceHint = "Zwykle 30–45 cm (75–90% mocy LED); kontroluj wysokość co 2–3 dni podczas stretchu.",
        autoflowerNote = "Odmiany automatyczne nie wymagają 12/12 — zostają na 18/6 lub 20/4. Obniż docelowe PPFD do ok. 500–650 µmol/m²/s.",
        care = stageCare(
            distance = "Około 30–45 cm przy 75–90% mocy panelu LED (bez suplementacji CO₂). W fazie intensywnego wzrostu w górę (stretch) sprawdzaj PPFD na szczytach co 2–3 dni i koryguj wysokość lampy.",
            tooLow = "Nadmierne wyciąganie pędów, słabo zagęszczone zawiązki kwiatostanów i duże różnice między górą a dołem rośliny.",
            tooHigh = "Przypalenia i zasychanie końcówek górnych liści, podnoszenie ząbków liści ku górze oraz początki wybielania szczytów (light bleaching).",
            last = CareNote("Fotoperiod i mikroklimat", "Dla odmian fotoperiodycznych kluczowe jest 12 godzin nieprzerwanej ciemności (bez przecieków światła). Obniż wilgotność do 45–55%, utrzymuj 21–26 °C.", CareKind.AIR),
        ),
    ),
    GrowthStage(
        id = "late_flowering",
        name = "Późne kwitnienie / dojrzewanie",
        shortLabel = "Późne kwitn.",
        subtitle = "Tygodnie 5+ · nabieranie masy i dojrzewanie (bez CO₂)",
        photoperiod = "12/12",
        light = untestedLight(700, 950, studyHours(12)),
        lightDistanceHint = "Zwykle 25–40 cm (85–100% mocy). Pod koniec można zmniejszyć do ~700.",
        autoflowerNote = "Odmiany automatyczne (18/6 lub 20/4): trzymaj ok. 550–700 µmol/m²/s.",
        care = stageCare(
            distance = "Około 25–40 cm przy 85–100% mocy LED. W ostatnich 1–2 tygodniach obniżenie do ok. 650–800 PPFD pomaga ograniczyć utratę lotnych związków.",
            tooLow = "Luźne, słabo zbite kwiatostany, wolne dojrzewanie i niska gęstość dolnych oraz bocznych szczytów.",
            tooHigh = "Wybielanie wierzchołków, nienaturalne wyrastanie wąskich wyrostków na szczytach (foxtailing) oraz kruche, wysychające liście przytopowe.",
            last = CareNote("Mikroklimat i cyrkulacja", "Wilgotność 40–50% i stały przewiew ograniczają ryzyko szarej pleśni w zbitych kwiatostanach. Temperatura 20–25 °C w dzień i 2–4 °C chłodniej nocą.", CareKind.AIR),
        ),
    ),
    GrowthStage(
        id = "mother",
        name = "Roślina mateczna",
        shortLabel = "Mateczna",
        subtitle = "Utrzymanie wegetatywne do regularnego pobierania klonów",
        photoperiod = "18/6",
        light = untestedLight(250, 400, Figure.unsourced(18)),
        lightDistanceHint = "Około 45–60 cm przy 40–60% mocy LED — stabilny, kontrolowany przyrost.",
        autoflowerNote = "Rośliny mateczne prowadzi się wyłącznie z odmian fotoperiodycznych — odmiany automatyczne nie utrzymają stałej fazy wegetatywnej.",
        care = stageCare(
            distance = "Około 45–60 cm przy umiarkowanej mocy (40–60%). Celem jest równomierny wzrost zdrowych, elastycznych pędów na klony, a nie maksymalne tempo.",
            tooLow = "Wiotkie, wyciągnięte odrosty z dużymi odstępami między węzłami, które wolniej i słabiej się ukorzeniają.",
            tooHigh = "Zbyt szybki przyrost wymagający ciągłego cięcia, szybkie drewnienie łodyg oraz podwyższone zapotrzebowanie na nawozy.",
            last = CareNote("Utrzymanie i cięcie", "Temperatura 21–26 °C, wilgotność 50–65%. Regularne przycinanie korony i umiarkowane nawożenie utrzymują zwartą formę przez wiele miesięcy.", CareKind.TIP),
        ),
    ),
)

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

val PLANTS: List<Plant> = listOf(
    Plant(
        id = "cannabis",
        name = "Konopie (fazy wzrostu)",
        latin = "Cannabis sativa / indica",
        light = LightNeeds(
            min = CANNABIS_STAGES.map { it.light.min }.minBy { it.value },
            max = CANNABIS_STAGES.map { it.light.max }.maxBy { it.value },
            hours = CANNABIS_STAGES.first { it.id == "vegetative" }.light.hours,
        ),
        photoperiod = "18/6 · 12/12",
        toxicity = toxicToPets(ASPCA_MARIJUANA),
        summary = "6 faz wzrostu od siewki i klonu po późne kwitnienie (bez CO₂).",
        care = emptyList(),
        stages = CANNABIS_STAGES,
    ),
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
        synonyms = listOf("palma koralowa", "chamedora", "palma salonowa"),
    ),
    housePlant(
        id = "nefrolepis",
        name = "Nefrolepis",
        latin = "Nephrolepis exaltata",
        light = missouriLight(70, 150),
        toxicity = safeForPets(ASPCA_BOSTON_FERN),
        text = NEFROLEPIS_TEXT,
        synonyms = listOf("paproć bostońska", "nefrolepis wyniosły", "paproć domowa"),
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

fun findPlantById(id: String?): Plant? = PLANTS.firstOrNull { it.id == id }
