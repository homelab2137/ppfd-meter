package dev.growbox.ppfd.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.growbox.ppfd.GrowthStage
import dev.growbox.ppfd.Plant
import dev.growbox.ppfd.TargetSpec
import dev.growbox.ppfd.model.LightMeterMath
import dev.growbox.ppfd.model.LightMode
import dev.growbox.ppfd.model.PpfdTarget
import dev.growbox.ppfd.model.ppfdRangeText
import dev.growbox.ppfd.model.ppfdTargetForHours
import dev.growbox.ppfd.model.LightSource
import dev.growbox.ppfd.model.LightVerdict
import dev.growbox.ppfd.ui.components.AppIcons
import dev.growbox.ppfd.ui.components.AutoflowerCallout
import dev.growbox.ppfd.ui.components.BotanicalCard
import dev.growbox.ppfd.ui.components.CareNoteRow
import dev.growbox.ppfd.ui.components.LampChips
import dev.growbox.ppfd.ui.components.LightModeSelector
import dev.growbox.ppfd.ui.components.PpfdArcGauge
import dev.growbox.ppfd.ui.components.StagePickerRow
import dev.growbox.ppfd.ui.theme.LocalBotanicalColors
import java.util.Locale

private val QUICK_HOURS_OPTIONS = listOf(10, 12, 16, 18, 20, 24)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MeterScreen(
    plant: Plant,
    target: TargetSpec,
    hasSensor: Boolean,
    lux: Float?,
    saturated: Boolean,
    calibrationInvalid: Boolean,
    mode: LightMode,
    lightSource: LightSource,
    lamps: List<LightSource>,
    hours: Int,
    autoHours: Boolean,
    isFrozen: Boolean,
    onToggleFreeze: () -> Unit,
    onSelectStage: (GrowthStage) -> Unit,
    onSelectHours: (Int) -> Unit,
    onUseAutoHours: () -> Unit,
    onSelectMode: (LightMode) -> Unit,
    onSelectLamp: (String) -> Unit,
    onOpenPlantPicker: () -> Unit,
    onOpenPlantDetail: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val semantic = LocalBotanicalColors.current
    val isLamp = mode == LightMode.LAMP
    val ppfd = lux?.let { LightMeterMath.calculatePpfd(it.toDouble(), lightSource.factor) }
    val dli = LightMeterMath.calculateDli(ppfd ?: 0.0, hours)
    // Hours only mean something for a lamp; a window is judged against the plant's own range.
    val (minPpfd, maxPpfd, tooFewHours) = if (isLamp) {
        ppfdTargetForHours(target.minPpfd, target.maxPpfd, target.hours, hours)
    } else {
        PpfdTarget(target.minPpfd, target.maxPpfd)
    }
    val verdict = LightMeterMath.evaluatePpfd(ppfd ?: 0.0, minPpfd, maxPpfd)
    val dliVerdict = LightMeterMath.evaluateDli(dli, target.minDli, target.maxDli)
    var showHoursPicker by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Header row: App title + live status + Hold/Freeze toggle
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Światło roślin",
                    style = MaterialTheme.typography.headlineMedium,
                    color = cs.onBackground,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(top = 2.dp),
                ) {
                    val dotColor = when {
                        !hasSensor -> semantic.dangerFg
                        isFrozen || lux == null -> semantic.warningFg
                        else -> semantic.optimalFg
                    }
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .background(dotColor, CircleShape),
                    )
                    Text(
                        text = when {
                            !hasSensor -> "Brak czujnika światła"
                            isFrozen -> "Odczyt wstrzymany"
                            lux == null -> "Czekam na odczyt"
                            else -> "Pomiar na żywo"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = cs.onSurfaceVariant,
                    )
                }
            }

            if (hasSensor && (lux != null || isFrozen)) {
                Surface(
                    onClick = onToggleFreeze,
                    shape = RoundedCornerShape(999.dp),
                    color = if (isFrozen) cs.tertiaryContainer else cs.surfaceContainerLow,
                    border = BorderStroke(
                        1.dp,
                        if (isFrozen) cs.tertiary.copy(alpha = 0.4f) else semantic.cardBorder,
                    ),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = if (isFrozen) AppIcons.Play else AppIcons.Pause,
                            contentDescription = null,
                            tint = if (isFrozen) cs.onTertiaryContainer else cs.onSurface,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = if (isFrozen) "Wznów" else "Zatrzymaj",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isFrozen) cs.onTertiaryContainer else cs.onSurface,
                        )
                    }
                }
            }
        }

        if (calibrationInvalid) {
            WarningNote(
                text = "Zapisana kalibracja jest błędna i nie jest używana. Skalibruj ponownie lub usuń ją w ustawieniach.",
                onClick = onOpenSettings,
            )
        }

        // Window or lamp
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            LightModeSelector(selected = mode, onSelect = onSelectMode)
            if (isLamp) {
                LampChips(lamps = lamps, selectedId = lightSource.id, onSelect = onSelectLamp)
            }
        }

        // Active plant selector card
        BotanicalCard(
            onClick = onOpenPlantPicker,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Surface(
                    color = cs.primaryContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.size(44.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = AppIcons.Leaf,
                            contentDescription = null,
                            tint = cs.onPrimaryContainer,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (target.stage != null) {
                            "Konopie · ${target.stage.name}"
                        } else {
                            plant.name
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = cs.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = plant.latin,
                        style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic),
                        color = cs.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Surface(
                    color = cs.surfaceContainerLow,
                    shape = RoundedCornerShape(999.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(start = 10.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Zmień",
                            style = MaterialTheme.typography.labelMedium,
                            color = cs.primary,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = cs.primary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }

        // Growth stage picker shown directly on meter when multi-stage plant (Cannabis) is active
        if (plant.hasStages && target.stage != null) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Faza wzrostu (bez suplementacji CO₂)",
                    style = MaterialTheme.typography.labelMedium,
                    color = cs.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
                StagePickerRow(
                    stages = plant.stages,
                    selectedStageId = target.stage.id,
                    onSelectStage = onSelectStage,
                )
            }
        }

        // Hero PPFD instrument card
        BotanicalCard(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 18.dp)) {
            PpfdArcGauge(
                ppfd = ppfd,
                minPpfd = minPpfd,
                maxPpfd = maxPpfd,
                hasSensor = hasSensor,
                verdict = verdict,
                saturated = saturated,
            )

            if (saturated) {
                Spacer(Modifier.height(10.dp))
                WarningNote(
                    text = "Czujnik jest na maksimum. Prawdziwa wartość może być dużo wyższa.",
                )
            }

            if (tooFewHours) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Za mało godzin świecenia dla tej rośliny. Wydłuż czas.",
                    style = MaterialTheme.typography.bodySmall,
                    color = semantic.warningFg,
                )
            }

            if (!isLamp) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Ocena dotyczy światła w tej chwili. Jeden pomiar nie mówi, ile światła " +
                        "jest przez cały dzień — zmierz rano, w południe i po południu.",
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                )
            }

            Spacer(Modifier.height(16.dp))
            HorizontalDivider(color = semantic.cardBorder)
            Spacer(Modifier.height(14.dp))

            // 3 compact instrument metrics: Target PPFD | Live/Target DLI | Photoperiod
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MetricTile(
                    label = "Cel PPFD",
                    value = ppfdRangeText(minPpfd, maxPpfd),
                    sub = "µmol/m²/s",
                    modifier = Modifier.weight(1f),
                )
                if (isLamp) {
                    MetricTile(
                        label = "DLI (${hours} h)",
                        value = if (ppfd != null) String.format(Locale.US, "%.1f", dli) else "--",
                        sub = "cel ${target.minDli}–${target.maxDli} mol",
                        accentColor = if (ppfd != null && !saturated) semantic.fgFor(dliVerdict) else cs.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    MetricTile(
                        label = "Fotoperiod",
                        value = "$hours h",
                        sub = if (autoHours) "auto" else "ręcznie",
                        isInteractive = true,
                        onClick = { showHoursPicker = !showHoursPicker },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            if (isLamp && showHoursPicker) {
                Spacer(Modifier.height(10.dp))
                Surface(
                    color = cs.surfaceContainerLow,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "Godziny świecenia lampy (zmieniają DLI i cel PPFD)",
                            style = MaterialTheme.typography.labelMedium,
                            color = cs.onSurfaceVariant,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            FilterChip(
                                selected = autoHours,
                                onClick = {
                                    onUseAutoHours()
                                    showHoursPicker = false
                                },
                                label = { Text("Auto", style = MaterialTheme.typography.labelMedium) },
                            )
                            QUICK_HOURS_OPTIONS.forEach { preset ->
                                FilterChip(
                                    selected = !autoHours && hours == preset,
                                    onClick = {
                                        onSelectHours(preset)
                                        showHoursPicker = false
                                    },
                                    label = {
                                        Text(
                                            text = "$preset h",
                                            style = MaterialTheme.typography.labelMedium,
                                        )
                                    },
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            // Subtle technical sensor line (tappable to open calibration/settings)
            Surface(
                onClick = onOpenSettings,
                shape = RoundedCornerShape(12.dp),
                color = cs.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = String.format(
                            Locale.US,
                            "%s · %s",
                            lightSource.label,
                            when {
                                !hasSensor -> "brak czujnika"
                                lux == null -> "-- lx"
                                else -> String.format(Locale.US, "%.0f lx", lux)
                            },
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    Icon(
                        imageVector = AppIcons.Tune,
                        contentDescription = "Ustawienia",
                        tint = cs.primary,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }

        // Quick care tips card for current plant / stage
        BotanicalCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = if (target.stage != null) {
                        "Wskazówki · ${target.stage.shortLabel}"
                    } else {
                        "Jak dbać"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    color = cs.onSurface,
                )
                Text(
                    text = target.photoperiod,
                    style = MaterialTheme.typography.labelMedium,
                    color = cs.primary,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            if (target.stage != null) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = target.stage.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                )
            }

            Spacer(Modifier.height(12.dp))

            // Show the first 2-3 most actionable notes (distance + signs of too little/too much light)
            val previewNotes = target.care.take(if (target.stage != null) 3 else 2)
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                previewNotes.forEach { note ->
                    CareNoteRow(note = note)
                }
            }

            if (target.autoflowerNote != null) {
                Spacer(Modifier.height(12.dp))
                AutoflowerCallout(note = target.autoflowerNote)
            }

            Spacer(Modifier.height(14.dp))
            FilledTonalButton(
                onClick = onOpenPlantDetail,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
            ) {
                Text(
                    text = if (target.stage != null) {
                        "Pełny poradnik faz i pielęgnacji"
                    } else {
                        "Pełny poradnik pielęgnacji"
                    },
                    style = MaterialTheme.typography.labelLarge,
                )
                Spacer(Modifier.width(4.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        // Compact sensor placement & accuracy guidance
        Text(
            text = "Połóż telefon płasko przy liściach, czujnikiem do " +
                "${if (isLamp) "lampy" else "okna"}. Wynik i zakresy to szacunek.",
            style = MaterialTheme.typography.bodySmall,
            color = cs.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
        )
        Spacer(Modifier.height(4.dp))
    }
}

@Composable
private fun WarningNote(text: String, onClick: (() -> Unit)? = null) {
    val semantic = LocalBotanicalColors.current
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = semantic.warningFg,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(semantic.bgFor(LightVerdict.SLIGHTLY_HIGH))
            .let { m -> if (onClick != null) m.clickable(onClick = onClick) else m }
            .padding(horizontal = 12.dp, vertical = 8.dp),
    )
}

@Composable
private fun MetricTile(
    label: String,
    value: String,
    sub: String,
    modifier: Modifier = Modifier,
    accentColor: androidx.compose.ui.graphics.Color? = null,
    isInteractive: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val cs = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(14.dp)
    val baseModifier = modifier
        .clip(shape)
        .background(cs.surfaceContainerLow)
        .let { m -> if (onClick != null) m.clickable(onClick = onClick) else m }
        .padding(horizontal = 10.dp, vertical = 10.dp)

    Column(
        modifier = baseModifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (isInteractive) cs.primary else cs.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum",
            ),
            color = accentColor ?: cs.onSurface,
            maxLines = 1,
        )
        Text(
            text = sub,
            style = MaterialTheme.typography.labelSmall,
            color = cs.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
