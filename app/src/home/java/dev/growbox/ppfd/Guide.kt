package dev.growbox.ppfd

import dev.growbox.ppfd.model.Figure
import dev.growbox.ppfd.model.LightNeeds
import dev.growbox.ppfd.model.Toxicity
import dev.growbox.ppfd.model.ToxicityLevel

// The home flavor's staged guide. The store flavor has its own, empty, Guide.kt.
// Nothing here may call into Plants.kt while initialising: PLANTS reads GUIDE_PLANTS.

// Pages behind the figures below.
private const val RODRIGUEZ_MORRISON_2021 =
    "https://www.frontiersin.org/journals/plant-science/articles/10.3389/fpls.2021.646020/full"
private const val ASPCA_MARIJUANA =
    "https://www.aspca.org/pet-care/animal-poison-control/toxic-and-non-toxic-plants/marijuana"
private const val WAGENINGEN_THESIS =
    "https://edepot.wur.nl/706571"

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
        stageNote = "Odmiany automatyczne (autoflower): zwykle 18/6 lub 20/4 od pierwszego dnia. Przy 20/4 celuj w 150–250 µmol/m²/s, aby nie przekroczyć DLI.",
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
        stageNote = "Odmiany automatyczne z reguły nie nadają się do klonowania — zakwitają zgodnie z wiekiem rośliny matecznej.",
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
        stageNote = "Odmiany automatyczne: 18/6 lub 20/4. Przy 20/4 trzymaj 300–500 µmol/m²/s.",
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
        stageNote = "Odmiany automatyczne nie wymagają 12/12 — zostają na 18/6 lub 20/4. Obniż docelowe PPFD do ok. 500–650 µmol/m²/s.",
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
        stageNote = "Odmiany automatyczne (18/6 lub 20/4): trzymaj ok. 550–700 µmol/m²/s.",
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
        stageNote = "Rośliny mateczne prowadzi się wyłącznie z odmian fotoperiodycznych — odmiany automatyczne nie utrzymają stałej fazy wegetatywnej.",
        care = stageCare(
            distance = "Około 45–60 cm przy umiarkowanej mocy (40–60%). Celem jest równomierny wzrost zdrowych, elastycznych pędów na klony, a nie maksymalne tempo.",
            tooLow = "Wiotkie, wyciągnięte odrosty z dużymi odstępami między węzłami, które wolniej i słabiej się ukorzeniają.",
            tooHigh = "Zbyt szybki przyrost wymagający ciągłego cięcia, szybkie drewnienie łodyg oraz podwyższone zapotrzebowanie na nawozy.",
            last = CareNote("Utrzymanie i cięcie", "Temperatura 21–26 °C, wilgotność 50–65%. Regularne przycinanie korony i umiarkowane nawożenie utrzymują zwartą formę przez wiele miesięcy.", CareKind.TIP),
        ),
    ),
)

val GUIDE_STAGES: List<GrowthStage> = CANNABIS_STAGES

internal val GUIDE_PLANTS: List<Plant> = listOf(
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
        toxicity = Toxicity(ToxicityLevel.TOXIC, ToxicityLevel.TOXIC, ASPCA_MARIJUANA),
        summary = "6 faz wzrostu od siewki i klonu po późne kwitnienie (bez CO₂).",
        care = emptyList(),
        stages = CANNABIS_STAGES,
    ),
)

internal const val DEFAULT_STAGE_ID = "vegetative"
internal const val GUIDE_CATEGORY_LABEL = "Konopie · fazy"
internal const val GUIDE_METER_TITLE = "Konopie"
internal const val STAGE_NOTE_TITLE = "Autoflower (odmiany automatyczne)"
internal const val SEARCH_HINT = "Szukaj rośliny, fazy lub nazwy łacińskiej..."
internal const val DARK_THEME_LAMPS = "przy lampach w growboxie"
