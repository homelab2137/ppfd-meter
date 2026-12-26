package dev.growbox.ppfd.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.growbox.ppfd.Plant
import dev.growbox.ppfd.model.LoadedPage
import dev.growbox.ppfd.model.PlantPages
import dev.growbox.ppfd.model.PlantPage
import dev.growbox.ppfd.model.PlantPhoto
import dev.growbox.ppfd.ui.theme.BotanicalDarkColors

/** The page of a species, read off the main thread; null until it has been. */
@Composable
fun rememberPlantPage(id: String): LoadedPage? {
    val context = LocalContext.current.applicationContext
    // Keyed, so that one plant's page is never shown for another while that one's is being read.
    return key(id) {
        val loaded by produceState(PlantPages.cached(id)) {
            if (value == null) value = PlantPages.load(context, id)
        }
        loaded
    }
}

/**
 * The catalogue picture of a species, or the leaf where it has no photo, and a plain surface until that
 * is known. Decorative: the name is beside it.
 */
@Composable
fun PlantThumbnail(loaded: LoadedPage?, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(12.dp)
    val page = loaded?.page
    val photo = page?.photos?.getOrNull(page.coverIndex)
    if (loaded == null) {
        Box(modifier.size(56.dp).background(cs.surfaceContainerHigh, shape))
    } else if (photo != null) {
        AssetPhoto(photo.file, modifier.size(56.dp).clip(shape), alignment = page.coverAlignment)
    } else {
        Box(modifier.size(56.dp).background(cs.primaryContainer, shape), contentAlignment = Alignment.Center) {
            Icon(
                imageVector = AppIcons.Leaf,
                contentDescription = null,
                tint = cs.onPrimaryContainer,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

private val PlantPage.coverAlignment: Alignment
    get() = coverChoice?.let { BiasAlignment(2 * it.x - 1, 2 * it.y - 1) } ?: Alignment.Center

/** A photo that opens enlarged. */
@Composable
private fun TappablePhoto(
    photo: PlantPhoto,
    modifier: Modifier,
    onOpen: () -> Unit,
    alignment: Alignment = Alignment.Center,
) {
    AssetPhoto(
        photo.file,
        modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(role = Role.Button, onClickLabel = "powiększ", onClick = onOpen)
            .semantics { contentDescription = "Zdjęcie: ${photo.title}" },
        alignment = alignment,
    )
}

/** The picture at the top of a plant page and the way into all the others. */
@Composable
fun CoverPhoto(page: PlantPage, onOpen: () -> Unit) {
    val photo = page.photos[page.coverIndex]
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        TappablePhoto(photo, Modifier.fillMaxWidth().height(200.dp), onOpen, page.coverAlignment)
        Caption("Fot. ${photo.author} · ${photo.licence} · dotknij, aby zobaczyć zdjęcia (${page.photos.size})")
    }
}

/** A photo inside the page's text, with its title and who took it. */
@Composable
fun CaptionedPhoto(photo: PlantPhoto, onOpen: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        TappablePhoto(photo, Modifier.fillMaxWidth().aspectRatio(4f / 3f), onOpen)
        Text(photo.title, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
        Caption("Fot. ${photo.author} · ${photo.licence}")
    }
}

@Composable
private fun Caption(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** All the photos of a plant, one at a time on a black screen. Back closes it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PhotoViewer(plant: Plant, photos: List<PlantPhoto>, start: Int, onClose: () -> Unit) {
    var index by rememberSaveable(plant.id, start) { mutableIntStateOf(start) }
    val photo = photos[index.coerceIn(photos.indices)]
    // The dialog's window reaches behind the navigation bar without being told how tall the bar is,
    // so the height is read out here.
    val navigationBar = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        // The app's dark colours in either theme, so the photo stands on a dark ground.
        MaterialTheme(colorScheme = BotanicalDarkColors) {
            Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .padding(bottom = navigationBar)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FlowRow(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            "${index + 1} z ${photos.size}",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier
                                .align(Alignment.CenterVertically)
                                .semantics {
                                    heading()
                                    liveRegion = LiveRegionMode.Polite
                                    contentDescription = "${plant.name}, zdjęcie ${index + 1} z ${photos.size}"
                                },
                        )
                        TextButton(onClick = onClose, modifier = Modifier.heightIn(min = 48.dp)) { Text("Zamknij") }
                    }
                    // A tall photo is held to most of the screen, so its caption starts in view.
                    val tallest = (LocalConfiguration.current.screenHeightDp * 0.6f).dp
                    AssetPhoto(
                        photo.file,
                        Modifier
                            .align(Alignment.CenterHorizontally)
                            .heightIn(max = tallest)
                            .aspectRatio(photo.width.toFloat() / photo.height)
                            .semantics { contentDescription = "Powiększone zdjęcie: ${photo.title}" },
                        contentScale = ContentScale.Fit,
                    )
                    if (photos.size > 1) {
                        FlowRow(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            TextButton(
                                onClick = { index = (index + photos.size - 1) % photos.size },
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) { Text("Poprzednie") }
                            TextButton(
                                onClick = { index = (index + 1) % photos.size },
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) { Text("Następne") }
                        }
                    }
                    Text(photo.title, style = MaterialTheme.typography.bodyLarge)
                    Text(
                        "Fot. ${photo.author} · ${photo.licence} · zdjęcie zmniejszone",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    PhotoLinks(photo)
                }
            }
        }
    }
}

/** The licence and the page the photo comes from. */
@Composable
fun PhotoLinks(photo: PlantPhoto) {
    Column {
        WebLink("Licencja ${photo.licence}", photo.licenceUrl, "Licencja ${photo.licence}: ${photo.title}")
        WebLink("Strona źródłowa", photo.sourcePage, "Strona źródłowa: ${photo.title}")
    }
}
