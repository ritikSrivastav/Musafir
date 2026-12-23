package com.ritik.musafir.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.ritik.musafir.data.RoutingApi
import com.ritik.musafir.data.SavedTrip
import com.ritik.musafir.model.Place
import com.ritik.musafir.planner.DayPlan
import com.ritik.musafir.planner.ItineraryPlanner
import com.ritik.musafir.planner.LatLng
import com.ritik.musafir.planner.Pace
import com.ritik.musafir.planner.TravelMatrix
import kotlinx.coroutines.CancellationException

/** The trip being planned: chosen places, pace, and the built itinerary. */
class TripState(private val routing: RoutingApi) {
    val stops = mutableStateListOf<Place>()
    var pace by mutableStateOf(Pace.NORMAL)
    var plan by mutableStateOf<List<DayPlan>>(emptyList())
        private set
    var paths by mutableStateOf<Map<Int, List<LatLng>>>(emptyMap())
        private set
    var selectedDay by mutableStateOf(1)
    var building by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    /** Name shown for the trip and used when saving; defaults to the first stop. */
    var name by mutableStateOf("")

    fun displayName() = name.ifBlank { stops.firstOrNull()?.let { "Trip from ${it.name}" } ?: "My trip" }

    fun toSaved() = SavedTrip(displayName(), pace, stops.toList())

    fun load(trip: SavedTrip) {
        stops.clear()
        stops += trip.stops
        pace = trip.pace
        name = trip.name
        clearPlan()
    }

    /** Every point of every day's route, for sizing the offline map. */
    fun allPathPoints(): List<LatLng> =
        paths.values.flatten().ifEmpty { stops.map { LatLng(it.lat, it.lng) } }

    fun contains(place: Place) = stops.any { it.id == place.id }

    fun add(place: Place) {
        if (!contains(place)) {
            stops += place
            clearPlan()
        }
    }

    fun remove(place: Place) {
        stops.removeAll { it.id == place.id }
        clearPlan()
    }

    fun clearPlan() {
        plan = emptyList()
        paths = emptyMap()
        selectedDay = 1
    }

    /** Day number of a stop in the built plan, or null before planning. */
    fun dayOf(placeId: Long): Int? = plan.firstOrNull { d -> d.stops.any { it.place.id == placeId } }?.day

    /** Orders the stops (starting from the first one added), splits them into days and fetches road paths. */
    suspend fun build() {
        if (stops.isEmpty()) return
        building = true
        error = null
        try {
            val points = stops.map { LatLng(it.lat, it.lng) }
            val m = routing.matrix(points)
            val order = ItineraryPlanner.order(m, start = 0)
            val ordered = order.map { stops[it] }
            val orderedMatrix = TravelMatrix(
                seconds = order.map { i -> order.map { j -> m.seconds[i][j] } },
                meters = order.map { i -> order.map { j -> m.meters[i][j] } },
            )
            val days = ItineraryPlanner.plan(ordered, orderedMatrix, pace)
            plan = days
            selectedDay = 1
            paths = days.associate { d -> d.day to routing.path(d.stops.map { LatLng(it.place.lat, it.place.lng) }) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message ?: "Could not build the itinerary"
        } finally {
            building = false
        }
    }
}
