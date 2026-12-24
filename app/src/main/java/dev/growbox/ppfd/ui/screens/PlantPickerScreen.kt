package dev.growbox.ppfd.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.growbox.ppfd.Plant
import dev.growbox.ppfd.PlantCategory
import dev.growbox.ppfd.findPlantById
import dev.growbox.ppfd.model.LightMode
import dev.growbox.ppfd.model.LightSource
import dev.growbox.ppfd.model.RecentPlant
import dev.growbox.ppfd.model.recentLabel
import dev.growbox.ppfd.ui.components.ActionRow
import dev.growbox.ppfd.ui.components.AppIcons
import dev.growbox.ppfd.ui.components.LampChips

/** "Which plant?": the step between two measurements. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlantPickerScreen(
    activePlantId: String,
    recents: List<RecentPlant>,
    nowMs: Long,
    mode: LightMode,
    lightSource: LightSource,
    lamps: List<LightSource>,
    onSelectMode: (LightMode) -> Unit,
    onSelectLamp: (String) -> Unit,
    onSelect: (Plant) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    var query by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf<PlantCategory?>(null) }
    val measured = recents.mapNotNull { recent -> findPlantById(recent.plantId)?.let { it to recent.atMs } }
    val isLamp = mode == LightMode.LAMP

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            FlowRow(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    "Która roślina?",
                    style = MaterialTheme.typography.headlineMedium,
                    color = cs.onBackground,
                    modifier = Modifier.align(Alignment.CenterVertically).semantics { heading() },
                )
                TextButton(onClick = onClose, modifier = Modifier.heightIn(min = 48.dp)) { Text("Zamknij") }
            }
        }
        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    if (isLamp) "Mierzysz pod lampą." else "Mierzysz przy oknie.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = cs.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.CenterVertically),
                )
                TextButton(
                    onClick = { onSelectMode(if (isLamp) LightMode.WINDOW else LightMode.LAMP) },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text(if (isLamp) "Zmień na okno" else "Zmień na lampę") }
            }
        }
        if (isLamp) {
            item { LampChips(lamps = lamps, selectedId = lightSource.id, onSelect = onSelectLamp) }
        }
        if (measured.isNotEmpty()) {
            item { SectionTitle("Ostatnio mierzone") }
            items(measured, key = { "recent ${it.first.id}" }) { (plant, atMs) ->
                PlantChoice(plant, recentLabel(atMs, nowMs), plant.id == activePlantId, onSelect)
            }
        }
        item { SectionTitle("Wszystkie") }
        item { PlantSearch(query, { query = it }, category, { category = it }) }
        val found = findPlants(query, category)
        if (found.isEmpty()) {
            item { Text("Brak wyników", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant) }
            item {
                ClearSearchButton {
                    query = ""
                    category = null
                }
            }
        }
        items(found, key = { it.id }) { plant -> PlantChoice(plant, plant.latin, false, onSelect) }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.semantics { heading() },
    )
}

@Composable
private fun PlantChoice(plant: Plant, subtitle: String, current: Boolean, onSelect: (Plant) -> Unit) {
    ActionRow(
        title = plant.name,
        subtitle = subtitle,
        leading = AppIcons.Leaf,
        badge = true,
        trailing = Icons.AutoMirrored.Filled.KeyboardArrowRight,
        current = current,
        state = if (current) "wybrana" else null,
        onClick = { onSelect(plant) },
    )
}
