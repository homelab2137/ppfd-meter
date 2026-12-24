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
)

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
private const val GUELPH_THESIS =
    "https://atrium.lib.uoguelph.ca/server/api/core/bitstreams/88155bdf-573e-41ea-b4a8-d0cb249ce41b/content"
private const val MOHER_VEGETATIVE =
    "https://www.ebi.ac.uk/europepmc/webservices/rest/search?query=cannabis+vegetative+light+intensity+Moher&format=json&resultType=core&pageSize=6"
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
            hours = Figure.direct(18, RODRIGUEZ_MORRISON_2021),
        ),
        lightDistanceHint = "LED na 50–70 cm lub ściemniona do 25–40% mocy; zwiększaj natężenie stopniowo.",
        autoflowerNote = "Odmiany automatyczne (autoflower): zwykle 18/6 lub 20/4 od pierwszego dnia. Przy 20/4 celuj w 150–250 µmol/m²/s, aby nie przekroczyć DLI.",
        care = listOf(
            CareNote(
                title = "Odległość i ustawienie lampy",
                body = "Zawieś panel LED wysoko (ok. 50–70 cm) albo ściemnij do 25–40% mocy. Mierz na poziomie pierwszych liści i podnoś natężenie stopniowo co 2–3 dni w miarę rozwoju siewki.",
                kind = CareKind.DISTANCE,
            ),
            CareNote(
                title = "Objawy za małej ilości światła",
                body = "Wyciąganie się cienkiej, wiotkiej łodygi, przewracanie siewki, długie międzywęźla i bladozielony kolor liści.",
                kind = CareKind.TOO_LOW,
            ),
            CareNote(
                title = "Objawy za dużej ilości światła",
                body = "Zwijanie krawędzi liścieni lub pierwszych liści ku górze („łódeczki”), blednięcie, matowienie i zahamowanie wzrostu.",
                kind = CareKind.TOO_HIGH,
            ),
            CareNote(
                title = "Warunki i nawadnianie",
                body = "Temperatura 22–26 °C, wilgotność 65–75%. Delikatny ruch powietrza wzmacnia łodygę. Podlewaj oszczędnie wokół siewki, bez zalewania podłoża.",
                kind = CareKind.AIR,
            ),
        ),
    ),
    GrowthStage(
        id = "clone",
        name = "Klon / ukorzenianie",
        shortLabel = "Klon",
        subtitle = "Szczepki w trakcie budowania bryły korzeniowej",
        photoperiod = "18/6",
        light = LightNeeds(
            min = Figure.direct(150, WAGENINGEN_THESIS),
            max = Figure.direct(250, WAGENINGEN_THESIS),
            hours = Figure.direct(18, RODRIGUEZ_MORRISON_2021),
        ),
        lightDistanceHint = "Rozproszone światło (świetlówka/pasek LED lub panel na 15–25% z 60–80 cm).",
        autoflowerNote = "Odmiany automatyczne z reguły nie nadają się do klonowania — zakwitają zgodnie z wiekiem rośliny matecznej.",
        care = listOf(
            CareNote(
                title = "Odległość i ustawienie lampy",
                body = "Stosuj łagodne, rozproszone oświetlenie (15–25% mocy z 60–80 cm lub słaby pasek LED). Zbyt silne światło zmusza szczepkę do intensywnej transpiracji, zanim powstaną korzenie.",
                kind = CareKind.DISTANCE,
            ),
            CareNote(
                title = "Objawy za małej ilości światła",
                body = "Bardzo powolne ukorzenianie, stopniowe żółknięcie dolnych liści mimo stabilnej wilgotności.",
                kind = CareKind.TOO_LOW,
            ),
            CareNote(
                title = "Objawy za dużej ilości światła",
                body = "Szybkie więdnięcie mimo wilgotnego podłoża, zasychanie i brązowienie brzegów liści.",
                kind = CareKind.TOO_HIGH,
            ),
            CareNote(
                title = "Warunki w propagatorze",
                body = "Wilgotność 75–85% pod kopułą, temperatura 22–25 °C (ciepłe podłoże przyspiesza ukorzenianie). Po pojawieniu się korzeni stopniowo wietrz i zwiększaj PPFD.",
                kind = CareKind.AIR,
            ),
        ),
    ),
    GrowthStage(
        id = "vegetative",
        name = "Wegetacja",
        shortLabel = "Wegetacja",
        subtitle = "Budowa masy zielonej, pędów i systemu korzeniowego",
        photoperiod = "18/6",
        light = LightNeeds(
            min = Figure.direct(300, GUELPH_THESIS),
            max = Figure.direct(600, MOHER_VEGETATIVE),
            hours = Figure.direct(18, RODRIGUEZ_MORRISON_2021),
        ),
        lightDistanceHint = "Zwykle 40–60 cm przy 50–75% mocy panelu LED; utrzymuj równą wysokość korony.",
        autoflowerNote = "Odmiany automatyczne: 18/6 lub 20/4. Przy 20/4 trzymaj 300–500 µmol/m²/s.",
        care = listOf(
            CareNote(
                title = "Odległość i ustawienie lampy",
                body = "Najczęściej 40–60 cm przy 50–75% mocy LED. Mierz PPFD na wysokości najwyższych szczytów i wyrównuj koronę (np. LST), żeby dolne pędy dostawały zbliżoną ilość światła.",
                kind = CareKind.DISTANCE,
            ),
            CareNote(
                title = "Objawy za małej ilości światła",
                body = "Długie odstępy między węzłami, cienkie gałęzie, luźny pokrój i słabe rozkrzewianie.",
                kind = CareKind.TOO_LOW,
            ),
            CareNote(
                title = "Objawy za dużej ilości światła",
                body = "Podwijanie brzegów liści ku górze („taco”), rozjaśnianie górnych partii oraz opadanie liści na 1–2 godziny przed końcem dnia (przekroczone DLI).",
                kind = CareKind.TOO_HIGH,
            ),
            CareNote(
                title = "Warunki i nawożenie",
                body = "Temperatura 22–28 °C, wilgotność 55–70%. Przy wyższym PPFD rośnie tempo transpiracji oraz zapotrzebowanie na wodę, wapń i magnez.",
                kind = CareKind.AIR,
            ),
        ),
    ),
    GrowthStage(
        id = "early_flowering",
        name = "Wczesne kwitnienie",
        shortLabel = "Wcz. kwitnienie",
        subtitle = "Tygodnie 1–4 kwitnienia · intensywne wyciąganie (stretch)",
        photoperiod = "12/12",
        light = LightNeeds(
            min = Figure.unsourced(600),
            max = Figure.unsourced(850),
            hours = Figure.direct(12, RODRIGUEZ_MORRISON_2021),
        ),
        lightDistanceHint = "Zwykle 30–45 cm (75–90% mocy LED); kontroluj wysokość co 2–3 dni podczas stretchu.",
        autoflowerNote = "Odmiany automatyczne nie wymagają 12/12 — zostają na 18/6 lub 20/4. Obniż docelowe PPFD do ok. 500–650 µmol/m²/s.",
        care = listOf(
            CareNote(
                title = "Odległość i ustawienie lampy",
                body = "Około 30–45 cm przy 75–90% mocy panelu LED (bez suplementacji CO₂). W fazie intensywnego wzrostu w górę (stretch) sprawdzaj PPFD na szczytach co 2–3 dni i koryguj wysokość lampy.",
                kind = CareKind.DISTANCE,
            ),
            CareNote(
                title = "Objawy za małej ilości światła",
                body = "Nadmierne wyciąganie pędów, słabo zagęszczone zawiązki kwiatostanów i duże różnice między górą a dołem rośliny.",
                kind = CareKind.TOO_LOW,
            ),
            CareNote(
                title = "Objawy za dużej ilości światła",
                body = "Przypalenia i zasychanie końcówek górnych liści, podnoszenie ząbków liści ku górze oraz początki wybielania szczytów (light bleaching).",
                kind = CareKind.TOO_HIGH,
            ),
            CareNote(
                title = "Fotoperiod i mikroklimat",
                body = "Dla odmian fotoperiodycznych kluczowe jest 12 godzin nieprzerwanej ciemności (bez przecieków światła). Obniż wilgotność do 45–55%, utrzymuj 21–26 °C.",
                kind = CareKind.AIR,
            ),
        ),
    ),
    GrowthStage(
        id = "late_flowering",
        name = "Późne kwitnienie / dojrzewanie",
        shortLabel = "Późne kwitn.",
        subtitle = "Tygodnie 5+ · nabieranie masy i dojrzewanie (bez CO₂)",
        photoperiod = "12/12",
        light = LightNeeds(
            min = Figure.unsourced(700),
            max = Figure.unsourced(950),
            hours = Figure.direct(12, RODRIGUEZ_MORRISON_2021),
        ),
        lightDistanceHint = "Zwykle 25–40 cm (85–100% mocy). Pod koniec można zmniejszyć do ~700.",
        autoflowerNote = "Odmiany automatyczne (18/6 lub 20/4): trzymaj ok. 550–700 µmol/m²/s.",
        care = listOf(
            CareNote(
                title = "Odległość i ustawienie lampy",
                body = "Około 25–40 cm przy 85–100% mocy LED. W ostatnich 1–2 tygodniach obniżenie do ok. 650–800 PPFD pomaga ograniczyć utratę lotnych związków.",
                kind = CareKind.DISTANCE,
            ),
            CareNote(
                title = "Objawy za małej ilości światła",
                body = "Luźne, słabo zbite kwiatostany, wolne dojrzewanie i niska gęstość dolnych oraz bocznych szczytów.",
                kind = CareKind.TOO_LOW,
            ),
            CareNote(
                title = "Objawy za dużej ilości światła",
                body = "Wybielanie wierzchołków, nienaturalne wyrastanie wąskich wyrostków na szczytach (foxtailing) oraz kruche, wysychające liście przytopowe.",
                kind = CareKind.TOO_HIGH,
            ),
            CareNote(
                title = "Mikroklimat i cyrkulacja",
                body = "Wilgotność 40–50% i stały przewiew ograniczają ryzyko szarej pleśni w zbitych kwiatostanach. Temperatura 20–25 °C w dzień i 2–4 °C chłodniej nocą.",
                kind = CareKind.AIR,
            ),
        ),
    ),
    GrowthStage(
        id = "mother",
        name = "Roślina mateczna",
        shortLabel = "Mateczna",
        subtitle = "Utrzymanie wegetatywne do regularnego pobierania klonów",
        photoperiod = "18/6",
        light = LightNeeds(
            min = Figure.unsourced(250),
            max = Figure.direct(400, WAGENINGEN_THESIS),
            hours = Figure.direct(18, RODRIGUEZ_MORRISON_2021),
        ),
        lightDistanceHint = "Około 45–60 cm przy 40–60% mocy LED — stabilny, kontrolowany przyrost.",
        autoflowerNote = "Rośliny mateczne prowadzi się wyłącznie z odmian fotoperiodycznych — odmiany automatyczne nie utrzymają stałej fazy wegetatywnej.",
        care = listOf(
            CareNote(
                title = "Odległość i ustawienie lampy",
                body = "Około 45–60 cm przy umiarkowanej mocy (40–60%). Celem jest równomierny wzrost zdrowych, elastycznych pędów na klony, a nie maksymalne tempo.",
                kind = CareKind.DISTANCE,
            ),
            CareNote(
                title = "Objawy za małej ilości światła",
                body = "Wiotkie, wyciągnięte odrosty z dużymi odstępami między węzłami, które wolniej i słabiej się ukorzeniają.",
                kind = CareKind.TOO_LOW,
            ),
            CareNote(
                title = "Objawy za dużej ilości światła",
                body = "Zbyt szybki przyrost wymagający ciągłego cięcia, szybkie drewnienie łodyg oraz podwyższone zapotrzebowanie na nawozy.",
                kind = CareKind.TOO_HIGH,
            ),
            CareNote(
                title = "Utrzymanie i cięcie",
                body = "Temperatura 21–26 °C, wilgotność 50–65%. Regularne przycinanie korony i umiarkowane nawożenie utrzymują zwartą formę przez wiele miesięcy.",
                kind = CareKind.TIP,
            ),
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
        toxicity = Toxicity(
            cats = ToxicityLevel.TOXIC,
            dogs = ToxicityLevel.TOXIC,
            sourceUrl = ASPCA_MARIJUANA,
        ),
        summary = "6 faz wzrostu od siewki i klonu po późne kwitnienie (bez CO₂).",
        care = emptyList(),
        stages = CANNABIS_STAGES,
    ),
    Plant(
        id = "monstera",
        name = "Monstera",
        latin = "Monstera deliciosa",
        light = LightNeeds(
            min = Figure.converted(70, MISSOURI_HOUSEPLANTS),
            max = Figure.converted(150, MISSOURI_HOUSEPLANTS),
            hours = Figure.direct(12, IOWA_SUPPLEMENTAL_LIGHT),
        ),
        toxicity = Toxicity(
            cats = ToxicityLevel.TOXIC,
            dogs = ToxicityLevel.TOXIC,
            sourceUrl = ASPCA_SWISS_CHEESE_PLANT,
        ),
        summary = "Jasne, rozproszone światło sprzyja dużym liściom z nacięciami.",
        care = listOf(
            CareNote("Światło", "Jasne, rozproszone.", CareKind.LIGHT),
            CareNote("Woda", "Gdy wierzchnie 3–5 cm ziemi przeschnie (co 7–10 dni). Nigdy nie zostawiaj wody w osłonce.", CareKind.WATER),
            CareNote("Powietrze", "Wilgotność 50%+, ale zniesie zwykły pokój. Temperatura 18–29 °C.", CareKind.AIR),
            CareNote("Ziemia i nawóz", "Przepuszczalne podłoże (kora, perlit, kokos). Nawóz co 2–4 tygodnie w sezonie, w połowie dawki.", CareKind.SOIL),
            CareNote("Wskazówki", "Daj palik z mchem. Korzenie powietrzne są normalne. Przecieraj liście z kurzu.", CareKind.TIP),
        ),
    ),
    Plant(
        id = "epipremnum",
        name = "Epipremnum (pothos)",
        latin = "Epipremnum aureum",
        light = LightNeeds(
            min = Figure.converted(40, MISSOURI_HOUSEPLANTS),
            max = Figure.converted(150, MISSOURI_HOUSEPLANTS),
            hours = Figure.direct(12, IOWA_SUPPLEMENTAL_LIGHT),
        ),
        toxicity = Toxicity(
            cats = ToxicityLevel.TOXIC,
            dogs = ToxicityLevel.TOXIC,
            sourceUrl = ASPCA_GOLDEN_POTHOS,
        ),
        summary = "Odporne pnącze; pstre odmiany wymagają więcej światła.",
        care = listOf(
            CareNote("Światło", "Zniesie cień.", CareKind.LIGHT),
            CareNote("Woda", "Gdy wierzchnie 2–3 cm przeschnie. Przelanie (żółte liście, miękkie pędy) to główny zabójca.", CareKind.WATER),
            CareNote("Powietrze", "Zwykła wilgotność. Temperatura 15–30 °C.", CareKind.AIR),
            CareNote("Wskazówki", "Rozmnażanie: odetnij pęd pod węzłem i ukorzeń w wodzie (2–3 tygodnie).", CareKind.TIP),
        ),
    ),
    Plant(
        id = "filodendron",
        name = "Filodendron",
        latin = "Philodendron hederaceum",
        light = LightNeeds(
            min = Figure.converted(40, MISSOURI_HOUSEPLANTS),
            max = Figure.converted(150, MISSOURI_HOUSEPLANTS),
            hours = Figure.direct(12, IOWA_SUPPLEMENTAL_LIGHT),
        ),
        toxicity = Toxicity(
            cats = ToxicityLevel.TOXIC,
            dogs = ToxicityLevel.TOXIC,
            sourceUrl = ASPCA_HEARTLEAF_PHILODENDRON,
        ),
        summary = "Lubi rozproszone światło i umiarkowaną wilgotność.",
        care = listOf(
            CareNote("Światło", "Jasne, rozproszone. Odmiany pstre potrzebują więcej.", CareKind.LIGHT),
            CareNote("Woda", "Gdy wierzchnie 3 cm przeschnie.", CareKind.WATER),
            CareNote("Powietrze", "Wilgotność 40–60%, temperatura 16–29 °C.", CareKind.AIR),
            CareNote("Wskazówki", "Nawóz raz w miesiącu wiosną i latem. Przycinaj końcówki, żeby był gęstszy.", CareKind.TIP),
        ),
    ),
    Plant(
        id = "fikus_sprezysty",
        name = "Fikus sprężysty",
        latin = "Ficus elastica",
        light = LightNeeds(
            min = Figure.converted(70, MISSOURI_HOUSEPLANTS),
            max = Figure.converted(150, MISSOURI_HOUSEPLANTS),
            hours = Figure.direct(12, IOWA_SUPPLEMENTAL_LIGHT),
        ),
        toxicity = Toxicity(
            cats = ToxicityLevel.TOXIC,
            dogs = ToxicityLevel.TOXIC,
            sourceUrl = ASPCA_INDIAN_RUBBER_PLANT,
            note = "Ocena dla rodzaju Ficus, nie dla tego gatunku.",
        ),
        summary = "Stabilne, jasne stanowisko bez częstego przestawiania.",
        care = listOf(
            CareNote("Światło", "Jasne. Przy braku światła zrzuca dolne liście. Nie lubi przestawiania.", CareKind.LIGHT),
            CareNote("Woda", "Gdy wierzchnie 5 cm przeschnie, zimą rzadziej.", CareKind.WATER),
            CareNote("Powietrze", "Temperatura 16–28 °C.", CareKind.AIR),
            CareNote("Wskazówki", "Przecieraj duże liście. Sok drażni skórę.", CareKind.TIP),
        ),
    ),
    Plant(
        id = "fikus_lirolistny",
        name = "Fikus lirolistny",
        latin = "Ficus lyrata",
        light = LightNeeds(
            min = Figure.converted(70, MISSOURI_HOUSEPLANTS),
            max = Figure.converted(150, MISSOURI_HOUSEPLANTS),
            hours = Figure.direct(12, IOWA_SUPPLEMENTAL_LIGHT),
        ),
        toxicity = Toxicity(
            cats = ToxicityLevel.TOXIC,
            dogs = ToxicityLevel.TOXIC,
            sourceUrl = ASPCA_WEEPING_FIG,
            note = "Ocena dla rodzaju Ficus, nie dla tego gatunku.",
        ),
        summary = "Nie przestawiaj bez potrzeby.",
        care = listOf(
            CareNote("Woda", "Równomiernie, gdy wierzchnie 5 cm przeschnie. Nigdy w błocie.", CareKind.WATER),
            CareNote("Powietrze", "Wilgotność 40%+, temperatura 18–27 °C. Unikaj przeciągów.", CareKind.AIR),
            CareNote("Wskazówki", "Obracaj co tydzień. Nie przestawiaj bez potrzeby.", CareKind.TIP),
        ),
    ),
    Plant(
        id = "sansewieria",
        name = "Sansewieria",
        latin = "Dracaena trifasciata",
        light = LightNeeds(
            min = Figure.converted(40, MISSOURI_HOUSEPLANTS),
            max = Figure.converted(150, MISSOURI_HOUSEPLANTS),
            hours = Figure.direct(12, IOWA_SUPPLEMENTAL_LIGHT),
        ),
        toxicity = Toxicity(
            cats = ToxicityLevel.TOXIC,
            dogs = ToxicityLevel.TOXIC,
            sourceUrl = ASPCA_SNAKE_PLANT,
        ),
        summary = "Bardzo tolerancyjna na słabsze światło i rzadkie podlewanie.",
        care = listOf(
            CareNote("Światło", "Bardzo tolerancyjna.", CareKind.LIGHT),
            CareNote("Woda", "Dopiero gdy ziemia całkiem wyschnie (co 2–4 tygodnie, zimą rzadko). Jedyne realne ryzyko to gnicie od przelania.", CareKind.WATER),
            CareNote("Ziemia", "Lekka, szybko przepuszczalna. Temperatura 12–32 °C.", CareKind.SOIL),
        ),
    ),
    Plant(
        id = "zamiokulkas",
        name = "Zamiokulkas",
        latin = "Zamioculcas zamiifolia",
        light = LightNeeds(
            min = Figure.unsourced(50),
            max = Figure.unsourced(150),
            hours = Figure.direct(12, IOWA_SUPPLEMENTAL_LIGHT),
        ),
        toxicity = Toxicity(
            cats = ToxicityLevel.UNKNOWN,
            dogs = ToxicityLevel.UNKNOWN,
        ),
        summary = "Świetny do półcienia; kłącza magazynują wodę.",
        care = listOf(
            CareNote("Światło", "Małe do średniego. Mocne słońce przypala.", CareKind.LIGHT),
            CareNote("Woda", "Co 2–3 tygodnie, po całkowitym przeschnięciu (kłącza magazynują wodę).", CareKind.WATER),
            CareNote("Wskazówki", "Prawie nie do zabicia. Żółknięcie oznacza za dużo wody.", CareKind.TIP),
        ),
    ),
    Plant(
        id = "skrzydlokwiat",
        name = "Skrzydłokwiat",
        latin = "Spathiphyllum",
        light = LightNeeds(
            min = Figure.converted(40, MISSOURI_HOUSEPLANTS),
            max = Figure.converted(150, MISSOURI_HOUSEPLANTS),
            hours = Figure.direct(12, IOWA_SUPPLEMENTAL_LIGHT),
        ),
        toxicity = Toxicity(
            cats = ToxicityLevel.TOXIC,
            dogs = ToxicityLevel.TOXIC,
            sourceUrl = ASPCA_PEACE_LILY,
        ),
        summary = "Średnie światło sprzyja kwitnieniu; sygnalizuje brak wody.",
        care = listOf(
            CareNote("Światło", "Średnie. Gdy mu brakuje wody, mocno oklapuje. To sygnał do podlania.", CareKind.LIGHT),
            CareNote("Woda", "Gdy wierzchnie 2 cm przeschnie, najlepiej miękką wodą (brązowe końcówki to sole).", CareKind.WATER),
            CareNote("Powietrze", "Wilgotność 50%+, temperatura 18–28 °C. Kwitnie tylko przy odpowiednim świetle.", CareKind.AIR),
        ),
    ),
    Plant(
        id = "kalatea",
        name = "Kalatea / maranta",
        latin = "Goeppertia / Maranta",
        light = LightNeeds(
            min = Figure.converted(30, FLORIDA_CALATHEA),
            max = Figure.converted(150, FLORIDA_CALATHEA),
            hours = Figure.direct(12, IOWA_SUPPLEMENTAL_LIGHT),
        ),
        toxicity = Toxicity(
            cats = ToxicityLevel.NOT_TOXIC,
            dogs = ToxicityLevel.NOT_TOXIC,
            sourceUrl = ASPCA_CALATHEA,
        ),
        summary = "Lubi rozproszone światło i wysoką wilgotność powietrza.",
        care = listOf(
            CareNote("Światło", "Średnie, bez bezpośredniego słońca (liście blakną i się zwijają).", CareKind.LIGHT),
            CareNote("Woda", "Lekko wilgotne podłoże, miękka lub filtrowana woda.", CareKind.WATER),
            CareNote("Powietrze", "Wilgotność 60%+ (growbox jej to daje), temperatura 18–27 °C.", CareKind.AIR),
        ),
    ),
    Plant(
        id = "zielistka",
        name = "Zielistka",
        latin = "Chlorophytum comosum",
        light = LightNeeds(
            min = Figure.converted(40, MISSOURI_HOUSEPLANTS),
            max = Figure.converted(150, MISSOURI_HOUSEPLANTS),
            hours = Figure.direct(12, IOWA_SUPPLEMENTAL_LIGHT),
        ),
        toxicity = Toxicity(
            cats = ToxicityLevel.NOT_TOXIC,
            dogs = ToxicityLevel.NOT_TOXIC,
            sourceUrl = ASPCA_SPIDER_PLANT,
        ),
        summary = "Łatwa w uprawie, dobrze rośnie w jasnym rozproszonym świetle.",
        care = listOf(
            CareNote("Światło", "Jasne, rozproszone. Brązowe końcówki to sole w wodzie lub suche powietrze.", CareKind.LIGHT),
            CareNote("Woda", "Gdy wierzchnie 2–3 cm przeschnie. Temperatura 10–27 °C.", CareKind.WATER),
            CareNote("Wskazówki", "Robi rozsady na rozłogach. Posadź je w osobnych doniczkach.", CareKind.TIP),
        ),
    ),
    Plant(
        id = "aloes",
        name = "Aloes / sukulenty",
        latin = "Aloe vera, Haworthia",
        light = LightNeeds(
            min = Figure.converted(150, MISSOURI_HOUSEPLANTS),
            max = Figure.converted(370, IOWA_SUPPLEMENTAL_LIGHT),
            hours = Figure.direct(12, IOWA_SUPPLEMENTAL_LIGHT),
        ),
        toxicity = Toxicity(
            cats = ToxicityLevel.TOXIC,
            dogs = ToxicityLevel.TOXIC,
            sourceUrl = ASPCA_ALOE,
            note = "Aloes jest trujący dla kotów i psów, haworsja nie.",
        ),
        summary = "Wymaga dużo światła i przepuszczalnego podłoża mineralnego.",
        care = listOf(
            CareNote("Światło", "Dużo. Wyciąganie się roślin oznacza za mało światła.", CareKind.LIGHT),
            CareNote("Woda", "Zalej porządnie, potem pozwól całkiem przeschnąć (co 2–3 tygodnie).", CareKind.WATER),
            CareNote("Ziemia", "Mineralna, przepuszczalna. Temperatura 10–30 °C.", CareKind.SOIL),
        ),
    ),
)

fun findPlantById(id: String?): Plant? = PLANTS.firstOrNull { it.id == id }
