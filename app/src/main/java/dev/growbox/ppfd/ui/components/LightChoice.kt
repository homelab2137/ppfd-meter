package dev.growbox.ppfd.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.growbox.ppfd.model.LightMode
import dev.growbox.ppfd.model.LightSource

@Composable
fun LightModeSelector(selected: LightMode, onSelect: (LightMode) -> Unit) {
    ChoiceBar(LightMode.entries, selected, { it.label }, onSelect)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LampChips(lamps: List<LightSource>, selectedId: String, onSelect: (String) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        lamps.forEach { lamp ->
            FilterChip(
                selected = lamp.id == selectedId,
                onClick = { onSelect(lamp.id) },
                label = {
                    val mark = if (lamp.id == selectedId) "✓ " else ""
                    Text(mark + lamp.label, style = MaterialTheme.typography.labelMedium)
                },
                modifier = Modifier.heightIn(min = 48.dp),
            )
        }
    }
}
