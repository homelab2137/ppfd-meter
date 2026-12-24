package dev.growbox.ppfd.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.growbox.ppfd.ui.theme.LocalBotanicalColors

/**
 * Compact horizontal PPFD range preview bar used in the Plant List and Plant Detail screens.
 */
@Composable
fun MiniRangeBar(
    minPpfd: Int,
    maxPpfd: Int,
    modifier: Modifier = Modifier,
    referenceScaleMax: Float = 1000f,
    barHeight: Dp = 8.dp,
    highlightColor: Color = LocalBotanicalColors.current.gaugeOptimalArc,
    /** Read by a screen reader; null where the same numbers are written next to the bar. */
    description: String? = null,
) {
    val trackColor = LocalBotanicalColors.current.gaugeTrack
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(barHeight)
            .then(if (description == null) Modifier else Modifier.semantics { contentDescription = description }),
    ) {
        val radius = CornerRadius(size.height / 2f, size.height / 2f)
        drawRoundRect(
            color = trackColor,
            cornerRadius = radius,
        )
        val startX = (minPpfd / referenceScaleMax).coerceIn(0f, 1f) * size.width
        val endX = (maxPpfd / referenceScaleMax).coerceIn(0f, 1f) * size.width
        val barW = (endX - startX).coerceAtLeast(size.height)
        drawRoundRect(
            color = highlightColor,
            topLeft = Offset(startX.coerceAtMost(size.width - barW), 0f),
            size = Size(barW, size.height),
            cornerRadius = radius,
        )
    }
}
