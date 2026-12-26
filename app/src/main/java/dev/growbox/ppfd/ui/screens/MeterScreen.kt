package dev.growbox.ppfd.ui.screens

import dev.growbox.ppfd.GUIDE_METER_TITLE
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.growbox.ppfd.GrowthStage
import dev.growbox.ppfd.Plant
import dev.growbox.ppfd.TargetSpec
import dev.growbox.ppfd.model.LightMeterMath
import dev.growbox.ppfd.model.LightMode
import dev.growbox.ppfd.model.LightSource
import dev.growbox.ppfd.model.MeasureResult
import dev.growbox.ppfd.model.Measurement
import dev.growbox.ppfd.model.ResultIcon
import dev.growbox.ppfd.model.ResultTone
import dev.growbox.ppfd.model.formatPl
import dev.growbox.ppfd.model.measureResult
import dev.growbox.ppfd.model.ppfdRangeText
import dev.growbox.ppfd.ui.components.ActionRow
import dev.growbox.ppfd.ui.components.AppIcons
import dev.growbox.ppfd.ui.components.ButtonKind
import dev.growbox.ppfd.ui.components.HoursEditor
import dev.growbox.ppfd.ui.components.LampChips
import dev.growbox.ppfd.ui.components.LightModeSelector
import dev.growbox.ppfd.ui.components.LightScale
import dev.growbox.ppfd.ui.components.StagePickerRow
import dev.growbox.ppfd.ui.components.WideButton
import dev.growbox.ppfd.ui.theme.LocalBotanicalColors
import kotlin.math.roundToInt

/** Everything the measure tab shows. */
data class MeterState(
    val plant: Plant,
    val target: TargetSpec,
    val hasSensor: Boolean,
    val measurement: Measurement,
    /** No stable reading for a long time. */
    val longWait: Boolean,
    /** There is a reading to take if the user does not want to wait. */
    val canShowNow: Boolean,
    val calibrationInvalid: Boolean,
    val mode: LightMode,
    val lightSource: LightSource,
    val lamps: List<LightSource>,
    val hours: Int,
    val autoHours: Boolean,
    /** First-time instructions, or asked for with "Jak mierzyć". */
    val showInstructions: Boolean,
    val detailsOpen: Boolean,
)

/** What the user can do on the measure tab. */
class MeterActions(
    val onMeasure: () -> Unit,
    val onCancel: () -> Unit,
    val onShowNow: () -> Unit,
    val onShowInstructions: () -> Unit,
    val onToggleDetails: () -> Unit,
    val onSelectStage: (GrowthStage) -> Unit,
    val onSelectHours: (Int) -> Unit,
    val onUseAutoHours: () -> Unit,
    val onSelectMode: (LightMode) -> Unit,
    val onSelectLamp: (String) -> Unit,
    val onChangePlant: () -> Unit,
    val onNextPlant: () -> Unit,
    val onOpenPlantDetail: () -> Unit,
    val onOpenPlants: () -> Unit,
    val onOpenCalibration: () -> Unit,
)

@Composable
fun MeterScreen(state: MeterState, actions: MeterActions, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    val measurement = state.measurement
    val instructions = state.showInstructions && measurement == Measurement.Idle && state.hasSensor
    val scroll = rememberScrollState()
    // A new step starts at the top, so the answer is what the user sees.
    val step = if (measurement is Measurement.Held) "held ${measurement.atMs}" else "${measurement is Measurement.Waiting}"
    var shownStep by rememberSaveable { mutableStateOf(step) }
    LaunchedEffect(step) {
        if (step != shownStep) {
            shownStep = step
            scroll.scrollTo(0)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scroll)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Header(
            showHelp = state.hasSensor && !instructions && measurement !is Measurement.Held,
            onHelp = actions.onShowInstructions,
        )

        if (state.calibrationInvalid) {
            Banner(
                icon = Icons.Filled.Warning,
                text = "Zapisana kalibracja jest błędna i nie jest używana.",
                onClick = actions.onOpenCalibration,
            )
        }

        PlantRow(state, instructions, actions.onChangePlant)

        val stage = state.target.stage
        if (stage != null) {
            StagePickerRow(
                stages = state.plant.stages,
                selectedStageId = stage.id,
                onSelectStage = actions.onSelectStage,
            )
        }

        when {
            !state.hasSensor -> NoSensor(actions.onOpenPlants)
            measurement is Measurement.Held -> HeldResult(state, measurement, actions)
            measurement is Measurement.Waiting -> Waiting(state, actions)
            instructions -> Instructions(state, actions)
            else -> Ready(state, actions)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Header(showHelp: Boolean, onHelp: () -> Unit) {
    FlowRow(
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = "Światło roślin",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.align(Alignment.CenterVertically).semantics { heading() },
        )
        if (showHelp) {
            TextButton(onClick = onHelp, modifier = Modifier.heightIn(min = 48.dp)) { Text("Jak mierzyć") }
        }
    }
}

@Composable
private fun PlantRow(state: MeterState, instructions: Boolean, onClick: () -> Unit) {
    val stage = state.target.stage
    ActionRow(
        title = if (stage != null) "$GUIDE_METER_TITLE · ${stage.shortLabel}" else state.plant.name,
        subtitle = when {
            !state.hasSensor || instructions -> "Wybrana roślina"
            state.mode == LightMode.WINDOW -> "Przy oknie"
            else -> "Pod lampą: " + state.lightSource.label.replaceFirstChar { it.lowercase() }
        },
        leading = AppIcons.Leaf,
        badge = true,
        action = "Zmień",
        onClick = onClick,
    )
}

private fun lightName(mode: LightMode) = if (mode == LightMode.LAMP) "lampy" else "okna"

@Composable
private fun Instructions(state: MeterState, actions: MeterActions) {
    val cs = MaterialTheme.colorScheme
    val isLamp = state.mode == LightMode.LAMP
    Text("Skąd pada światło?", style = MaterialTheme.typography.titleLarge, color = cs.onBackground)
    LightModeSelector(selected = state.mode, onSelect = actions.onSelectMode)
    if (isLamp) {
        LampChips(lamps = state.lamps, selectedId = state.lightSource.id, onSelect = actions.onSelectLamp)
        HoursRow(state, actions)
    }
    val steps = buildList {
        add("Połóż telefon przy liściu, ekranem w stronę ${lightName(state.mode)}.")
        if (!isLamp) add("Nie zasłaniaj górnej części ekranu.")
        add("Dotknij „Mierz” i nie ruszaj telefonu.")
    }
    steps.forEachIndexed { index, step ->
        Row(
            modifier = Modifier.semantics(mergeDescendants = true) {},
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("${index + 1}.", style = MaterialTheme.typography.titleMedium, color = cs.primary)
            Text(step, style = MaterialTheme.typography.bodyLarge, color = cs.onBackground)
        }
    }
    WideButton("Mierz", actions.onMeasure, icon = AppIcons.Gauge)
}

@Composable
private fun Ready(state: MeterState, actions: MeterActions) {
    if (state.mode == LightMode.LAMP) HoursRow(state, actions)
    Text(
        text = "Połóż telefon przy liściu, ekranem w stronę ${lightName(state.mode)}.",
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onBackground,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(vertical = 40.dp),
    )
    WideButton("Mierz", actions.onMeasure, icon = AppIcons.Gauge)
}

@Composable
private fun Waiting(state: MeterState, actions: MeterActions) {
    val cs = MaterialTheme.colorScheme
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        CircularProgressIndicator(modifier = Modifier.size(64.dp), strokeWidth = 6.dp)
        Text(
            text = "Czekam na stabilny odczyt",
            style = MaterialTheme.typography.titleLarge,
            color = cs.onBackground,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
        Text(
            text = if (state.longWait) {
                "Światło się zmienia. Sprawdź, czy telefon leży nieruchomo i nic go nie zasłania."
            } else {
                "Trzymaj telefon nieruchomo przy liściu, ekranem w stronę ${lightName(state.mode)}."
            },
            style = MaterialTheme.typography.bodyLarge,
            color = cs.onBackground,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
    }
    if (state.longWait && state.canShowNow) {
        WideButton("Pokaż odczyt teraz", actions.onShowNow, icon = AppIcons.Pause, kind = ButtonKind.OUTLINED)
    }
    WideButton("Anuluj", actions.onCancel, kind = ButtonKind.TEXT)
}

@Composable
private fun NoSensor(onOpenPlants: () -> Unit) {
    AnswerCard(
        headline = "Ten telefon nie ma czujnika światła",
        advice = "Nie zmierzysz nim światła. Opisy roślin nadal działają.",
        icon = ResultIcon.WARNING,
        tone = ResultTone.MID,
    )
    WideButton("Otwórz opisy roślin", onOpenPlants, icon = AppIcons.Leaf)
}

@Composable
private fun HeldResult(state: MeterState, held: Measurement.Held, actions: MeterActions) {
    // Worked out on every change from the held lux, so it always matches what is shown above it.
    val result = measureResult(
        lux = held.lux,
        saturated = held.saturated,
        mode = state.mode,
        factor = state.lightSource.factor,
        minPpfd = state.target.minPpfd,
        maxPpfd = state.target.maxPpfd,
        plantHours = state.target.hours,
        hours = state.hours,
    )
    if (held.early) Banner(AppIcons.Pause, "Odczyt zatrzymany, zanim się ustalił.")
    AnswerCard(result.headline, result.advice, result.icon, result.tone, result.marker, result.notes)
    if (state.mode == LightMode.LAMP) HoursRow(state, actions)
    WideButton("Następna roślina", actions.onNextPlant, icon = AppIcons.Leaf)
    WideButton("Zmierz jeszcze raz", actions.onMeasure, kind = ButtonKind.OUTLINED)
    ActionRow(
        title = "Szczegóły: liczby",
        trailing = if (state.detailsOpen) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
        state = if (state.detailsOpen) "rozwinięte" else "zwinięte",
        onClick = actions.onToggleDetails,
    )
    if (state.detailsOpen) Details(result, state.target, actions.onOpenPlantDetail)
}

@Composable
private fun AnswerCard(
    headline: String,
    advice: String,
    icon: ResultIcon,
    tone: ResultTone,
    marker: Float? = null,
    notes: List<String> = emptyList(),
) {
    val cs = MaterialTheme.colorScheme
    val semantic = LocalBotanicalColors.current
    val (foreground, background) = when (tone) {
        ResultTone.GOOD -> semantic.optimalFg to semantic.optimalBg
        ResultTone.MID -> semantic.warningFg to semantic.warningBg
        ResultTone.BAD -> semantic.dangerFg to semantic.dangerBg
    }
    Surface(
        // A pane title makes screen readers speak the answer when it appears.
        modifier = Modifier.fillMaxWidth().semantics { paneTitle = headline },
        shape = RoundedCornerShape(24.dp),
        color = cs.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, semantic.cardBorder),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                modifier = Modifier.size(48.dp).background(background, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = when (icon) {
                        ResultIcon.DOWN -> AppIcons.ArrowDownTrend
                        ResultIcon.UP -> AppIcons.ArrowUpTrend
                        ResultIcon.OK -> Icons.Filled.CheckCircle
                        ResultIcon.CLOCK -> AppIcons.Clock
                        ResultIcon.WARNING -> Icons.Filled.Warning
                    },
                    contentDescription = null,
                    tint = foreground,
                    modifier = Modifier.size(28.dp),
                )
            }
            Text(
                text = headline,
                style = MaterialTheme.typography.headlineMedium,
                color = cs.onSurface,
                // Not a live region: the pane title above already says it once.
                modifier = Modifier.semantics { heading() },
            )
            Text(advice, style = MaterialTheme.typography.bodyLarge, color = cs.onSurface)
            if (marker != null) LightScale(marker, Modifier.padding(top = 8.dp))
            notes.forEach {
                Text(it, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun HoursRow(state: MeterState, actions: MeterActions) {
    var editing by rememberSaveable { mutableStateOf(false) }
    ActionRow(
        title = "Lampa świeci ${state.hours} h na dobę",
        subtitle = if (state.autoHours) "Tyle, ile dla tej rośliny" else "Ustawione ręcznie",
        leading = AppIcons.Clock,
        action = if (editing) "Gotowe" else "Zmień",
        onClick = { editing = !editing },
    )
    if (editing) {
        HoursEditor(state.hours, state.autoHours, actions.onSelectHours, actions.onUseAutoHours)
    }
}

@Composable
private fun Details(result: MeasureResult, target: TargetSpec, onOpenPlantDetail: () -> Unit) {
    val isLamp = result.mode == LightMode.LAMP
    val atLeast = if (result.saturated) "co najmniej " else ""
    Detail(
        "Światło dla rośliny (PPFD)",
        "$atLeast${result.ppfd.roundToInt()} µmol/m²/s",
        "Tyle światła przydatnego roślinie pada teraz w tym miejscu.",
    )
    val recalculated = isLamp && !result.target.tooFewHours && result.hours != target.hours
    Detail(
        "Cel dla tej rośliny",
        ppfdRangeText(result.target.minPpfd, result.target.maxPpfd),
        if (recalculated) {
            "Zakres przeliczony na ${result.hours} h świecenia."
        } else {
            "Orientacyjny zakres PPFD dla tego gatunku."
        },
    )
    Detail(
        "Jasność (lx)",
        "$atLeast${result.lux.roundToInt()} lx",
        "To, co mierzy czujnik: jak jasne jest światło dla oka.",
    )
    if (isLamp) {
        val dli = LightMeterMath.calculateDli(result.ppfd, result.hours)
        Detail(
            "Dawka dzienna (DLI)",
            atLeast + formatPl("%.1f mol, cel %d–%d", dli, target.minDli, target.maxDli),
            "Suma światła z całego dnia, jeśli lampa świeci ${result.hours} h.",
        )
    } else {
        Detail("Dawka dzienna (DLI)", "nie liczymy", "Przy oknie światło zmienia się w ciągu dnia.")
    }
    ActionRow(
        title = "Jak dbać o tę roślinę",
        leading = AppIcons.Leaf,
        trailing = Icons.AutoMirrored.Filled.KeyboardArrowRight,
        onClick = onOpenPlantDetail,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Detail(label: String, value: String, explanation: String) {
    val cs = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(cs.surfaceContainerLow)
            .semantics(mergeDescendants = true) {}
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        FlowRow(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = cs.onSurface)
            Text(value, style = MaterialTheme.typography.titleSmall, color = cs.onSurface)
        }
        Text(explanation, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
    }
}

@Composable
private fun Banner(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String, onClick: (() -> Unit)? = null) {
    val semantic = LocalBotanicalColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(semantic.warningBg)
            .let { m -> if (onClick != null) m.clickable(role = Role.Button, onClick = onClick).heightIn(min = 48.dp) else m }
            .semantics(mergeDescendants = true) {}
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(icon, contentDescription = null, tint = semantic.warningFg, modifier = Modifier.size(20.dp))
        Text(
            text,
            style = MaterialTheme.typography.labelLarge,
            color = semantic.warningFg,
            modifier = Modifier.weight(1f),
        )
        if (onClick != null) {
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = semantic.warningFg,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}
