package dev.growbox.ppfd.ui.components

import dev.growbox.ppfd.STAGE_NOTE_TITLE
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.growbox.ppfd.CareKind
import dev.growbox.ppfd.CareNote
import dev.growbox.ppfd.GrowthStage
import dev.growbox.ppfd.ui.theme.LocalBotanicalColors
import kotlin.math.roundToInt

/**
 * Elevated high-contrast instrument/guide card with crisp hairline border for outdoor readability.
 */
@Composable
fun BotanicalCard(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    contentPadding: PaddingValues = PaddingValues(18.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val border = BorderStroke(1.dp, LocalBotanicalColors.current.cardBorder)
    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier.fillMaxWidth().semantics { role = Role.Button },
            shape = RoundedCornerShape(22.dp),
            color = containerColor,
            border = border,
            shadowElevation = if (LocalBotanicalColors.current.isDark) 0.dp else 1.dp,
        ) {
            Column(modifier = Modifier.padding(contentPadding), content = content)
        }
    } else {
        Surface(
            modifier = modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            color = containerColor,
            border = border,
            shadowElevation = if (LocalBotanicalColors.current.isDark) 0.dp else 1.dp,
        ) {
            Column(modifier = Modifier.padding(contentPadding), content = content)
        }
    }
}

/**
 * Horizontal growth-stage selector used on both the Live Meter and Plant Detail screens.
 */
@Composable
fun StagePickerRow(
    stages: List<GrowthStage>,
    selectedStageId: String,
    onSelectStage: (GrowthStage) -> Unit,
    modifier: Modifier = Modifier,
    horizontalPadding: PaddingValues = PaddingValues(horizontal = 0.dp),
) {
    val scroll = rememberScrollState()
    // Left edge and width of every chip, to bring the chosen stage into view.
    val places = remember { mutableStateMapOf<String, IntRange>() }
    val place = places[selectedStageId]
    val viewport = scroll.viewportSize
    LaunchedEffect(selectedStageId, place, viewport) {
        if (place == null || viewport == 0) return@LaunchedEffect
        // Only sideways: scrolling the page would move the user away from what they tapped.
        if (place.first < scroll.value) {
            scroll.scrollTo(place.first)
        } else if (place.last > scroll.value + viewport) {
            scroll.scrollTo(minOf(place.first, place.last - viewport))
        }
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(scroll)
            .selectableGroup()
            .padding(horizontalPadding),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        stages.forEach { stage ->
            val selected = stage.id == selectedStageId
            FilterChip(
                selected = selected,
                onClick = { onSelectStage(stage) },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .onPlaced {
                        val left = it.positionInParent().x.roundToInt()
                        places[stage.id] = left..left + it.size.width
                    }
                    .semantics { role = Role.RadioButton },
                label = {
                    Column(modifier = Modifier.padding(vertical = 4.dp)) {
                        Text(
                            text = stage.shortLabel,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        )
                        Text(
                            text = "${stage.minPpfd}–${stage.maxPpfd} · ${stage.photoperiod}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) {
                                MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                },
                shape = RoundedCornerShape(14.dp),
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    labelColor = MaterialTheme.colorScheme.onSurface,
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = selected,
                    borderColor = LocalBotanicalColors.current.cardBorder,
                    selectedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                    borderWidth = 1.dp,
                    selectedBorderWidth = 1.5.dp,
                ),
            )
        }
    }
}

@Composable
fun StageNoteCallout(
    note: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.25f)),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Icon(
                imageVector = AppIcons.Sparkle,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(18.dp),
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = STAGE_NOTE_TITLE,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                )
                Text(
                    text = note,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.9f),
                )
            }
        }
    }
}

@Composable
fun CareNoteRow(
    note: CareNote,
    modifier: Modifier = Modifier,
) {
    val semantic = LocalBotanicalColors.current
    val cs = MaterialTheme.colorScheme

    val (icon: ImageVector, tint: Color, badgeBg: Color) = when (note.kind) {
        CareKind.LIGHT -> Triple(AppIcons.Sun, cs.primary, cs.primaryContainer)
        CareKind.DISTANCE -> Triple(AppIcons.Distance, cs.primary, cs.primaryContainer)
        CareKind.TOO_LOW -> Triple(AppIcons.ArrowDownTrend, semantic.warningFg, semantic.warningBg)
        CareKind.TOO_HIGH -> Triple(AppIcons.ArrowUpTrend, semantic.dangerFg, semantic.dangerBg)
        CareKind.WATER -> Triple(AppIcons.WaterDrop, cs.secondary, cs.secondaryContainer)
        CareKind.AIR -> Triple(AppIcons.Air, cs.secondary, cs.secondaryContainer)
        CareKind.SOIL -> Triple(AppIcons.Soil, cs.tertiary, cs.tertiaryContainer)
        CareKind.TIP -> Triple(Icons.Filled.Info, cs.primary, cs.primaryContainer)
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Surface(
            color = badgeBg,
            shape = CircleShape,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(34.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = note.title,
                style = MaterialTheme.typography.titleSmall,
                color = cs.onSurface,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = note.body,
                style = MaterialTheme.typography.bodyMedium,
                color = cs.onSurfaceVariant,
            )
        }
    }
}
