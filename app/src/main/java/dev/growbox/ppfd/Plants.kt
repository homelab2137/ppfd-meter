package dev.growbox.ppfd

import dev.growbox.ppfd.model.LightMeterMath
import kotlin.math.roundToInt

enum class PlantCategory(val label: String) {
    CANNABIS("Konopie · fazy"),
    TROPICAL("Doniczkowe"),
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
    val minPpfd: Int,
    val maxPpfd: Int,
    val minDli: Int,
    val maxDli: Int,
    val photoperiod: String,
    val hours: Int,
    val lightDistanceHint: String,
    val autoflowerNote: String,
    val care: List<CareNote>,
)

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
    val lightDistanceHint: String?,
    val autoflowerNote: String?,
    val care: List<CareNote>,
    val stage: GrowthStage?,
)

/**
 * Target PPFD in µmol/m²/s at canopy level.
 * Horticultural reference ranges for houseplants and growth stages.
 */
data class Plant(
    val id: String,
    val name: String,
    val latin: String,
    val category: PlantCategory,
    val minPpfd: Int,
    val maxPpfd: Int,
    val hours: Int,
    val photoperiod: String = "$hours h/dobę",
    val minDli: Int = LightMeterMath.calculateDli(minPpfd.toDouble(), hours).roundToInt().coerceAtLeast(1),
    val maxDli: Int = LightMeterMath.calculateDli(maxPpfd.toDouble(), hours).roundToInt().coerceAtLeast(2),
    val summary: String,
    val care: List<CareNote>,
    val stages: List<GrowthStage> = emptyList(),
) {
    val hasStages: Boolean get() = stages.isNotEmpty()

    fun resolveTarget(stageId: String?): TargetSpec {
        if (stages.isEmpty()) {
            return TargetSpec(
                minPpfd = minPpfd,
                maxPpfd = maxPpfd,
                minDli = minDli,
                maxDli = maxDli,
                photoperiod = photoperiod,
                hours = hours,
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
            lightDistanceHint = stage.lightDistanceHint,
            autoflowerNote = stage.autoflowerNote,
            care = stage.care,
            stage = stage,
        )
    }

    fun defaultStage(): GrowthStage =
        stages.firstOrNull { it.id == "vegetative" } ?: stages.first()
}

val CANNABIS_STAGES: List<GrowthStage> = listOf(
    GrowthStage(
        id = "seedling",
        name = "Sadzonka / kiełkowanie",
        shortLabel = "Sadzonka",
        subtitle = "Pierwsze 1–2 tygodnie po wykiełkowaniu",
        minPpfd = 100,
        maxPpfd = 300,
        minDli = 10,
        maxDli = 18,
        photoperiod = "18/6",
        hours = 18,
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
        minPpfd = 75,
        maxPpfd = 150,
        minDli = 5,
        maxDli = 10,
        photoperiod = "18/6",
        hours = 18,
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
        minPpfd = 300,
        maxPpfd = 600,
        minDli = 20,
        maxDli = 38,
        photoperiod = "18/6",
        hours = 18,
        lightDistanceHint = "Zwykle 40–60 cm przy 50–75% mocy panelu LED; utrzymuj równą wysokość korony.",
        autoflowerNote = "Odmiany automatyczne: 18/6 lub 20/4. Przy 20/4 trzymaj 300–500 µmol/m²/s, aby DLI pozostało w okolicy 25–36 mol/m²/dobę.",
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
        minPpfd = 600,
        maxPpfd = 850,
        minDli = 26,
        maxDli = 37,
        photoperiod = "12/12",
        hours = 12,
        lightDistanceHint = "Zwykle 30–45 cm (75–90% mocy LED); kontroluj wysokość co 2–3 dni podczas stretchu.",
        autoflowerNote = "Odmiany automatyczne nie wymagają 12/12 — zostają na 18/6 lub 20/4. Obniż docelowe PPFD do ok. 500–650 µmol/m²/s, by zmieścić się w DLI 32–42 mol/m²/dobę.",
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
        minPpfd = 700,
        maxPpfd = 950,
        minDli = 30,
        maxDli = 41,
        photoperiod = "12/12",
        hours = 12,
        lightDistanceHint = "Zwykle 25–40 cm (85–100% mocy). Bez CO₂ nie przekraczaj ~950–1000 PPFD; pod koniec można zmniejszyć do ~700.",
        autoflowerNote = "Odmiany automatyczne (18/6 lub 20/4): trzymaj ok. 550–700 µmol/m²/s, aby DLI pozostało w granicach 38–45 mol/m²/dobę bez stresu świetlnego.",
        care = listOf(
            CareNote(
                title = "Odległość i ustawienie lampy",
                body = "Około 25–40 cm przy 85–100% mocy LED. Powyżej ~950–1000 µmol/m²/s bez dodatkowego CO₂ roślina nie wykorzystuje nadmiaru fotonów. W ostatnich 1–2 tygodniach obniżenie do ok. 650–800 PPFD pomaga ograniczyć utratę lotnych związków.",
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
        minPpfd = 250,
        maxPpfd = 450,
        minDli = 16,
        maxDli = 29,
        photoperiod = "18/6",
        hours = 18,
        lightDistanceHint = "Około 45–60 cm przy 40–60% mocy LED — stabilny, kontrolowany przyrost.",
        autoflowerNote = "Rośliny mateczne prowadzi się wyłącznie z odmian fotoperiodycznych — odmiany automatyczne nie utrzymają stałej fazy wegetatywnej.",
        care = listOf(
            CareNote(
                title = "Odległość i ustawienie lampy",
                body = "Około 45–60 cm przy umiarkowanej mocy (40–60%). Celem jest równomierny wzrost zdrowych, elastycznych pędów na sadzonki, a nie maksymalne tempo.",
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
        category = PlantCategory.CANNABIS,
        minPpfd = 75,
        maxPpfd = 950,
        hours = 18,
        photoperiod = "18/6 · 12/12",
        minDli = 5,
        maxDli = 41,
        summary = "6 faz wzrostu od sadzonki i klonu po późne kwitnienie (bez CO₂).",
        care = emptyList(),
        stages = CANNABIS_STAGES,
    ),
    Plant(
        id = "monstera",
        name = "Monstera",
        latin = "Monstera deliciosa",
        category = PlantCategory.TROPICAL,
        minPpfd = 150,
        maxPpfd = 300,
        hours = 12,
        summary = "Jasne, rozproszone światło sprzyja dużym liściom z nacięciami.",
        care = listOf(
            CareNote("Światło", "Jasne, rozproszone. Poniżej ok. 100 PPFD rośnie słabo, a liście są małe i nie mają nacięć. Nacięcia pojawiają się od 150.", CareKind.LIGHT),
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
        category = PlantCategory.TROPICAL,
        minPpfd = 100,
        maxPpfd = 250,
        hours = 12,
        summary = "Odporne pnącze; pstre odmiany wymagają więcej światła.",
        care = listOf(
            CareNote("Światło", "Zniesie cień, ale pstre liście blakną poniżej ok. 75 PPFD. Najlepiej 100–250.", CareKind.LIGHT),
            CareNote("Woda", "Gdy wierzchnie 2–3 cm przeschnie. Przelanie (żółte liście, miękkie pędy) to główny zabójca.", CareKind.WATER),
            CareNote("Powietrze", "Zwykła wilgotność. Temperatura 15–30 °C.", CareKind.AIR),
            CareNote("Wskazówki", "Rozmnażanie: odetnij pęd pod węzłem i ukorzeń w wodzie (2–3 tygodnie). Trujący dla kotów i psów.", CareKind.TIP),
        ),
    ),
    Plant(
        id = "filodendron",
        name = "Filodendron",
        latin = "Philodendron hederaceum",
        category = PlantCategory.TROPICAL,
        minPpfd = 100,
        maxPpfd = 250,
        hours = 12,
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
        category = PlantCategory.TROPICAL,
        minPpfd = 150,
        maxPpfd = 300,
        hours = 12,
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
        category = PlantCategory.HIGH_LIGHT,
        minPpfd = 200,
        maxPpfd = 400,
        hours = 12,
        summary = "Światłolubny i wrażliwy na spadki poniżej 150 PPFD.",
        care = listOf(
            CareNote("Światło", "Potrzebuje dużo, to najbardziej kapryśna roślina na liście. Poniżej 150 PPFD zrzuca liście.", CareKind.LIGHT),
            CareNote("Woda", "Równomiernie, gdy wierzchnie 5 cm przeschnie. Nigdy w błocie.", CareKind.WATER),
            CareNote("Powietrze", "Wilgotność 40%+, temperatura 18–27 °C. Unikaj przeciągów.", CareKind.AIR),
            CareNote("Wskazówki", "Obracaj co tydzień. Nie przestawiaj bez potrzeby.", CareKind.TIP),
        ),
    ),
    Plant(
        id = "sansewieria",
        name = "Sansewieria",
        latin = "Dracaena trifasciata",
        category = PlantCategory.LOW_LIGHT,
        minPpfd = 50,
        maxPpfd = 200,
        hours = 10,
        summary = "Bardzo tolerancyjna na słabsze światło i rzadkie podlewanie.",
        care = listOf(
            CareNote("Światło", "Bardzo tolerancyjna. Poniżej 50 PPFD prawie nie rośnie.", CareKind.LIGHT),
            CareNote("Woda", "Dopiero gdy ziemia całkiem wyschnie (co 2–4 tygodnie, zimą rzadko). Jedyne realne ryzyko to gnicie od przelania.", CareKind.WATER),
            CareNote("Ziemia", "Lekka, szybko przepuszczalna. Temperatura 12–32 °C.", CareKind.SOIL),
        ),
    ),
    Plant(
        id = "zamiokulkas",
        name = "Zamiokulkas",
        latin = "Zamioculcas zamiifolia",
        category = PlantCategory.LOW_LIGHT,
        minPpfd = 50,
        maxPpfd = 150,
        hours = 10,
        summary = "Świetny do półcienia; kłącza magazynują wodę.",
        care = listOf(
            CareNote("Światło", "Małe do średniego. Mocne słońce przypala.", CareKind.LIGHT),
            CareNote("Woda", "Co 2–3 tygodnie, po całkowitym przeschnięciu (kłącza magazynują wodę).", CareKind.WATER),
            CareNote("Wskazówki", "Prawie nie do zabicia. Żółknięcie oznacza za dużo wody. Trujący.", CareKind.TIP),
        ),
    ),
    Plant(
        id = "skrzydlokwiat",
        name = "Skrzydłokwiat",
        latin = "Spathiphyllum",
        category = PlantCategory.LOW_LIGHT,
        minPpfd = 75,
        maxPpfd = 150,
        hours = 12,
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
        category = PlantCategory.LOW_LIGHT,
        minPpfd = 75,
        maxPpfd = 150,
        hours = 12,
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
        category = PlantCategory.TROPICAL,
        minPpfd = 100,
        maxPpfd = 250,
        hours = 12,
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
        category = PlantCategory.HIGH_LIGHT,
        minPpfd = 300,
        maxPpfd = 600,
        hours = 12,
        summary = "Wymaga dużo światła i przepuszczalnego podłoża mineralnego.",
        care = listOf(
            CareNote("Światło", "Dużo. Wyciąganie się roślin oznacza za mało światła.", CareKind.LIGHT),
            CareNote("Woda", "Zalej porządnie, potem pozwól całkiem przeschnąć (co 2–3 tygodnie).", CareKind.WATER),
            CareNote("Ziemia", "Mineralna, przepuszczalna. Temperatura 10–30 °C.", CareKind.SOIL),
        ),
    ),
)

fun findPlantById(id: String?): Plant? = PLANTS.firstOrNull { it.id == id }
