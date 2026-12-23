package com.ritik.musafir.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.ritik.musafir.model.Place
import com.ritik.musafir.planner.LatLng
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonArray
import kotlinx.serialization.json.addJsonObject
import org.maplibre.compose.MaplibreComposable
import org.maplibre.compose.expression.dsl.const
import org.maplibre.compose.interaction.ClickResult
import org.maplibre.compose.layer.CircleLayer
import org.maplibre.compose.layer.LineLayer
import org.maplibre.compose.source.GeoJsonData
import org.maplibre.compose.source.rememberGeoJsonSource

/** Free OpenStreetMap vector tiles, no key: https://openfreemap.org */
const val MAP_STYLE_URL = "https://tiles.openfreemap.org/styles/liberty"

private val DayColors = listOf(
    Color(0xFF0E6B66), // teal
    Color(0xFFD9731F), // saffron
    Color(0xFF5B4BB7), // violet
    Color(0xFFC2185B), // rose
    Color(0xFF2E7D32), // green
    Color(0xFF1565C0), // blue
    Color(0xFF6D4C41), // brown
)

fun dayColor(day: Int): Color = DayColors[(day - 1).mod(DayColors.size)]

private fun pointsJson(places: List<Place>): String = buildJsonObject {
    put("type", "FeatureCollection")
    putJsonArray("features") {
        places.forEach { p ->
            addJsonObject {
                put("type", "Feature")
                putJsonObject("properties") { put("id", p.id) }
                putJsonObject("geometry") {
                    put("type", "Point")
                    putJsonArray("coordinates") { add(p.lng); add(p.lat) }
                }
            }
        }
    }
}.toString()

private fun lineJson(path: List<LatLng>): String = buildJsonObject {
    put("type", "Feature")
    putJsonObject("properties") {}
    putJsonObject("geometry") {
        put("type", "LineString")
        putJsonArray("coordinates") { path.forEach { addJsonArray { add(it.lng); add(it.lat) } } }
    }
}.toString()

/**
 * Everything drawn on top of the base map: route lines by day, search results, trip stops,
 * and a ring around the selected place. Tapping a pin calls [onPick] with the place id.
 */
@Composable
@MaplibreComposable
fun TripLayers(results: List<Place>, trip: TripState, selected: Place?, onPick: (Long) -> Unit) {
    // Route lines, one colour per day, under the pins.
    trip.paths.forEach { (day, path) ->
        key(day, path) {
            val src = rememberGeoJsonSource(GeoJsonData.JsonString(lineJson(path)))
            LineLayer(id = "route-casing-$day", source = src) {
                color = const(Color.White)
                width = const(7.dp)
            }
            LineLayer(id = "route-$day", source = src) {
                color = const(dayColor(day))
                width = const(4.dp)
            }
        }
    }

    // Search results that aren't in the trip yet.
    val tripIds = trip.stops.map { it.id }.toSet()
    val others = results.filter { it.id !in tripIds }
    key(others.map { it.id }) {
        val src = rememberGeoJsonSource(GeoJsonData.JsonString(pointsJson(others)))
        CircleLayer(id = "results", source = src) {
            radius = const(6.dp)
            color = const(Color(0xFF5B6661))
            strokeColor = const(Color.White)
            strokeWidth = const(2.dp)
            interactions {
                hitPadding = 10.dp
                onClick { event ->
                    event.hits.firstOrNull()?.feature?.properties?.get("id")?.jsonPrimitive?.longOrNull?.let(onPick)
                    ClickResult.Consume
                }
            }
        }
    }

    // Trip stops, coloured by day once a plan exists.
    val groups: Map<Int, List<Place>> =
        if (trip.plan.isEmpty()) mapOf(1 to trip.stops.toList())
        else trip.plan.associate { d -> d.day to d.stops.map { it.place } }
    groups.forEach { (day, places) ->
        key("stops", day, places.map { it.id }) {
            val src = rememberGeoJsonSource(GeoJsonData.JsonString(pointsJson(places)))
            CircleLayer(id = "stops-$day", source = src) {
                radius = const(9.dp)
                color = const(dayColor(day))
                strokeColor = const(Color.White)
                strokeWidth = const(3.dp)
                interactions {
                    hitPadding = 10.dp
                    onClick { event ->
                        event.hits.firstOrNull()?.feature?.properties?.get("id")?.jsonPrimitive?.longOrNull?.let(onPick)
                        ClickResult.Consume
                    }
                }
            }
        }
    }

    // Ring around the selected place.
    if (selected != null) {
        key("selected", selected.id) {
            val src = rememberGeoJsonSource(GeoJsonData.JsonString(pointsJson(listOf(selected))))
            CircleLayer(id = "selected-ring", source = src) {
                radius = const(15.dp)
                color = const(Color.Transparent)
                strokeColor = const(Color(0xFF1B2421))
                strokeWidth = const(2.dp)
            }
        }
    }
}
