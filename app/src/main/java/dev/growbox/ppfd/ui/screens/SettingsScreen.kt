package dev.growbox.ppfd.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import dev.growbox.ppfd.model.Calibration
import dev.growbox.ppfd.model.CalibrationCheck
import dev.growbox.ppfd.model.CUSTOM_LAMP
import dev.growbox.ppfd.model.LightMeterMath
import dev.growbox.ppfd.model.LightMode
import dev.growbox.ppfd.model.LightSettings
import dev.growbox.ppfd.model.LightSource
import dev.growbox.ppfd.model.WINDOW_LIGHT
import dev.growbox.ppfd.model.activeLight
import dev.growbox.ppfd.model.availableLamps
import dev.growbox.ppfd.model.replacedCalibrationNote
import dev.growbox.ppfd.ui.components.ActionRow
import dev.growbox.ppfd.ui.components.BotanicalCard
import dev.growbox.ppfd.ui.components.ButtonKind
import dev.growbox.ppfd.ui.components.ChoiceBar
import dev.growbox.ppfd.ui.components.HoursEditor
import dev.growbox.ppfd.ui.components.WideButton
import dev.growbox.ppfd.ui.components.LightModeSelector
import dev.growbox.ppfd.ui.theme.LocalBotanicalColors
import dev.growbox.ppfd.ui.theme.ThemeMode
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    themeMode: ThemeMode,
    light: LightSettings,
    calibration: Calibration,
    hours: Int,
    autoHours: Boolean,
    lux: Float?,
    hasSensor: Boolean,
    advancedOpen: Boolean,
    onToggleAdvanced: () -> Unit,
    onSelectTheme: (ThemeMode) -> Unit,
    onSelectMode: (LightMode) -> Unit,
    onSelectLamp: (String) -> Unit,
    onSetWindowCalibrated: (Boolean) -> Unit,
    onMoveCalibrationToWindow: () -> Unit,
    onChangeHours: (Int) -> Unit,
    onUseAutoHours: () -> Unit,
    onCheckCalibration: (Double?) -> CalibrationCheck,
    onSaveCalibration: (Double) -> Unit,
    onResetCalibration: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val semantic = LocalBotanicalColors.current
    val saved = calibration as? Calibration.Valid
    val active = activeLight(light, calibration)
    val isLamp = light.mode == LightMode.LAMP
    val currentPpfd = LightMeterMath.calculatePpfd(lux?.toDouble() ?: 0.0, active.factor)
    val currentDli = LightMeterMath.calculateDli(currentPpfd, hours)

    var refInput by remember { mutableStateOf("") }
    var pending by remember { mutableStateOf<CalibrationCheck.Ready?>(null) }
    var confirmReset by remember { mutableStateOf(false) }
    var editingHours by rememberSaveable { mutableStateOf(false) }

    pending?.let { ready ->
        AlertDialog(
            onDismissRequest = { pending = null },
            title = { Text("Zapisać kalibrację?") },
            text = {
                val replaced = replacedCalibrationNote(calibration)
                Text(
                    String.format(
                        Locale.US,
                        "Miernik: %.0f PPFD\nCzujnik telefonu: %.0f lx\nWspółczynnik: %.4f PPFD/lx\n" +
                            "Będzie działać tylko dla: %s.",
                        ready.referencePpfd,
                        ready.lux,
                        ready.factor,
                        light.mode.label,
                    ) + replaced?.let { "\n\n$it" }.orEmpty(),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onSaveCalibration(ready.factor)
                        pending = null
                        refInput = ""
                        onShowMessage("Zapisano kalibrację")
                    },
                ) { Text("Zapisz") }
            },
            dismissButton = {
                TextButton(onClick = { pending = null }) { Text("Anuluj") }
            },
        )
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("Usunąć kalibrację?") },
            text = { Text("Zapisany współczynnik zostanie usunięty.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onResetCalibration()
                        confirmReset = false
                        onShowMessage("Usunięto kalibrację")
                    },
                ) { Text("Usuń") }
            },
            dismissButton = {
                TextButton(onClick = { confirmReset = false }) { Text("Anuluj") }
            },
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "Ustawienia",
            style = MaterialTheme.typography.headlineMedium,
            color = cs.onBackground,
            modifier = Modifier.semantics { heading() },
        )

        // Theme selector
        BotanicalCard {
            Text(
                text = "Wygląd aplikacji",
                style = MaterialTheme.typography.titleMedium,
                color = cs.onSurface,
            )
            Text(
                text = "Tryb jasny zwiększa czytelność w pełnym słońcu; tryb ciemny nie razi przy lampach w growboxie.",
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp, bottom = 12.dp),
            )
            ChoiceBar(ThemeMode.entries, themeMode, { it.label }, onSelectTheme)
        }

        BotanicalCard {
            Text(
                text = "Godziny świecenia lampy",
                style = MaterialTheme.typography.titleMedium,
                color = cs.onSurface,
            )
            Text(
                text = if (autoHours) {
                    "Dopasowane do rośliny: $hours h na dobę."
                } else {
                    "Ustawione ręcznie: $hours h na dobę."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = cs.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp, bottom = 8.dp),
            )
            WideButton(
                text = if (editingHours) "Gotowe" else "Zmień godziny",
                onClick = { editingHours = !editingHours },
                kind = ButtonKind.OUTLINED,
            )
            if (editingHours) {
                Spacer(Modifier.height(8.dp))
                HoursEditor(hours, autoHours, onChangeHours, onUseAutoHours)
            }
        }

        BotanicalCard(containerColor = cs.surfaceContainerLow) {
            Text(
                text = "O dokładności pomiaru",
                style = MaterialTheme.typography.titleSmall,
                color = cs.onSurface,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Wynik to szacunek: czujniki telefonów się różnią i nie znamy błędu Twojego. " +
                    "Zakresy dla roślin są orientacyjne.",
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant,
            )
        }

        ActionRow(
            title = "Zaawansowane",
            subtitle = "kalibracja i przeliczniki",
            trailing = if (advancedOpen) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
            state = if (advancedOpen) "rozwinięte" else "zwinięte",
            onClick = onToggleAdvanced,
        )

        if (advancedOpen) {
            // Calibration card
            BotanicalCard {
                Text(
                    text = "Kalibracja miernikiem wzorcowym",
                    style = MaterialTheme.typography.titleMedium,
                    color = cs.onSurface,
                )
                Text(
                    text = "Zmierz miernikiem PAR/PPFD w tym samym punkcie, wpisz odczyt i naciśnij Kalibruj. " +
                        "Kalibracja będzie działać dla: ${light.mode.label}.",
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp, bottom = 12.dp),
                )

                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(cs.surfaceContainerLow)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column {
                        Text("Czujnik telefonu", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                        Text(
                            text = when {
                                !hasSensor -> "brak czujnika"
                                lux == null -> "-- lx"
                                else -> String.format(Locale.US, "%.0f lx", lux)
                            },
                            style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                            color = cs.onSurface,
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Aktualnie przeliczone", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                        Text(
                            text = if (lux != null) {
                                if (isLamp) {
                                    String.format(Locale.US, "%.0f PPFD · DLI %.1f", currentPpfd, currentDli)
                                } else {
                                    String.format(Locale.US, "%.0f PPFD", currentPpfd)
                                }
                            } else {
                                "--"
                            },
                            style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                            color = cs.primary,
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = refInput,
                    onValueChange = { refInput = it },
                    enabled = hasSensor,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Wzorzec PPFD") },
                    placeholder = { Text("np. 450") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(14.dp),
                )
                Spacer(Modifier.height(8.dp))
                WideButton(
                    text = "Kalibruj",
                    enabled = hasSensor,
                    onClick = {
                        val reference = refInput.trim().replace(',', '.').toDoubleOrNull()
                        when (val check = onCheckCalibration(reference)) {
                            is CalibrationCheck.Ready -> pending = check
                            is CalibrationCheck.Rejected -> onShowMessage(check.message)
                        }
                    },
                )

                Spacer(Modifier.height(10.dp))
                Text(
                    text = when (calibration) {
                        Calibration.None -> if (hasSensor) {
                            "Brak kalibracji."
                        } else {
                            "Ten telefon nie ma czujnika światła, więc kalibracja jest niedostępna."
                        }
                        Calibration.Invalid ->
                            "Zapisana kalibracja jest błędna i nie jest używana. Skalibruj ponownie lub ją usuń."
                        is Calibration.Valid -> String.format(
                            Locale.US,
                            "Zapisany współczynnik: %.4f PPFD/lx. Data: %s.\n%s",
                            calibration.factor,
                            calibration.savedAtMs?.let {
                                SimpleDateFormat("dd.MM.yyyy", Locale.US).format(Date(it))
                            } ?: "nieznana",
                            when (calibration.madeFor) {
                                null -> "Ze starszej wersji: działa dla lampy (Własna kalibracja). " +
                                    "Jeśli robiono ją przy oknie, przenieś ją."
                                else -> "Działa tylko dla: ${calibration.mode.label}."
                            },
                        )
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (calibration == Calibration.Invalid) semantic.warningFg else cs.onSurfaceVariant,
                )

                if (saved != null && saved.madeFor == null) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = {
                            onMoveCalibrationToWindow()
                            onShowMessage("Kalibracja przypisana do okna")
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text("To kalibracja z okna")
                    }
                }

                if (calibration != Calibration.None) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { confirmReset = true },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text("Usuń kalibrację")
                    }
                }
            }

            // Window or lamp, with the factor behind each choice
            BotanicalCard {
                Text(
                    text = "Przeliczniki lx → PPFD",
                    style = MaterialTheme.typography.titleMedium,
                    color = cs.onSurface,
                )
                Text(
                    text = "Liczby to przelicznik luksów na PPFD. Dla lamp czerwono-niebieskich potrzebna jest kalibracja.",
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp, bottom = 10.dp),
                )
                LightModeSelector(selected = light.mode, onSelect = onSelectMode)
                Spacer(Modifier.height(10.dp))

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (isLamp) {
                        availableLamps(calibration).forEach { lamp ->
                            LightRow(
                                source = if (lamp.id == active.id) active else lamp,
                                factor = if (lamp.isCustom) saved?.factor?.toDouble() else lamp.factor,
                                selected = lamp.id == active.id,
                                onClick = { onSelectLamp(lamp.id) },
                            )
                        }
                    } else {
                        val calibratedForWindow = saved?.mode == LightMode.WINDOW
                        LightRow(
                            source = WINDOW_LIGHT,
                            factor = WINDOW_LIGHT.factor,
                            selected = !active.isCustom,
                            onClick = { onSetWindowCalibrated(false) },
                        )
                        if (calibratedForWindow) {
                            LightRow(
                                source = CUSTOM_LAMP,
                                factor = saved?.factor?.toDouble(),
                                selected = active.isCustom,
                                onClick = { onSetWindowCalibrated(true) },
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun LightRow(source: LightSource, factor: Double?, selected: Boolean, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val semantic = LocalBotanicalColors.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (selected) cs.primaryContainer.copy(alpha = 0.5f) else cs.surfaceContainerLow,
        border = BorderStroke(1.dp, if (selected) cs.primary.copy(alpha = 0.55f) else semantic.cardBorder),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RadioButton(selected = selected, onClick = onClick)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = source.label,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    color = cs.onSurface,
                )
                Text(
                    text = source.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = factor?.let { String.format(Locale.US, "%.4f", it) } ?: "—",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum",
                ),
                color = cs.primary,
            )
        }
    }
}
