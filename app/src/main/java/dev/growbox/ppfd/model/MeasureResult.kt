package dev.growbox.ppfd.model

enum class ResultTone { GOOD, MID, BAD }

enum class ResultIcon { DOWN, UP, OK, CLOCK, WARNING }

/** What a held reading means for the plant: the sentence first, the numbers behind it. */
data class MeasureResult(
    val headline: String,
    val advice: String,
    val icon: ResultIcon,
    val tone: ResultTone,
    /** Small print under the advice, one line each. */
    val notes: List<String>,
    /** Place on the dark-bright scale from 0 to 1, or null when no scale can be drawn. */
    val marker: Float?,
    val lux: Float,
    val saturated: Boolean,
    val ppfd: Double,
    val target: PpfdTarget,
    val mode: LightMode,
    val hours: Int,
)

private const val WINDOW_NOTE = "Szacunek. Dotyczy tej chwili, nie całego dnia."
private const val LAMP_NOTE = "Szacunek z czujnika telefonu, dla miejsca pomiaru."
private const val SATURATED_NOTE = "Czujnik jest na maksimum, światła może być dużo więcej."

private class Answer(val headline: String, val advice: String, val icon: ResultIcon, val tone: ResultTone)

/**
 * Judges a reading of [lux] for a plant that wants [minPpfd]–[maxPpfd] over [plantHours] a day.
 * [hours] only matters under a lamp; a window is judged against the plant's own range.
 */
fun measureResult(
    lux: Float,
    saturated: Boolean,
    mode: LightMode,
    factor: Double,
    minPpfd: Int,
    maxPpfd: Int,
    plantHours: Int,
    hours: Int,
): MeasureResult {
    val isLamp = mode == LightMode.LAMP
    val ppfd = LightMeterMath.calculatePpfd(lux.toDouble(), factor)
    val target = if (isLamp) {
        ppfdTargetForHours(minPpfd, maxPpfd, plantHours, hours)
    } else {
        PpfdTarget(minPpfd, maxPpfd)
    }
    val tooFewHours = isLamp && target.tooFewHours
    val cannotJudge = saturated && ppfd <= target.maxPpfd
    val answer = when {
        tooFewHours -> Answer(
            "Lampa świeci za krótko dla tej rośliny",
            "Ustaw $plantHours h na dobę i zmierz jeszcze raz.",
            ResultIcon.CLOCK,
            ResultTone.MID,
        )
        saturated && ppfd > target.maxPpfd -> Answer(
            if (isLamp) "Za jasno dla tej rośliny" else "Teraz za jasno dla tej rośliny",
            tooBrightAdvice(isLamp),
            ResultIcon.UP,
            ResultTone.BAD,
        )
        cannotJudge -> Answer(
            "Nie da się ocenić: czujnik jest na maksimum",
            "Światła może być dużo więcej, niż pokazuje ten telefon.",
            ResultIcon.WARNING,
            ResultTone.MID,
        )
        else -> verdictAnswer(
            LightMeterMath.evaluatePpfd(ppfd, target.minPpfd, target.maxPpfd),
            isLamp,
            plantHours,
            hours,
        )
    }
    val notes = buildList {
        add(if (isLamp) LAMP_NOTE else WINDOW_NOTE)
        if (saturated && !cannotJudge && !tooFewHours) add(SATURATED_NOTE)
    }
    return MeasureResult(
        headline = answer.headline,
        advice = answer.advice,
        icon = answer.icon,
        tone = answer.tone,
        notes = notes,
        marker = if (tooFewHours || cannotJudge) null else scaleMarker(ppfd, target.minPpfd, target.maxPpfd),
        lux = lux,
        saturated = saturated,
        ppfd = ppfd,
        target = target,
        mode = mode,
        hours = hours,
    )
}

private fun tooBrightAdvice(isLamp: Boolean) = if (isLamp) {
    "Odsuń lampę od rośliny i zmierz jeszcze raz."
} else {
    "Odsuń ją trochę od okna i zmierz jeszcze raz."
}

private fun verdictAnswer(verdict: LightVerdict, isLamp: Boolean, plantHours: Int, hours: Int): Answer {
    fun headline(text: String) = if (isLamp) text.replaceFirstChar { it.uppercase() } else "Teraz $text"
    val slight = verdict == LightVerdict.SLIGHTLY_LOW || verdict == LightVerdict.SLIGHTLY_HIGH
    val tone = if (slight) ResultTone.MID else ResultTone.BAD
    val degree = if (slight) "trochę " else ""
    return when (verdict) {
        LightVerdict.TOO_DARK, LightVerdict.SLIGHTLY_LOW -> Answer(
            headline("${degree}za ciemno dla tej rośliny"),
            when {
                !isLamp -> "Przysuń ją bliżej okna i zmierz jeszcze raz."
                hours < plantHours -> "Przysuń lampę bliżej albo świeć $plantHours h na dobę."
                else -> "Przysuń lampę bliżej rośliny i zmierz jeszcze raz."
            },
            ResultIcon.DOWN,
            tone,
        )
        LightVerdict.OPTIMAL -> Answer(
            headline("światła jest w sam raz"),
            if (isLamp) {
                "Zostaw lampę tam, gdzie jest, i świeć $hours h na dobę."
            } else {
                "Na razie nic nie zmieniaj. Sprawdź też o innej porze dnia."
            },
            ResultIcon.OK,
            ResultTone.GOOD,
        )
        LightVerdict.SLIGHTLY_HIGH, LightVerdict.TOO_BRIGHT -> Answer(
            headline("${degree}za jasno dla tej rośliny"),
            tooBrightAdvice(isLamp),
            ResultIcon.UP,
            tone,
        )
    }
}

/**
 * The scale has three parts of equal width: 0 to [minPpfd], the plant's range, and from
 * [maxPpfd] to the end of the scale. A reading beyond the end stays at the edge.
 */
fun scaleMarker(ppfd: Double, minPpfd: Int, maxPpfd: Int): Float {
    val third = 1.0 / 3.0
    val position = when {
        ppfd < minPpfd -> third * ppfd / minPpfd
        ppfd > maxPpfd -> {
            val end = LightMeterMath.gaugeScaleMax(maxPpfd).toDouble()
            2 * third + third * (ppfd - maxPpfd) / (end - maxPpfd)
        }
        minPpfd == maxPpfd -> 0.5
        else -> third + third * (ppfd - minPpfd) / (maxPpfd - minPpfd)
    }
    return position.coerceIn(0.0, 1.0).toFloat()
}
