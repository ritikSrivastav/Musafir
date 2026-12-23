package com.ritik.musafir.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.ritik.musafir.data.PlacesApi
import com.ritik.musafir.data.WeatherApi
import com.ritik.musafir.data.WikiApi
import com.ritik.musafir.data.WikiInfo
import com.ritik.musafir.model.Place
import com.ritik.musafir.model.PlaceDetails
import com.ritik.musafir.model.stateName
import io.ktor.http.encodeURLParameter
import kotlinx.coroutines.CancellationException

/**
 * The place page: what it is, a Wikipedia summary and photo, links out to vlogs, blogs and guides,
 * and places nearby.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlaceSheet(
    place: Place,
    api: PlacesApi,
    wiki: WikiApi,
    weather: WeatherApi,
    inTrip: Boolean,
    onToggleTrip: () -> Unit,
    onOpenPlace: (Place) -> Unit,
    onClose: () -> Unit,
) {
    var details by remember(place.id) { mutableStateOf<PlaceDetails?>(null) }
    var summary by remember(place.id) { mutableStateOf<WikiInfo?>(null) }
    var nearby by remember(place.id) { mutableStateOf<List<Place>>(emptyList()) }
    var loading by remember(place.id) { mutableStateOf(true) }

    LaunchedEffect(place.id) {
        loading = true
        try {
            val d = api.getPlace(place.id)
            details = d
            nearby = api.nearby(place.lat, place.lng, radiusKm = 10.0, limit = 13).filter { it.id != place.id }.take(12)
            summary = wiki.info(d?.wikidata, d?.wikipedia, place.name, place.lat, place.lng)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // The page still shows what we have; links out work without these.
        } finally {
            loading = false
        }
    }

    val uri = LocalUriHandler.current
    val q = "${place.name} ${stateName(place.state)}"

    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp)) {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Text(place.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                details?.nameHi?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                val facts = buildList {
                    add(place.category.label)
                    add(stateName(place.state))
                    details?.elevationM?.let { add("$it m") }
                }
                Text(facts.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            TextButton(onClick = onClose) { Text("Close") }
        }

        Spacer(Modifier.size(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (inTrip) OutlinedButton(onClick = onToggleTrip) { Text("Remove from trip") }
            else Button(onClick = onToggleTrip) { Text("Add to trip") }
            OutlinedButton(onClick = {
                uri.openUri("https://www.google.com/maps/dir/?api=1&destination=${place.lat},${place.lng}")
            }) { Text("Directions") }
        }

        summary?.imageUrl?.let { url ->
            Spacer(Modifier.size(12.dp))
            AsyncImage(
                model = url,
                contentDescription = place.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxWidth().height(180.dp).clip(RoundedCornerShape(16.dp)),
            )
        }

        Spacer(Modifier.size(12.dp))
        when {
            loading -> CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
            summary?.extract != null -> {
                val info = summary!!
                Text(info.extract!!, style = MaterialTheme.typography.bodyMedium, maxLines = 8, overflow = TextOverflow.Ellipsis)
                info.wikipediaUrl?.let { url ->
                    Text(
                        "From Wikipedia: ${info.title}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 4.dp).clickable { uri.openUri(url) },
                    )
                }
            }
            details?.description != null -> Text(details!!.description!!, style = MaterialTheme.typography.bodyMedium)
            else -> Text(
                "No write-up yet. The links below search vlogs, blogs and guides for this place.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Spacer(Modifier.size(16.dp))
        Text("Vlogs, blogs and guides", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.size(6.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AssistChip(
                onClick = { uri.openUri("https://www.youtube.com/results?search_query=${"$q travel vlog".encodeURLParameter()}") },
                label = { Text("YouTube vlogs") },
            )
            AssistChip(
                onClick = { uri.openUri("https://www.google.com/search?q=${"$q travel guide blog how to reach".encodeURLParameter()}") },
                label = { Text("Blogs & how to reach") },
            )
            AssistChip(
                onClick = {
                    val page = summary?.wikivoyageUrl
                        ?: details?.wikivoyage?.let { "https://en.wikivoyage.org/wiki/${it.replace(' ', '_')}" }
                        ?: "https://en.wikivoyage.org/w/index.php?search=${place.name.encodeURLParameter()}"
                    uri.openUri(page)
                },
                label = { Text("Wikivoyage") },
            )
            details?.website?.let { site ->
                AssistChip(onClick = { uri.openUri(site) }, label = { Text("Official site") })
            }
        }
        details?.openingHours?.let {
            Spacer(Modifier.size(8.dp))
            Text("Hours: $it", style = MaterialTheme.typography.bodySmall)
        }

        BeforeYouGo(place, weather)

        if (nearby.isNotEmpty()) {
            Spacer(Modifier.size(16.dp))
            Text("Nearby", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            nearby.forEach { n ->
                Row(
                    Modifier.fillMaxWidth().clickable { onOpenPlace(n) }.padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(n.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(n.category.label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    n.distanceKm?.let {
                        Text(
                            if (it < 1) "${(it * 1000).toInt()} m" else "${(it * 10).toInt() / 10.0} km",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        }
        Spacer(Modifier.size(8.dp))
        Text(
            "Map and place data © OpenStreetMap contributors",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
