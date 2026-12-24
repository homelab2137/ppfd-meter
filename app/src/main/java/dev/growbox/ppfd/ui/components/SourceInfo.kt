package dev.growbox.ppfd.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import dev.growbox.ppfd.model.Figure
import dev.growbox.ppfd.model.LightNeeds
import dev.growbox.ppfd.model.SourceType
import dev.growbox.ppfd.model.Toxicity
import dev.growbox.ppfd.model.ToxicityLevel

/** Where each figure of the plant page comes from. [general]: hours are advice for house plants at large. */
@Composable
fun LightSourcesBlock(light: LightNeeds, general: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = "Skąd te liczby",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.semantics { heading() },
        )
        SourcedFigure("Dolna granica: ${light.min.value} PPFD", light.min)
        SourcedFigure("Górna granica: ${light.max.value} PPFD", light.max)
        SourcedFigure(
            "Godziny światła: ${light.hours.value} h",
            light.hours,
            suffix = if (general) " (ogólne zalecenie dla roślin doniczkowych)" else "",
        )
        Explanation("DLI liczymy z PPFD i godzin.")
    }
}

@Composable
private fun SourcedFigure(label: String, figure: Figure, suffix: String = "") {
    Column {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
        Explanation(
            when (figure.type) {
                SourceType.DIRECT -> "Liczba ze źródła"
                SourceType.CONVERTED -> "Szacunek przeliczony ze źródła"
                SourceType.NONE -> "Bez źródła: nie znaleźliśmy potwierdzenia tej liczby"
            } + suffix,
        )
        figure.url?.let { SourceLink(it) }
    }
}

@Composable
fun ToxicityCard(toxicity: Toxicity) {
    BotanicalCard {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "Czy jest trująca dla zwierząt",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.semantics { heading() },
            )
            ToxicityLine("Koty", toxicity.cats)
            ToxicityLine("Psy", toxicity.dogs)
            toxicity.note?.let { Explanation(it) }
            toxicity.sourceUrl?.let { SourceLink(it) }
        }
    }
}

@Composable
private fun ToxicityLine(animal: String, level: ToxicityLevel) {
    val answer = when (level) {
        ToxicityLevel.TOXIC -> "trująca"
        ToxicityLevel.NOT_TOXIC -> "nietrująca"
        ToxicityLevel.UNKNOWN -> "brak danych"
    }
    Text(
        "$animal: $answer",
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurface,
    )
}

@Composable
private fun Explanation(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** The site's name, opening the page. Archived pages show the original site. */
@Composable
private fun SourceLink(url: String) {
    val uriHandler = LocalUriHandler.current
    val host = url.substringAfterLast("https://").substringAfterLast("http://")
        .substringBefore('/').removePrefix("www.")
    Text(
        text = "Źródło: $host",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.primary,
        textDecoration = TextDecoration.Underline,
        modifier = Modifier
            .fillMaxWidth()
            // Without a browser there is nothing to open; the name still says where to look.
            .clickable(role = Role.Button) { runCatching { uriHandler.openUri(url) } }
            .heightIn(min = 48.dp)
            .wrapContentHeight(),
    )
}
