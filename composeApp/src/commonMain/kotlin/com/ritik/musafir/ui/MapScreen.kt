package com.ritik.musafir.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ritik.musafir.data.PlacesApi
import com.ritik.musafir.data.RoutingApi
import com.ritik.musafir.data.SavedTrips
import com.ritik.musafir.data.WeatherApi
import com.ritik.musafir.data.WikiApi
import com.ritik.musafir.model.Category
import com.ritik.musafir.model.Place
import com.ritik.musafir.model.stateName
import com.ritik.musafir.planner.Pace
import com.ritik.musafir.planner.TravelMode
import com.ritik.musafir.planner.formatClock
import com.ritik.musafir.planner.formatDistance
import com.ritik.musafir.planner.formatDuration
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.maplibre.compose.camera.CameraFit
import org.maplibre.compose.camera.CameraPosition
import org.maplibre.compose.camera.CameraUpdate
import org.maplibre.compose.camera.DpPadding
import org.maplibre.compose.interaction.ClickResult
import org.maplibre.compose.interaction.MapInteractions
import org.maplibre.compose.map.MaplibreMap
import org.maplibre.compose.map.rememberMapState
import org.maplibre.compose.style.BaseStyle
import org.maplibre.spatialk.geojson.BoundingBox
import org.maplibre.spatialk.geojson.Position

/** The main screen: a map with search on top and the trip (or a place page) at the bottom. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapScreen(api: PlacesApi, routing: RoutingApi, wiki: WikiApi, weather: WeatherApi) {
    val trip = remember { TripState(routing) }
    val scope = rememberCoroutineScope()

    var query by remember { mutableStateOf("") }
    var category by remember { mutableStateOf<Category?>(null) }
    var results by remember { mutableStateOf<List<Place>>(emptyList()) }
    var showList by remember { mutableStateOf(false) }
    var searchError by remember { mutableStateOf<String?>(null) }
    var selected by remember { mutableStateOf<Place?>(null) }

    val mapState = rememberMapState(
        baseStyle = BaseStyle.Uri(MAP_STYLE_URL),
        // Between Himachal and Uttarakhand, so both launch states are in view.
        initialCameraPosition = CameraPosition(center = Position(latitude = 31.2, longitude = 78.0), zoom = 6.2),
    ) {
        TripLayers(
            results = results,
            trip = trip,
            selected = selected,
            onPick = { id -> selected = (results + trip.stops).firstOrNull { it.id == id } },
        )
    }

    // Search as the user types (debounced) or picks a category.
    LaunchedEffect(query, category) {
        if (query.isBlank() && category == null) {
            results = emptyList(); searchError = null
            return@LaunchedEffect
        }
        delay(300)
        try {
            results = api.search(query, category, limit = if (category != null && query.isBlank()) 100 else 30)
            searchError = null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            searchError = e.message ?: "Search failed"
        }
    }

    // Fly to a selected place.
    LaunchedEffect(selected?.id) {
        val p = selected ?: return@LaunchedEffect
        mapState.animateCamera(
            CameraUpdate(
                center = Position(latitude = p.lat, longitude = p.lng),
                zoom = maxOf(mapState.cameraPosition.zoom, 12.0),
            ),
        )
    }

    // Show the whole route once it's built.
    LaunchedEffect(trip.paths) {
        val all = trip.paths.values.flatten()
        if (all.size < 2) return@LaunchedEffect
        mapState.animateCameraToBounds(
            boundingBox = BoundingBox(
                west = all.minOf { it.lng }, south = all.minOf { it.lat },
                east = all.maxOf { it.lng }, north = all.maxOf { it.lat },
            ),
            fit = CameraFit(margin = DpPadding(left = 40.dp, top = 180.dp, right = 40.dp, bottom = 380.dp)),
        )
    }

    Box(Modifier.fillMaxSize()) {
        MaplibreMap(
            modifier = Modifier.fillMaxSize(),
            state = mapState,
            interactions = MapInteractions {
                onUnhandledClick {
                    showList = false
                    ClickResult.Pass
                }
            },
        )

        // Search bar, category chips and the results list.
        Column(Modifier.safeDrawingPadding().padding(12.dp).fillMaxWidth()) {
            Surface(shape = RoundedCornerShape(16.dp), shadowElevation = 4.dp) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it; showList = true },
                    placeholder = { Text("Search places — try Hadimba, Kedarnath…") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        unfocusedBorderColor = Color.Transparent,
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    ),
                    trailingIcon = {
                        if (query.isNotEmpty()) TextButton(onClick = { query = ""; showList = false }) { Text("Clear") }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(Modifier.size(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(Category.entries) { c ->
                    FilterChip(
                        selected = category == c,
                        onClick = { category = if (category == c) null else c; showList = false },
                        label = { Text(c.label) },
                        colors = FilterChipDefaults.filterChipColors(containerColor = MaterialTheme.colorScheme.surface),
                    )
                }
            }
            searchError?.let {
                Surface(shape = RoundedCornerShape(12.dp), modifier = Modifier.padding(top = 8.dp)) {
                    Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(12.dp))
                }
            }
            if (showList && query.isNotBlank() && results.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    shadowElevation = 4.dp,
                    modifier = Modifier.padding(top = 8.dp).heightIn(max = 300.dp),
                ) {
                    LazyColumn {
                        items(results, key = { it.id }) { p ->
                            Column(
                                Modifier.fillMaxWidth().clickable { selected = p; showList = false }
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                            ) {
                                Text(p.name, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    "${p.category.label} · ${stateName(p.state)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Bottom panel: the selected place's page, or the trip.
        Surface(
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            shadowElevation = 12.dp,
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().heightIn(max = 460.dp),
        ) {
          Box(Modifier.navigationBarsPadding()) {
            val place = selected
            if (place != null) {
                PlaceSheet(
                    place = place,
                    api = api,
                    wiki = wiki,
                    weather = weather,
                    inTrip = trip.contains(place),
                    onToggleTrip = { if (trip.contains(place)) trip.remove(place) else trip.add(place) },
                    onOpenPlace = { selected = it },
                    onClose = { selected = null },
                )
            } else {
                TripPanel(
                    trip = trip,
                    weather = weather,
                    onOpenPlace = { selected = it },
                    onBuild = { scope.launch { trip.build() } },
                )
            }
          }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TripPanel(trip: TripState, weather: WeatherApi, onOpenPlace: (Place) -> Unit, onBuild: () -> Unit) {
    val saved = remember { SavedTrips() }
    var savedList by remember { mutableStateOf(saved.all()) }
    var savedMessage by remember { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp)) {
        if (trip.plan.isEmpty()) {
            Text("Your trip", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            Text(
                if (trip.stops.isEmpty()) "Search or tap a pin, then add places to your trip."
                else "${trip.stops.size} places · starts from ${trip.stops.first().name}",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
            if (trip.stops.isEmpty() && savedList.isNotEmpty()) {
                Spacer(Modifier.size(12.dp))
                Text("Saved trips", style = MaterialTheme.typography.titleSmall)
                savedList.forEach { t ->
                    Row(
                        Modifier.fillMaxWidth().clickable { trip.load(t); onBuild() }.padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(t.name, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                "${t.stops.size} places · ${t.pace.label} pace",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        TextButton(onClick = { saved.delete(t.name); savedList = saved.all() }) { Text("Delete") }
                    }
                }
            }
            if (trip.stops.isNotEmpty()) {
                Spacer(Modifier.size(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Pace.entries.forEach { p ->
                        FilterChip(selected = trip.pace == p, onClick = { trip.pace = p }, label = { Text("${p.label} pace") })
                    }
                }
                Spacer(Modifier.size(8.dp))
                trip.stops.forEachIndexed { i, p ->
                    Row(
                        Modifier.fillMaxWidth().clickable { onOpenPlace(p) }.padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        NumberDot(i + 1, dayColor(1))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(p.name, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(p.category.label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        TextButton(onClick = { trip.remove(p) }) { Text("Remove") }
                    }
                }
                Spacer(Modifier.size(12.dp))
                Button(
                    onClick = onBuild,
                    enabled = trip.stops.size >= 2 && !trip.building,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (trip.building) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                    else Text(if (trip.stops.size < 2) "Add at least 2 places" else "Build itinerary")
                }
                trip.error?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 8.dp)) }
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "${trip.plan.size}-day itinerary",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = { trip.clearPlan() }) { Text("Edit stops") }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = {
                        saved.save(trip.toSaved())
                        savedList = saved.all()
                        savedMessage = "Saved \"${trip.displayName()}\" on this device. Find it under Your trip."
                    },
                    modifier = Modifier.weight(1f),
                ) { Text("Save trip") }
                OfflineDownloadButton(trip.displayName(), trip.allPathPoints(), Modifier.weight(1f))
            }
            savedMessage?.let { Text(it, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp)) }
            OfflinePackList()
            TripAlerts(trip.stops.toList(), trip.allPathPoints(), weather)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(vertical = 8.dp)) {
                items(trip.plan) { d ->
                    FilterChip(
                        selected = trip.selectedDay == d.day,
                        onClick = { trip.selectedDay = d.day },
                        label = { Text("Day ${d.day}") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = dayColor(d.day),
                            selectedLabelColor = Color.White,
                        ),
                    )
                }
            }
            val day = trip.plan.firstOrNull { it.day == trip.selectedDay } ?: trip.plan.first()
            day.stops.forEachIndexed { i, s ->
                if (i > 0) {
                    val leg = day.legs[i - 1]
                    val icon = when (leg.mode) {
                        TravelMode.WALK -> "🚶"
                        TravelMode.AUTO -> "🛺"
                        TravelMode.TAXI -> "🚕"
                    }
                    Text(
                        "$icon ${leg.mode.label} · ${formatDuration(leg.seconds)} · ${formatDistance(leg.meters)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 64.dp, top = 2.dp, bottom = 2.dp),
                    )
                }
                Row(
                    Modifier.fillMaxWidth().clickable { onOpenPlace(s.place) }.padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        formatClock(s.arrival),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.width(48.dp),
                    )
                    NumberDot(i + 1, dayColor(day.day))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(s.place.name, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            "${s.place.category.label} · until ${formatClock(s.leave)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            Text(
                "Travel times are road estimates; check local conditions in the hills.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.size(8.dp))
            Spacer(Modifier.size(8.dp))
            OutlinedButton(onClick = { trip.clearPlan() }, modifier = Modifier.fillMaxWidth()) { Text("Change pace or stops") }
        }
    }
}

@Composable
fun NumberDot(n: Int, color: Color) {
    Box(Modifier.size(26.dp).background(color, CircleShape), contentAlignment = Alignment.Center) {
        Text("$n", color = Color.White, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
    }
}
