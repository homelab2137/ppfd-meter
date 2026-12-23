package dev.growbox.ppfd.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.growbox.ppfd.model.LightMeterMath
import dev.growbox.ppfd.model.LightVerdict
import dev.growbox.ppfd.model.ppfdRangeText
import dev.growbox.ppfd.ui.theme.LocalBotanicalColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private const val GAUGE_START_ANGLE = 150f
private const val GAUGE_SWEEP_ANGLE = 240f

/**
 * 240-degree precision botanical PPFD arc gauge with highlighted optimal band,
 * animated marker knob, tabular numeric readout, and high-contrast verdict pill.
 */
@Composable
fun PpfdArcGauge(
    ppfd: Double?,
    minPpfd: Int,
    maxPpfd: Int,
    hasSensor: Boolean,
    verdict: LightVerdict,
    modifier: Modifier = Modifier,
    saturated: Boolean = false,
) {
    val semantic = LocalBotanicalColors.current
    val colorScheme = MaterialTheme.colorScheme
    val scaleMax = LightMeterMath.gaugeScaleMax(maxPpfd)

    val hasReading = hasSensor && ppfd != null
    // A clipped or missing reading gets no verdict about the plant.
    val judged = hasReading && !saturated

    val targetFraction = if (ppfd != null && hasSensor) {
        (ppfd.toFloat() / scaleMax).coerceIn(0f, 1f)
    } else {
        0f
    }
    val animatedFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "ppfdGaugeFraction",
    )

    val minFraction = (minPpfd / scaleMax).coerceIn(0f, 1f)
    val maxFraction = (maxPpfd / scaleMax).coerceIn(minFraction, 1f)
    val lowWarnFraction = ((minPpfd * 0.5f) / scaleMax).coerceIn(0f, minFraction)
    val highWarnFraction = ((maxPpfd * 1.3f) / scaleMax).coerceIn(maxFraction, 1f)

    val verdictFg = when {
        !hasReading -> colorScheme.onSurfaceVariant
        saturated -> semantic.warningFg
        else -> semantic.fgFor(verdict)
    }
    val verdictBg = when {
        !hasReading -> colorScheme.surfaceContainer
        saturated -> semantic.bgFor(LightVerdict.SLIGHTLY_HIGH)
        else -> semantic.bgFor(verdict)
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(
                modifier = Modifier
                    .size(230.dp)
                    .padding(top = 4.dp),
            ) {
                val strokeWidth = 18.dp.toPx()
                val inset = strokeWidth / 2f + 10.dp.toPx()
                val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
                val topLeft = Offset(inset, inset)

                // Base neutral track
                drawArc(
                    color = semantic.gaugeTrack,
                    startAngle = GAUGE_START_ANGLE,
                    sweepAngle = GAUGE_SWEEP_ANGLE,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                )

                // Soft warning shoulder below target
                if (minFraction > lowWarnFraction) {
                    drawArc(
                        color = semantic.gaugeWarningArc.copy(alpha = 0.34f),
                        startAngle = GAUGE_START_ANGLE + lowWarnFraction * GAUGE_SWEEP_ANGLE,
                        sweepAngle = (minFraction - lowWarnFraction) * GAUGE_SWEEP_ANGLE,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Butt),
                    )
                }

                // Soft warning shoulder above target
                if (highWarnFraction > maxFraction) {
                    drawArc(
                        color = semantic.gaugeWarningArc.copy(alpha = 0.34f),
                        startAngle = GAUGE_START_ANGLE + maxFraction * GAUGE_SWEEP_ANGLE,
                        sweepAngle = (highWarnFraction - maxFraction) * GAUGE_SWEEP_ANGLE,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Butt),
                    )
                }

                // Target optimal green band
                drawArc(
                    color = semantic.gaugeOptimalArc,
                    startAngle = GAUGE_START_ANGLE + minFraction * GAUGE_SWEEP_ANGLE,
                    sweepAngle = ((maxFraction - minFraction) * GAUGE_SWEEP_ANGLE).coerceAtLeast(4f),
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                )

                // Tick marks at target min and max
                val radius = arcSize.width / 2f
                val center = Offset(size.width / 2f, size.height / 2f)
                listOf(minFraction, maxFraction).forEach { frac ->
                    val angleRad = (GAUGE_START_ANGLE + frac * GAUGE_SWEEP_ANGLE) * PI / 180.0
                    val innerR = radius - strokeWidth * 0.82f
                    val outerR = radius - strokeWidth * 0.52f
                    drawLine(
                        color = colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                        start = Offset(
                            x = center.x + (innerR * cos(angleRad)).toFloat(),
                            y = center.y + (innerR * sin(angleRad)).toFloat(),
                        ),
                        end = Offset(
                            x = center.x + (outerR * cos(angleRad)).toFloat(),
                            y = center.y + (outerR * sin(angleRad)).toFloat(),
                        ),
                        strokeWidth = 2.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                }

                // Live indicator marker
                if (hasReading) {
                    val markerAngleDeg = GAUGE_START_ANGLE + animatedFraction * GAUGE_SWEEP_ANGLE
                    val markerRad = markerAngleDeg * PI / 180.0
                    val mx = center.x + (radius * cos(markerRad)).toFloat()
                    val my = center.y + (radius * sin(markerRad)).toFloat()
                    val markerCenter = Offset(mx, my)

                    drawCircle(
                        color = verdictFg.copy(alpha = 0.24f),
                        radius = 16.dp.toPx(),
                        center = markerCenter,
                    )
                    drawCircle(
                        color = colorScheme.surface,
                        radius = 11.dp.toPx(),
                        center = markerCenter,
                    )
                    drawCircle(
                        color = verdictFg,
                        radius = 7.5.dp.toPx(),
                        center = markerCenter,
                    )
                }
            }

            // Center numerical readout & verdict pill
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(top = 18.dp),
            ) {
                Text(
                    text = if (ppfd != null && hasSensor) ppfd.roundToInt().toString() else "--",
                    style = MaterialTheme.typography.displayLarge,
                    color = colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = "µmol/m²/s · PPFD",
                    style = MaterialTheme.typography.labelMedium,
                    color = colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                VerdictPill(
                    text = when {
                        !hasSensor -> "Brak czujnika światła"
                        !hasReading -> "Czekam na odczyt"
                        !judged -> "Czujnik na maksimum"
                        else -> verdict.label
                    },
                    showIcon = hasReading,
                    isOptimal = judged && verdict == LightVerdict.OPTIMAL,
                    fgColor = verdictFg,
                    bgColor = verdictBg,
                )
            }
        }

        // Scale footer showing 0 .. target .. max
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "0",
                style = MaterialTheme.typography.labelSmall,
                color = colorScheme.onSurfaceVariant,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .background(semantic.gaugeOptimalArc, CircleShape),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (minPpfd == maxPpfd) {
                        "Optymalnie: $maxPpfd"
                    } else {
                        "Zakres optymalny: ${ppfdRangeText(minPpfd, maxPpfd)}"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = "${scaleMax.roundToInt()}+",
                style = MaterialTheme.typography.labelSmall,
                color = colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun VerdictPill(
    text: String,
    showIcon: Boolean,
    isOptimal: Boolean,
    fgColor: Color,
    bgColor: Color,
) {
    Surface(
        color = bgColor,
        shape = RoundedCornerShape(999.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            if (showIcon) {
                Icon(
                    imageVector = if (isOptimal) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                    contentDescription = null,
                    tint = fgColor,
                    modifier = Modifier.size(15.dp),
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = fgColor,
            )
        }
    }
}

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
) {
    val trackColor = LocalBotanicalColors.current.gaugeTrack
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(barHeight),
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
