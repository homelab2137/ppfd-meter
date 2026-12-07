package dev.growbox.ppfd.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.growbox.ppfd.GrowthStage
import dev.growbox.ppfd.PLANTS
import dev.growbox.ppfd.Plant
import dev.growbox.ppfd.PlantCategory
import dev.growbox.ppfd.ui.components.AppIcons
import dev.growbox.ppfd.ui.components.BotanicalCard
import dev.growbox.ppfd.ui.components.MiniRangeBar
import dev.growbox.ppfd.ui.theme.LocalBotanicalColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlantListScreen(
    activePlantId: String,
    activeStageId: String?,
    onOpenDetail: (Plant) -> Unit,
    onSelectStageForMeter: (Plant, GrowthStage) -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val semantic = LocalBotanicalColors.current
    var query by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<PlantCategory?>(null) }

    val filtered = remember(query, selectedCategory) {
        val q = query.trim().lowercase()
        PLANTS.filter { plant ->
            val categoryMatch = selectedCategory == null || plant.category == selectedCategory
            val queryMatch = q.isEmpty() ||
                plant.name.lowercase().contains(q) ||
                plant.latin.lowercase().contains(q) ||
                plant.summary.lowercase().contains(q) ||
                plant.stages.any { it.name.lowercase().contains(q) || it.shortLabel.lowercase().contains(q) }
            categoryMatch && queryMatch
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Poradnik roślin",
                        style = MaterialTheme.typography.headlineMedium,
                        color = cs.onBackground,
                    )
                    Text(
                        text = "${PLANTS.size} gatunków",
                        style = MaterialTheme.typography.labelMedium,
                        color = cs.onSurfaceVariant,
                    )
                }

                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = {
                        Text(
                            text = "Szukaj rośliny, fazy lub nazwy łacińskiej...",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = null,
                            tint = cs.onSurfaceVariant,
                        )
                    },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(
                                    imageVector = Icons.Filled.Clear,
                                    contentDescription = "Wyczyść",
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = cs.surface,
                        unfocusedContainerColor = cs.surface,
                        unfocusedBorderColor = semantic.cardBorder,
                    ),
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = selectedCategory == null,
                        onClick = { selectedCategory = null },
                        label = { Text("Wszystkie") },
                        shape = RoundedCornerShape(12.dp),
                    )
                    PlantCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = {
                                selectedCategory = if (selectedCategory == cat) null else cat
                            },
                            label = { Text(cat.label) },
                            shape = RoundedCornerShape(12.dp),
                        )
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                BotanicalCard(contentPadding = PaddingValues(24.dp)) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "Brak wyników",
                            style = MaterialTheme.typography.titleMedium,
                            color = cs.onSurface,
                        )
                        Text(
                            text = "Spróbuj innej nazwy rośliny albo wyczyść filtry.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = cs.onSurfaceVariant,
                        )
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
                Surface(
                    color = cs.primaryContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.size(40.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = AppIcons.Leaf,
                            contentDescription = null,
                            tint = cs.onPrimaryContainer,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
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
        CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                plant.stages.forEach { stage ->
                    val stageSelected = isActive && stage.id == activeStageId
                    Surface(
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

@Composable
private fun SinglePlantCard(
    plant: Plant,
    isActive: Boolean,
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
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = plant.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = cs.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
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
            }

            Spacer(Modifier.width(8.dp))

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
                text = "DLI ${plant.minDli}–${plant.maxDli} mol/d · ${plant.hours} h · ${plant.summary}",
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant,
                maxLines = 1,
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
    }
}
