package dev.growbox.ppfd.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.growbox.ppfd.GrowthStage
import dev.growbox.ppfd.PLANTS
import dev.growbox.ppfd.Plant
import dev.growbox.ppfd.PlantCategory
import dev.growbox.ppfd.model.PlantPages
import dev.growbox.ppfd.model.canOwn
import dev.growbox.ppfd.ui.components.PlantThumbnail
import dev.growbox.ppfd.model.piecesCount
import dev.growbox.ppfd.model.speciesCount
import dev.growbox.ppfd.ui.components.BotanicalCard
import dev.growbox.ppfd.ui.components.ChoiceBar
import dev.growbox.ppfd.ui.components.OwnershipControl
import dev.growbox.ppfd.ui.components.MiniRangeBar
import dev.growbox.ppfd.ui.components.isLargeFont
import dev.growbox.ppfd.ui.theme.LocalBotanicalColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlantListScreen(
    activePlantId: String,
    activeStageId: String?,
    onOpenDetail: (Plant) -> Unit,
    onSelectStageForMeter: (Plant, GrowthStage) -> Unit,
    modifier: Modifier = Modifier,
    owned: Map<String, Int> = emptyMap(),
    onSetCount: (Plant, Int) -> Unit = { _, _ -> },
) {
    val cs = MaterialTheme.colorScheme
    val semantic = LocalBotanicalColors.current
    var query by rememberSaveable { mutableStateOf("") }
    var selectedCategory by rememberSaveable { mutableStateOf<PlantCategory?>(null) }

    var mineOnly by rememberSaveable { mutableStateOf(false) }

    // Cannabis cannot be owned, so among the user's own plants its filter would only ever find nothing.
    val category = selectedCategory.takeUnless { mineOnly && it == PlantCategory.CANNABIS }
    val found = remember(query, category) { findPlants(query, category) }
    val filtered = if (mineOnly) found.filter { it.id in owned } else found
    val nothingOwned = mineOnly && owned.isEmpty()

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                // The count goes under the title when the two do not fit on one line.
                FlowRow(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        text = "Poradnik roślin",
                        style = MaterialTheme.typography.headlineMedium,
                        color = cs.onBackground,
                        modifier = Modifier.semantics { heading() },
                    )
                    Text(
                        modifier = Modifier.align(Alignment.Bottom),
                        text = if (mineOnly) piecesCount(owned.values.sum()) else speciesCount(PLANTS.size),
                        style = MaterialTheme.typography.labelMedium,
                        color = cs.onSurfaceVariant,
                    )
                }

                ChoiceBar(
                    options = listOf(false, true),
                    selected = mineOnly,
                    label = { mine -> if (mine) "Moje rośliny (${owned.size})" else "Wszystkie" },
                    spoken = { mine -> if (mine) "Moje rośliny, ${speciesCount(owned.size)}" else "Wszystkie" },
                    onSelect = {
                        mineOnly = it
                        if (it && selectedCategory == PlantCategory.CANNABIS) selectedCategory = null
                    },
                    // Half of a narrow phone does not hold these words at a large font.
                    stackAtLargeFont = true,
                )

                if (!nothingOwned) {
                    PlantSearch(
                        query,
                        { query = it },
                        category,
                        { selectedCategory = it },
                        categories = if (mineOnly) {
                            PlantCategory.entries - PlantCategory.CANNABIS
                        } else {
                            PlantCategory.entries
                        },
                    )
                }
            }
        }

        if (nothingOwned) {
            item {
                EmptyCard(
                    title = "Nie masz tu jeszcze roślin",
                    body = "Otwórz roślinę i dotknij „Mam tę roślinę”. Zapiszemy to tylko w tym telefonie.",
                ) {
                    TextButton(onClick = { mineOnly = false }, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("Pokaż wszystkie")
                    }
                }
            }
        } else if (filtered.isEmpty()) {
            item {
                EmptyCard(
                    title = "Brak wyników",
                    body = if (mineOnly) {
                        "Żadna z Twoich roślin nie pasuje. Wyczyść filtry albo poszukaj we wszystkich."
                    } else {
                        "Spróbuj innej nazwy rośliny albo wyczyść filtry."
                    },
                ) {
                    ClearSearchButton {
                        query = ""
                        selectedCategory = null
                    }
                }
            }
        }

        items(filtered, key = { it.id }) { plant ->
            val isActive = plant.id == activePlantId
            if (plant.hasStages) {
                MultiStagePlantCard(
                    plant = plant,
                    isActive = isActive,
                    activeStageId = if (isActive) activeStageId else null,
                    onOpenDetail = { onOpenDetail(plant) },
                    onSelectStage = { stage -> onSelectStageForMeter(plant, stage) },
                )
            } else {
                SinglePlantCard(
                    plant = plant,
                    isActive = isActive,
                    count = owned[plant.id] ?: 0,
                    onSetCount = { onSetCount(plant, it) },
                    onClick = { onOpenDetail(plant) },
                )
            }
        }

        item { Spacer(Modifier.height(6.dp)) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MultiStagePlantCard(
    plant: Plant,
    isActive: Boolean,
    activeStageId: String?,
    onOpenDetail: () -> Unit,
    onSelectStage: (GrowthStage) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val semantic = LocalBotanicalColors.current

    val cardBg = if (isActive) {
        cs.primaryContainer.copy(alpha = 0.28f).compositeOver(cs.surface)
    } else {
        cs.surface
    }
    BotanicalCard(
        onClick = onOpenDetail,
        containerColor = cardBg,
        contentPadding = PaddingValues(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f),
            ) {
                // At large fonts the text needs the room that the picture would take.
                if (!isLargeFont()) PlantThumbnail(thumbnailOf(plant))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = plant.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = cs.onSurface,
                    )
                    Text(
                        text = plant.latin,
                        style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic),
                        color = cs.onSurfaceVariant,
                    )
                }
            }
            Surface(
                color = cs.primaryContainer,
                shape = RoundedCornerShape(999.dp),
            ) {
                Text(
                    text = "${plant.stages.size} faz",
                    style = MaterialTheme.typography.labelMedium,
                    color = cs.onPrimaryContainer,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }

        Spacer(Modifier.height(8.dp))
        Text(
            text = plant.summary,
            style = MaterialTheme.typography.bodySmall,
            color = cs.onSurfaceVariant,
        )

        Spacer(Modifier.height(10.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            plant.stages.forEach { stage ->
                val stageSelected = isActive && stage.id == activeStageId
                Surface(
                    selected = stageSelected,
                    modifier = Modifier.semantics { role = Role.RadioButton },
                    onClick = { onSelectStage(stage) },
                    shape = RoundedCornerShape(10.dp),
                    color = if (stageSelected) cs.primary else cs.surfaceContainerLow,
                    border = BorderStroke(
                        1.dp,
                        if (stageSelected) cs.primary else semantic.cardBorder,
                    ),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (stageSelected) {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = null,
                                tint = cs.onPrimary,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                        Text(
                            text = "${stage.shortLabel} · ${stage.minPpfd}–${stage.maxPpfd}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (stageSelected) cs.onPrimary else cs.onSurface,
                            fontWeight = if (stageSelected) FontWeight.Bold else FontWeight.Medium,
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Dotknij fazę, aby mierzyć, lub otwórz tabelę i poradnik",
                style = MaterialTheme.typography.labelSmall,
                color = cs.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = cs.primary,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SinglePlantCard(
    plant: Plant,
    isActive: Boolean,
    count: Int,
    onSetCount: (Int) -> Unit,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val semantic = LocalBotanicalColors.current

    val cardBg = if (isActive) {
        cs.primaryContainer.copy(alpha = 0.25f).compositeOver(cs.surface)
    } else {
        cs.surface
    }
    BotanicalCard(
        onClick = onClick,
        containerColor = cardBg,
        contentPadding = PaddingValues(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
        ) {
            // At large fonts the text needs the room that the picture would take.
            if (!isLargeFont()) PlantThumbnail(thumbnailOf(plant), Modifier.padding(end = 10.dp))
            Column(modifier = Modifier.weight(1f)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = plant.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = cs.onSurface,
                    )
                    if (isActive) {
                        Surface(
                            color = semantic.optimalBg,
                            shape = RoundedCornerShape(999.dp),
                        ) {
                            Text(
                                text = "Aktywna",
                                style = MaterialTheme.typography.labelSmall,
                                color = semantic.optimalFg,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
                Text(
                    text = plant.latin,
                    style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic),
                    color = cs.onSurfaceVariant,
                )
                // Under the names: beside them and the picture it would squeeze them into broken words.
                if (!isLargeFont()) {
                    Spacer(Modifier.height(4.dp))
                    RangeBadge(plant)
                }
            }
        }
        // The badge takes the card's whole width where the text is large.
        if (isLargeFont()) {
            Spacer(Modifier.height(6.dp))
            RangeBadge(plant)
        }

        Spacer(Modifier.height(10.dp))
        MiniRangeBar(
            minPpfd = plant.minPpfd,
            maxPpfd = plant.maxPpfd,
            referenceScaleMax = 650f,
            barHeight = 6.dp,
        )
        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "DLI ${plant.minDli}–${plant.maxDli} mol/d · ${if (plant.hasStages) plant.photoperiod else "${plant.hours} h"} · ${plant.summary}",
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant,
                maxLines = if (isLargeFont()) Int.MAX_VALUE else 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = cs.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
        }

        if (canOwn(plant)) {
            Spacer(Modifier.height(10.dp))
            OwnershipControl(plant, count, "Ile masz?", onSetCount)
        }
    }
}

@Composable
private fun thumbnailOf(plant: Plant): String? {
    val context = LocalContext.current
    return remember(plant.id) { PlantPages.get(context, plant.id)?.photos?.firstOrNull()?.file }
}

@Composable
private fun EmptyCard(title: String, body: String, action: @Composable () -> Unit) {
    val cs = MaterialTheme.colorScheme
    BotanicalCard(contentPadding = PaddingValues(24.dp)) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = cs.onSurface, textAlign = TextAlign.Center)
            Text(body, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, textAlign = TextAlign.Center)
            action()
        }
    }
}

@Composable
private fun RangeBadge(plant: Plant) {
    val cs = MaterialTheme.colorScheme
    Surface(
        color = cs.surfaceContainerLow,
        shape = RoundedCornerShape(10.dp),
    ) {
        Text(
            text = "${plant.minPpfd}–${plant.maxPpfd} PPFD",
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum",
            ),
            color = cs.primary,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
        )
    }
}
