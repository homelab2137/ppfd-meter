package dev.growbox.ppfd.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.growbox.ppfd.ui.theme.LocalBotanicalColors

/** Says where the mark is, not the verdict: the answer above has already been read. */
private fun scaleDescription(marker: Float): String {
    val part = when {
        marker < 1f / 3 -> "ciemno"
        marker > 2f / 3 -> "jasno"
        else -> "w sam raz"
    }
    return "Skala: ciemno, w sam raz, jasno. Znacznik: $part."
}

/**
 * Dark, right, bright: three parts of equal width with a mark at [marker] (0 to 1). The plant's
 * part is also taller, so it does not depend on colour.
 */
@Composable
fun LightScale(marker: Float, modifier: Modifier = Modifier) {
    val description = scaleDescription(marker)
    val semantic = LocalBotanicalColors.current
    val cs = MaterialTheme.colorScheme
    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(28.dp)
                .semantics { contentDescription = description },
        ) {
            val gap = 3.dp.toPx()
            val part = (size.width - 2 * gap) / 3
            repeat(3) { index ->
                val barHeight = (if (index == 1) 20.dp else 10.dp).toPx()
                drawRoundRect(
                    color = if (index == 1) semantic.gaugeOptimalArc else semantic.gaugeTrack,
                    topLeft = Offset(index * (part + gap), (size.height - barHeight) / 2),
                    size = Size(part, barHeight),
                    cornerRadius = CornerRadius(5.dp.toPx()),
                )
            }
            val width = 8.dp.toPx()
            val ring = 3.dp.toPx()
            val left = (marker * size.width - width / 2).coerceIn(0f, size.width - width)
            drawRoundRect(
                color = cs.surface,
                topLeft = Offset(left - ring, 0f),
                size = Size(width + 2 * ring, size.height),
                cornerRadius = CornerRadius(width),
            )
            drawRoundRect(
                color = cs.onSurface,
                topLeft = Offset(left, 0f),
                size = Size(width, size.height),
                cornerRadius = CornerRadius(width / 2),
            )
        }
        // The scale's description already says where the mark is.
        val labels = Modifier.fillMaxWidth().clearAndSetSemantics {}
        if (isLargeFont()) {
            Column(modifier = labels) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    ScaleLabel("ciemno")
                    ScaleLabel("jasno")
                }
                ScaleLabel("w sam raz", Modifier.fillMaxWidth(), TextAlign.Center)
            }
        } else {
            Row(modifier = labels) {
                ScaleLabel("ciemno", Modifier.weight(1f))
                ScaleLabel("w sam raz", Modifier.weight(1f), TextAlign.Center)
                ScaleLabel("jasno", Modifier.weight(1f), TextAlign.End)
            }
        }
    }
}

@Composable
private fun ScaleLabel(text: String, modifier: Modifier = Modifier, align: TextAlign? = null) {
    Text(
        text = text,
        modifier = modifier,
        textAlign = align,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
