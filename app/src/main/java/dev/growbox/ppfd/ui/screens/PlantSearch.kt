package dev.growbox.ppfd.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.growbox.ppfd.PLANTS
import dev.growbox.ppfd.Plant
import dev.growbox.ppfd.PlantCategory
import dev.growbox.ppfd.SEARCH_HINT
import dev.growbox.ppfd.USED_CATEGORIES
import dev.growbox.ppfd.ui.components.ChoiceChip
import dev.growbox.ppfd.ui.theme.LocalBotanicalColors
import java.text.Normalizer
import java.util.Locale

private val COMBINING_MARKS = Regex("\\p{Mn}+")

/** Lower case without Polish diacritics. "ł" has no decomposition, so it is replaced by hand. */
private fun String.searchable(): String =
    Normalizer.normalize(lowercase(Locale.ROOT), Normalizer.Form.NFD)
        .replace(COMBINING_MARKS, "")
        .replace('ł', 'l')

fun findPlants(query: String, category: PlantCategory?): List<Plant> {
    val q = query.trim().searchable()
    fun String.matches() = searchable().contains(q)
    return PLANTS.filter { plant ->
        val categoryMatch = category == null || plant.category == category
        val queryMatch = q.isEmpty() ||
            plant.name.matches() ||
            plant.latin.matches() ||
            plant.summary.matches() ||
            plant.synonyms.any { it.matches() } ||
            plant.stages.any { it.name.matches() || it.shortLabel.matches() }
        categoryMatch && queryMatch
    }
}

/** Search field and category filter shared by the guide and the plant picker. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlantSearch(
    query: String,
    onQuery: (String) -> Unit,
    category: PlantCategory?,
    onCategory: (PlantCategory?) -> Unit,
    categories: List<PlantCategory> = USED_CATEGORIES,
) {
    val cs = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
            value = query,
            onValueChange = onQuery,
            modifier = Modifier.fillMaxWidth(),
            placeholder = {
                Text(SEARCH_HINT, style = MaterialTheme.typography.bodyMedium)
            },
            leadingIcon = {
                Icon(Icons.Filled.Search, contentDescription = null, tint = cs.onSurfaceVariant)
            },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { onQuery("") }) {
                        Icon(Icons.Filled.Clear, contentDescription = "Wyczyść")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = cs.surface,
                unfocusedContainerColor = cs.surface,
                unfocusedBorderColor = LocalBotanicalColors.current.cardBorder,
            ),
        )

        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.selectableGroup()) {
            val shape = RoundedCornerShape(12.dp)
            ChoiceChip(category == null, { onCategory(null) }, "Każde światło", shape = shape)
            categories.forEach { entry ->
                ChoiceChip(
                    selected = category == entry,
                    onClick = { onCategory(if (category == entry) null else entry) },
                    text = entry.label,
                    shape = shape,
                )
            }
        }
    }
}

/** The way out of an empty search result. */
@Composable
fun ClearSearchButton(onClear: () -> Unit) {
    TextButton(onClick = onClear, modifier = Modifier.heightIn(min = 48.dp)) { Text("Wyczyść wyszukiwanie") }
}
