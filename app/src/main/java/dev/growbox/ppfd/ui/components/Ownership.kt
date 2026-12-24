package dev.growbox.ppfd.ui.components

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.growbox.ppfd.Plant
import dev.growbox.ppfd.model.MAX_OWNED
import dev.growbox.ppfd.model.piecesCount

/**
 * "I have this plant", and once it is marked, how many. [count] is 0 for a plant that is not
 * marked; [onChange] gets the new count, 0 meaning removed.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OwnershipControl(
    plant: Plant,
    count: Int,
    question: String,
    onChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val view = LocalView.current
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (count == 0) {
            StepButton(
                text = "Mam tę roślinę",
                description = "Mam tę roślinę: ${plant.name}",
                onClick = {
                    onChange(1)
                    // The button is replaced by the stepper, which would otherwise say nothing.
                    @Suppress("DEPRECATION")
                    view.announceForAccessibility("${plant.name}: ${piecesCount(1)} w moich roślinach")
                },
            )
        } else {
            Text(
                text = question,
                style = MaterialTheme.typography.bodyMedium,
                color = cs.onSurfaceVariant,
                modifier = Modifier.align(Alignment.CenterVertically),
            )
            Row(
                // A tap on a disabled button or between buttons must not open the card underneath.
                modifier = Modifier.pointerInput(Unit) { detectTapGestures {} },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StepButton(
                    text = if (count == 1) "Usuń" else "−",
                    description = if (count == 1) {
                        "Usuń z moich roślin: ${plant.name}"
                    } else {
                        "Jedna sztuka mniej: ${plant.name}"
                    },
                    onClick = { onChange(count - 1) },
                )
                Text(
                    text = "$count",
                    style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Bold,
                    color = cs.onSurface,
                    textAlign = TextAlign.Center,
                    // The buttons do not repeat the new value, so this says it.
                    modifier = Modifier
                        .widthIn(min = 32.dp)
                        .semantics(mergeDescendants = true) {
                            contentDescription = "${plant.name}: ${piecesCount(count)}"
                            liveRegion = LiveRegionMode.Polite
                        },
                )
                StepButton(
                    text = "+",
                    description = "Jedna sztuka więcej: ${plant.name}",
                    enabled = count < MAX_OWNED,
                    onClick = { onChange(count + 1) },
                )
            }
        }
    }
}

@Composable
private fun StepButton(text: String, description: String, onClick: () -> Unit, enabled: Boolean = true) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(14.dp),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        modifier = Modifier
            .widthIn(min = 48.dp)
            .heightIn(min = 48.dp)
            .semantics { contentDescription = description },
    ) {
        Text(text, style = MaterialTheme.typography.titleSmall, modifier = Modifier.clearAndSetSemantics {})
    }
}
