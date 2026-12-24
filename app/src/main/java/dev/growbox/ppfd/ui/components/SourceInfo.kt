package dev.growbox.ppfd.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import dev.growbox.ppfd.CareNote
import dev.growbox.ppfd.HOUSEPLANT_HOURS
import dev.growbox.ppfd.Plant
import dev.growbox.ppfd.model.Figure
import dev.growbox.ppfd.model.LightNeeds
import dev.growbox.ppfd.model.PlantPage
import dev.growbox.ppfd.model.SourceType
import dev.growbox.ppfd.model.Toxicity
import dev.growbox.ppfd.model.ToxicityLevel

/** Where the figures and the care texts of a plant page come from, folded away until asked for. */
@Composable
fun SourcesCard(plant: Plant, light: LightNeeds, care: List<CareNote>, page: PlantPage? = null) {
    val topics = listOf("Opis" to plant.summarySources) + care.map { it.title to it.sources }
    val carePages = topics.flatMap { (topic, urls) -> urls.map { it to topic } }
        .groupBy({ it.first }, { it.second })
    BotanicalCard {
        FoldedSection("Skąd te liczby", key = plant.id) { LightFigures(light) }
        if (carePages.isNotEmpty()) {
            FoldedSection("Skąd te porady", key = plant.id) {
                carePages.forEach { (url, about) ->
                    Column {
                        Explanation(about.joinToString(", "))
                        SourceLink(url)
                    }
                }
            }
        }
        if (page != null) PageCredits(page, plant.id)
    }
}

/** The pages behind the longer read, and who took each photo. */
@Composable
private fun PageCredits(page: PlantPage, key: String) {
    if (page.sources.isNotEmpty()) {
        FoldedSection("Źródła opisu", key = key) {
            // Several pages can come from one site, so each is named by its address.
            page.sources.forEach { WebLink(it.substringAfter("://").removePrefix("www."), it) }
        }
    }
    if (page.photos.isNotEmpty()) {
        FoldedSection("Autorzy zdjęć i licencje", key = key) {
            Explanation("Wszystkie zdjęcia zmniejszone, bez retuszu.")
            page.photos.forEach { photo ->
                Column {
                    Text(
                        "${photo.title}. Fot. ${photo.author}, ${photo.licence}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    PhotoLinks(photo)
                }
            }
        }
    }
}

@Composable
internal fun FoldedSection(title: String, key: String, content: @Composable () -> Unit) {
    var open by rememberSaveable(key) { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClickLabel = if (open) "zwiń" else "rozwiń") { open = !open }
            .semantics {
                heading()
                stateDescription = if (open) "rozwinięte" else "zwinięte"
            }
            .heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Icon(
            imageVector = if (open) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    if (open) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) { content() }
    }
}

@Composable
private fun LightFigures(light: LightNeeds) {
    SourcedFigure("Dolna granica: ${light.min.value} PPFD", light.min)
    SourcedFigure("Górna granica: ${light.max.value} PPFD", light.max)
    SourcedFigure(
        "Godziny światła: ${light.hours.value} h",
        light.hours,
        suffix = if (light.hours == HOUSEPLANT_HOURS) " (ogólne zalecenie dla roślin doniczkowych)" else "",
    )
    Explanation("DLI liczymy z PPFD i godzin.")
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
    val host = url.substringAfterLast("https://").substringAfterLast("http://")
        .substringBefore('/').removePrefix("www.")
    WebLink("Źródło: $host", url)
}

/** Opens [url] in the browser. [spoken] replaces [text] where the same words repeat down a list. */
@Composable
fun WebLink(text: String, url: String, spoken: String? = null) {
    val uriHandler = LocalUriHandler.current
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.primary,
        textDecoration = TextDecoration.Underline,
        modifier = Modifier
            .fillMaxWidth()
            // Without a browser there is nothing to open; the name still says where to look.
            .clickable(role = Role.Button) { runCatching { uriHandler.openUri(url) } }
            .semantics { if (spoken != null) contentDescription = spoken }
            .heightIn(min = 48.dp)
            .wrapContentHeight(),
    )
}
