package dev.growbox.ppfd.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import dev.growbox.ppfd.ui.components.isLargeFont
import dev.growbox.ppfd.ui.components.AppIcons
import dev.growbox.ppfd.ui.components.AutoflowerCallout
import dev.growbox.ppfd.ui.components.BotanicalCard
import dev.growbox.ppfd.ui.components.SourcesCard
import dev.growbox.ppfd.ui.components.ToxicityCard
import dev.growbox.ppfd.ui.components.CareNoteRow
import dev.growbox.ppfd.ui.components.MiniRangeBar
import dev.growbox.ppfd.ui.components.StagePickerRow
import dev.growbox.ppfd.ui.theme.LocalBotanicalColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlantDetailScreen(
    plant: Plant,
    initialStageId: String?,
    onBack: () -> Unit,
    onApplyForMeter: (Plant, GrowthStage?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val semantic = LocalBotanicalColors.current
    var selectedStageId by remember(plant.id, initialStageId) {
        mutableStateOf(
            if (plant.hasStages) {
                plant.stages.firstOrNull { it.id == initialStageId }?.id ?: plant.defaultStage().id
            } else {
                null
            },
        )
    }
    val target = remember(plant, selectedStageId) { plant.resolveTarget(selectedStageId) }

    Scaffold(
        modifier = modifier,
        containerColor = cs.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = plant.name,
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = if (isLargeFont()) 2 else 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = plant.latin,
                            style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic),
                            color = cs.onSurfaceVariant,
                            maxLines = if (isLargeFont()) 2 else 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Wstecz",
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = cs.background,
                    titleContentColor = cs.onBackground,
                ),
            )
        },
        bottomBar = {
            Surface(
                color = cs.surface,
                shadowElevation = 6.dp,
                tonalElevation = 2.dp,
            ) {
                Column(modifier = Modifier.navigationBarsPadding()) {
                    HorizontalDivider(color = semantic.cardBorder)
                    Button(
                        onClick = { onApplyForMeter(plant, target.stage) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                            .heightIn(min = 52.dp),
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        Icon(
                            imageVector = AppIcons.Gauge,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (target.stage != null) {
                                "Mierz dla fazy: ${target.stage.shortLabel}"
                            } else {
                                "Mierz światło dla tej rośliny"
                            },
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Stage picker for multi-stage plants (Cannabis)
            if (plant.hasStages && target.stage != null) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Wybierz fazę wzrostu",
                        style = MaterialTheme.typography.labelLarge,
                        color = cs.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                    StagePickerRow(
                        stages = plant.stages,
                        selectedStageId = target.stage.id,
                        onSelectStage = { selectedStageId = it.id },
                    )
                }
            }

            // Target specifications card
            BotanicalCard {
                if (target.stage != null) {
                    Text(
                        text = target.stage.name,
                        style = MaterialTheme.typography.titleLarge,
                        color = cs.onSurface,
                    )
                    Text(
                        text = target.stage.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                        modifier = Modifier.padding(top = 2.dp, bottom = 12.dp),
                    )
                } else {
                    Text(
                        text = "Wymagania świetlne",
                        style = MaterialTheme.typography.titleMedium,
                        color = cs.onSurface,
                        modifier = Modifier.padding(bottom = 12.dp),
                    )
                }

                val tiles = listOf(
                    Triple("PPFD", "${target.minPpfd}–${target.maxPpfd}", "µmol/m²/s"),
                    Triple("DLI", "${target.minDli}–${target.maxDli}", "mol/m²/d"),
                    Triple("Fotoperiod", target.photoperiod, "${target.hours} h światła"),
                )
                // Side by side the numbers get cut off at a large font.
                if (isLargeFont()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        tiles.forEach { (label, value, unit) -> SpecTile(label, value, unit, Modifier.fillMaxWidth()) }
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        tiles.forEach { (label, value, unit) -> SpecTile(label, value, unit, Modifier.weight(1f)) }
                    }
                }

                Spacer(Modifier.height(14.dp))
                MiniRangeBar(
                    minPpfd = target.minPpfd,
                    maxPpfd = target.maxPpfd,
                    referenceScaleMax = if (plant.hasStages) 1050f else 650f,
                    barHeight = 10.dp,
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("0", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                    Text(
                        text = if (plant.hasStages) "Skala 0–1050 µmol/m²/s (bez CO₂)" else "Skala 0–650 µmol/m²/s",
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.onSurfaceVariant,
                    )
                    Text(
                        text = if (plant.hasStages) "1050" else "650",
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.onSurfaceVariant,
                    )
                }

                if (target.autoflowerNote != null) {
                    Spacer(Modifier.height(14.dp))
                    AutoflowerCallout(note = target.autoflowerNote)
                }

                target.light.note?.let {
                    Spacer(Modifier.height(10.dp))
                    Text(it, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                }
            }

            ToxicityCard(plant.toxicity)

            // Care & diagnostic notes card
            BotanicalCard {
                Text(
                    text = if (target.stage != null) "Pielęgnacja i sygnały światła" else "Poradnik pielęgnacji",
                    style = MaterialTheme.typography.titleMedium,
                    color = cs.onSurface,
                )
                if (!plant.hasStages) {
                    Spacer(Modifier.height(8.dp))
                    Text(plant.summary, style = MaterialTheme.typography.bodyMedium, color = cs.onSurface)
                }
                Spacer(Modifier.height(14.dp))
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    target.care.forEach { note ->
                        CareNoteRow(note = note)
                    }
                }
            }

            // Full comparison table of all growth stages for Cannabis
            if (plant.hasStages) {
                BotanicalCard(contentPadding = PaddingValues(16.dp)) {
                    Text(
                        text = "Porównanie wszystkich faz (bez CO₂)",
                        style = MaterialTheme.typography.titleMedium,
                        color = cs.onSurface,
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        Text("Faza", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant, modifier = Modifier.weight(1.4f))
                        Text("PPFD", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant, modifier = Modifier.weight(1f))
                        Text("DLI", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant, modifier = Modifier.weight(0.8f))
                        Text("Cykl", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant, modifier = Modifier.weight(0.7f))
                    }
                    HorizontalDivider(color = semantic.cardBorder)
                    plant.stages.forEach { stage ->
                        val active = stage.id == selectedStageId
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (active) cs.primaryContainer.copy(alpha = 0.55f) else cs.surface,
                                )
                                .clickable { selectedStageId = stage.id }
                                .padding(horizontal = 8.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stage.shortLabel,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                color = if (active) cs.onPrimaryContainer else cs.onSurface,
                                modifier = Modifier.weight(1.4f),
                            )
                            Text(
                                text = "${stage.minPpfd}–${stage.maxPpfd}",
                                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                color = if (active) cs.onPrimaryContainer else cs.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = "${stage.minDli}–${stage.maxDli}",
                                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                color = if (active) cs.onPrimaryContainer else cs.onSurfaceVariant,
                                modifier = Modifier.weight(0.8f),
                            )
                            Text(
                                text = stage.photoperiod,
                                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                color = if (active) cs.onPrimaryContainer else cs.onSurfaceVariant,
                                modifier = Modifier.weight(0.7f),
                            )
                        }
                    }
                }
            }

            SourcesCard(plant, target.light, target.care)

            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun SpecTile(
    label: String,
    value: String,
    unit: String,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(cs.surfaceContainerLow)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = cs.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum",
            ),
            color = cs.primary,
            maxLines = 1,
        )
        Text(
            text = unit,
            style = MaterialTheme.typography.labelSmall,
            color = cs.onSurfaceVariant,
            maxLines = 1,
        )
    }
}
