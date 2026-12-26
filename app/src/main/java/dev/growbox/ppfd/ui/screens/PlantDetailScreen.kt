package dev.growbox.ppfd.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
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
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.growbox.ppfd.GrowthStage
import dev.growbox.ppfd.Plant
import dev.growbox.ppfd.model.PlantPage
import dev.growbox.ppfd.model.canOwn
import dev.growbox.ppfd.ui.components.CaptionedPhoto
import dev.growbox.ppfd.ui.components.CoverPhoto
import dev.growbox.ppfd.ui.components.FoldedSection
import dev.growbox.ppfd.ui.components.PhotoViewer
import dev.growbox.ppfd.ui.components.isLargeFont
import dev.growbox.ppfd.ui.components.rememberPlantPage
import dev.growbox.ppfd.ui.components.AppIcons
import dev.growbox.ppfd.ui.components.AutoflowerCallout
import dev.growbox.ppfd.ui.components.BotanicalCard
import dev.growbox.ppfd.ui.components.SourcesCard
import dev.growbox.ppfd.ui.components.ToxicityCard
import dev.growbox.ppfd.ui.components.CareNoteRow
import dev.growbox.ppfd.ui.components.MiniRangeBar
import dev.growbox.ppfd.ui.components.OwnershipControl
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
    count: Int = 0,
    onSetCount: (Int) -> Unit = {},
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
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

    val loaded = rememberPlantPage(plant.id)
    val page = loaded?.page
    // The photo shown enlarged; none while this is null.
    var enlarged by rememberSaveable(plant.id) { mutableStateOf<Int?>(null) }
    val open = enlarged
    if (page != null && open != null) {
        PhotoViewer(plant, page.photos, open, onClose = { enlarged = null })
    }

    // The bar has a fixed height, so at a large font the names move into the page, where they have room.
    val large = isLargeFont()
    val latinStyle = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic)

    Scaffold(
        modifier = modifier,
        containerColor = cs.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    if (!large) {
                        Column {
                            Text(
                                text = plant.name,
                                style = MaterialTheme.typography.titleLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.semantics { heading() },
                            )
                            Text(
                                text = plant.latin,
                                style = latinStyle,
                                color = cs.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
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
        // Held back for the moment the page takes to read, so that nothing jumps when the photo arrives.
        if (loaded == null) return@Scaffold
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (large) {
                Column {
                    Text(
                        text = plant.name,
                        style = MaterialTheme.typography.titleLarge,
                        color = cs.onBackground,
                        modifier = Modifier.semantics { heading() },
                    )
                    Text(plant.latin, style = latinStyle, color = cs.onSurfaceVariant)
                }
            }

            if (page != null && page.photos.isNotEmpty()) {
                CoverPhoto(page) { enlarged = page.coverIndex }
            }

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
                        modifier = Modifier.semantics { heading() },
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
                        modifier = Modifier.padding(bottom = 12.dp).semantics { heading() },
                    )
                }

                val tiles = listOf(
                    Triple("PPFD", "${target.minPpfd}–${target.maxPpfd}", "µmol/m²/s"),
                    Triple("DLI", "${target.minDli}–${target.maxDli}", "mol/m²/d"),
                    // "12 h/dobę" does not fit a third of the card, so the day is said below the figure.
                    if (plant.hasStages) {
                        Triple("Fotoperiod", target.photoperiod, "${target.hours} h światła")
                    } else {
                        Triple("Fotoperiod", "${target.hours} h", "światła na dobę")
                    },
                )
                // Side by side the numbers get cut off already at a slightly larger font.
                if (LocalDensity.current.fontScale > 1.15f) {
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
                    description = "Zakres dla rośliny: od ${target.minPpfd} do ${target.maxPpfd} " +
                        "na skali od 0 do ${if (plant.hasStages) 1050 else 650} µmol/m²/s",
                )
                Spacer(Modifier.height(6.dp))
                ScaleEnds(if (plant.hasStages) 1050 else 650, withCo2Note = plant.hasStages)

                if (target.autoflowerNote != null) {
                    Spacer(Modifier.height(14.dp))
                    AutoflowerCallout(note = target.autoflowerNote)
                }

                target.light.note?.let {
                    Spacer(Modifier.height(10.dp))
                    Text(it, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                }
            }

            if (canOwn(plant)) {
                BotanicalCard(contentPadding = PaddingValues(16.dp)) {
                    OwnershipControl(plant, count, "Mam w domu", onSetCount)
                }
            }

            ToxicityCard(plant.toxicity)

            // Care & diagnostic notes card
            BotanicalCard {
                Text(
                    modifier = Modifier.semantics { heading() },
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
                        modifier = Modifier.semantics { heading() },
                        text = "Porównanie wszystkich faz (bez CO₂)",
                        style = MaterialTheme.typography.titleMedium,
                        color = cs.onSurface,
                    )
                    Spacer(Modifier.height(10.dp))
                    StageTable(plant.stages, selectedStageId) { selectedStageId = it }
                }
            }

            if (page != null) PageSections(plant, page) { enlarged = it }

            SourcesCard(plant, target.light, target.care, page)

            Spacer(Modifier.height(8.dp))
        }
    }
}

/** The longer read: each part folded into its own card until asked for. */
@Composable
private fun PageSections(plant: Plant, page: PlantPage, onOpenPhoto: (Int) -> Unit) {
    if (page.photos.isNotEmpty()) {
        BotanicalCard(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {
            FoldedSection("Zdjęcia (${page.photos.size})", key = plant.id) {
                page.photos.forEachIndexed { index, photo -> CaptionedPhoto(photo) { onOpenPhoto(index) } }
            }
        }
    }
    page.sections.forEach { (section, entries) ->
        if (entries.isEmpty()) return@forEach
        key(section) {
            BotanicalCard(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {
                FoldedSection(section.title, key = plant.id) {
                    entries.forEach { entry ->
                        val index = page.photos.indexOfFirst { it.file == entry.photo }
                        if (index >= 0) CaptionedPhoto(page.photos[index]) { onOpenPhoto(index) }
                        Text(
                            entry.text,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }
    }
}

/** The ends of the range bar's scale. The bar itself already says them to a screen reader. */
@Composable
private fun ScaleEnds(max: Int, withCo2Note: Boolean) {
    val style = MaterialTheme.typography.labelSmall
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    val name = "Skala 0–$max µmol/m²/s" + if (withCo2Note) " (bez CO₂)" else ""
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("0", style = style, color = color)
            if (!isLargeFont()) Text(name, style = style, color = color)
            Text("$max", style = style, color = color)
        }
        if (isLargeFont()) Text(name, style = style, color = color)
    }
}

/** All stages side by side; at a large font each stage is a block, so no column breaks a word. */
@Composable
private fun StageTable(stages: List<GrowthStage>, selectedId: String?, onSelect: (String) -> Unit) {
    val cs = MaterialTheme.colorScheme
    val large = isLargeFont()
    val heading = MaterialTheme.typography.labelSmall
    val number = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum")
    if (!large) {
        Row(
            // Each row says its own column names.
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp)
                .clearAndSetSemantics {},
        ) {
            Text("Faza", style = heading, color = cs.onSurfaceVariant, modifier = Modifier.weight(1.4f))
            Text("PPFD", style = heading, color = cs.onSurfaceVariant, modifier = Modifier.weight(1f))
            Text("DLI", style = heading, color = cs.onSurfaceVariant, modifier = Modifier.weight(0.8f))
            Text("Cykl", style = heading, color = cs.onSurfaceVariant, modifier = Modifier.weight(0.7f))
        }
    }
    HorizontalDivider(color = LocalBotanicalColors.current.cardBorder)
    Column(modifier = Modifier.selectableGroup()) {
        stages.forEach { stage ->
            val active = stage.id == selectedId
            val color = if (active) cs.onPrimaryContainer else cs.onSurface
            val quiet = if (active) cs.onPrimaryContainer else cs.onSurfaceVariant
            val ppfd = "${stage.minPpfd}–${stage.maxPpfd}"
            val dli = "${stage.minDli}–${stage.maxDli}"
            val spoken = "${stage.shortLabel}, PPFD $ppfd, DLI $dli, cykl ${stage.photoperiod}"
            val row = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(if (active) cs.primaryContainer.copy(alpha = 0.55f) else cs.surface)
                .selectable(selected = active, role = Role.RadioButton) { onSelect(stage.id) }
                .semantics { contentDescription = spoken }
                .heightIn(min = 48.dp)
                .padding(horizontal = 8.dp, vertical = 10.dp)
            val name: @Composable (Modifier) -> Unit = {
                Text(
                    text = stage.shortLabel,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                    color = color,
                    modifier = it.clearAndSetSemantics {},
                )
            }
            val cell: @Composable (String, TextStyle, Color, Modifier) -> Unit = { text, style, tint, modifier ->
                Text(text, style = style, color = tint, modifier = modifier.clearAndSetSemantics {})
            }
            if (large) {
                Column(modifier = row) {
                    name(Modifier)
                    cell("PPFD $ppfd", number, color, Modifier)
                    cell("DLI $dli · cykl ${stage.photoperiod}", number, quiet, Modifier)
                }
            } else {
                Row(modifier = row, verticalAlignment = Alignment.CenterVertically) {
                    name(Modifier.weight(1.4f))
                    cell(ppfd, number, color, Modifier.weight(1f))
                    cell(dli, number, quiet, Modifier.weight(0.8f))
                    cell(stage.photoperiod, number, quiet, Modifier.weight(0.7f))
                }
            }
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
            .semantics(mergeDescendants = true) {}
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
            textAlign = TextAlign.Center,
        )
        Text(
            text = unit,
            style = MaterialTheme.typography.labelSmall,
            color = cs.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}
