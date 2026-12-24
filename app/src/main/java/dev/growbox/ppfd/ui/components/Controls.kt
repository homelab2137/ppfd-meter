package dev.growbox.ppfd.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.growbox.ppfd.model.MAX_HOURS
import dev.growbox.ppfd.model.MIN_HOURS

private val HOURS_PRESETS = listOf(10, 12, 16, 18, 20, 24)

/** True when the font is so large that rows have to stack. */
@Composable
fun isLargeFont(): Boolean = LocalDensity.current.fontScale >= 1.5f

/** Marks a chosen option on screen; a screen reader gets the name alone, the state says the rest. */
@Composable
fun ChoiceLabel(text: String, chosen: Boolean, style: TextStyle = LocalTextStyle.current) {
    Text(
        text = if (chosen) "✓ $text" else text,
        style = style,
        modifier = Modifier.semantics { contentDescription = text },
    )
}

/** A chip that is one of several exclusive choices, so it is announced as a radio button. */
@Composable
fun ChoiceChip(
    selected: Boolean,
    onClick: () -> Unit,
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
    shape: Shape = FilterChipDefaults.shape,
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { ChoiceLabel(text, selected, style) },
        shape = shape,
        modifier = modifier.heightIn(min = 48.dp).semantics { role = Role.RadioButton },
    )
}

/** One choice out of a few. The check mark says which, so colour is not the only signal. */
@Composable
fun <T> ChoiceBar(
    options: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    spoken: (T) -> String = label,
    stackAtLargeFont: Boolean = options.size > 2,
) {
    val cs = MaterialTheme.colorScheme
    val option: @Composable (T, Modifier) -> Unit = { option, sizing ->
        val isSelected = option == selected
        Box(
            modifier = sizing
                .heightIn(min = 48.dp)
                .background(if (isSelected) cs.secondaryContainer else cs.surface)
                .selectable(selected = isSelected, role = Role.RadioButton) { onSelect(option) }
                .padding(horizontal = 4.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            val name = label(option)
            val said = spoken(option)
            Text(
                text = (if (isSelected) "✓ " else "") + name,
                style = MaterialTheme.typography.labelLarge,
                color = if (isSelected) cs.onSecondaryContainer else cs.onSurface,
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { contentDescription = said },
            )
        }
    }
    // Three words side by side do not fit a narrow phone at a large font.
    val stacked = isLargeFont() && stackAtLargeFont
    Surface(shape = RoundedCornerShape(24.dp), color = cs.surface, border = BorderStroke(1.dp, cs.outline)) {
        if (stacked) {
            Column(modifier = Modifier.fillMaxWidth().selectableGroup()) {
                options.forEach { option(it, Modifier.fillMaxWidth()) }
            }
        } else {
            Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min).selectableGroup()) {
                options.forEach { option(it, Modifier.weight(1f).fillMaxHeight()) }
            }
        }
    }
}

enum class ButtonKind { FILLED, OUTLINED, TEXT }

/** A full-width button that grows with the text. */
@Composable
fun WideButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    kind: ButtonKind = ButtonKind.FILLED,
    enabled: Boolean = true,
) {
    val sized = modifier.fillMaxWidth().heightIn(min = 52.dp)
    val padding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
    val content: @Composable () -> Unit = {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center)
    }
    when (kind) {
        ButtonKind.FILLED -> Button(onClick, sized, enabled, contentPadding = padding) { content() }
        ButtonKind.OUTLINED -> OutlinedButton(onClick, sized, enabled, contentPadding = padding) { content() }
        ButtonKind.TEXT -> TextButton(onClick, sized, enabled, contentPadding = padding) { content() }
    }
}

/** A tappable row: something on the left, two lines of text, an action or chevron on the right. */
@Composable
fun ActionRow(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    leading: ImageVector? = null,
    badge: Boolean = false,
    action: String? = null,
    trailing: ImageVector? = null,
    current: Boolean = false,
    state: String? = null,
) {
    val cs = MaterialTheme.colorScheme
    val large = isLargeFont()
    Surface(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .semantics {
                role = Role.Button
                if (state != null) stateDescription = state
            },
        shape = RoundedCornerShape(16.dp),
        color = cs.surface,
        border = BorderStroke(if (current) 2.dp else 1.dp, if (current) cs.primary else cs.outlineVariant),
    ) {
        Row(
            modifier = Modifier.heightIn(min = 56.dp).padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // At large fonts the text needs the room that the picture would take.
            if (leading != null && !large) {
                Box(
                    modifier = if (badge) {
                        Modifier.size(40.dp).background(cs.primaryContainer, CircleShape)
                    } else {
                        Modifier.size(24.dp)
                    },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        leading,
                        contentDescription = null,
                        tint = if (badge) cs.onPrimaryContainer else cs.onSurface,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = cs.onSurface)
                if (subtitle != null) {
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                }
                if (action != null && large) {
                    Text(action, style = MaterialTheme.typography.labelLarge, color = cs.primary)
                }
            }
            if (action != null && !large) {
                Text(action, style = MaterialTheme.typography.labelLarge, color = cs.primary)
            }
            if (trailing != null) {
                Icon(trailing, contentDescription = null, modifier = Modifier.size(20.dp), tint = cs.onSurfaceVariant)
            }
        }
    }
}

/** Lamp hours: the plant's own, a preset, or any number of hours. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HoursEditor(
    hours: Int,
    autoHours: Boolean,
    onSelectHours: (Int) -> Unit,
    onUseAutoHours: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.selectableGroup(),
        ) {
            ChoiceChip(autoHours, onUseAutoHours, "Auto")
            HOURS_PRESETS.forEach { preset ->
                ChoiceChip(!autoHours && hours == preset, { onSelectHours(preset) }, "$preset h")
            }
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            OutlinedButton(
                onClick = { onSelectHours(hours - 1) },
                enabled = hours > MIN_HOURS,
                modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = "Godzinę mniej" },
            ) { Text("−", style = MaterialTheme.typography.titleMedium) }
            OutlinedButton(
                onClick = { onSelectHours(hours + 1) },
                enabled = hours < MAX_HOURS,
                modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = "Godzinę więcej" },
            ) { Text("+", style = MaterialTheme.typography.titleMedium) }
            Text(
                "$hours h na dobę",
                style = MaterialTheme.typography.titleSmall,
                // The plus and minus buttons do not repeat the new value, so this says it.
                modifier = Modifier
                    .align(Alignment.CenterVertically)
                    .semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
    }
}
