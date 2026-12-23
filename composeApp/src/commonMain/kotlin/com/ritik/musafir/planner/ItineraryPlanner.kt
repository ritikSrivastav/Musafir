package com.ritik.musafir.planner

import com.ritik.musafir.model.Place
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlinx.serialization.Serializable

data class LatLng(val lat: Double, val lng: Double)

/** Travel time (seconds) and road distance (metres) between every pair of stops: [from][to]. */
data class TravelMatrix(val seconds: List<List<Double>>, val meters: List<List<Double>>) {
    val size: Int get() = seconds.size
}

@Serializable
enum class Pace(val label: String, val activeHours: Int) {
    RELAXED("Relaxed", 6),
    NORMAL("Normal", 9),
    PACKED("Packed", 12),
}

enum class TravelMode(val label: String) {
    WALK("Walk"),
    AUTO("Auto / cab"),
    TAXI("Taxi or bus"),
}

data class Leg(val meters: Double, val seconds: Double, val mode: TravelMode)

/** A stop in the plan. [arrival] and [leave] are minutes after midnight. */
data class PlannedStop(val place: Place, val arrival: Int, val leave: Int)

/** One day: its stops in order, and the leg that leads to each stop after the first. */
data class DayPlan(val day: Int, val stops: List<PlannedStop>, val legs: List<Leg>)

/**
 * Turns a set of places into an ordered, day-by-day plan.
 * Pure logic, no network: the caller supplies the travel matrix.
 */
object ItineraryPlanner {

    private const val WALK_MAX_METERS = 1_200.0
    private const val AUTO_MAX_METERS = 15_000.0
    private const val WALK_METERS_PER_SECOND = 1.25 // 4.5 km/h

    /** Visiting order that starts at [start] and keeps total travel time low (nearest neighbour, then 2-opt). */
    fun order(m: TravelMatrix, start: Int = 0): List<Int> {
        val n = m.size
        if (n <= 2) return listOf(start) + (0 until n).filter { it != start }

        val route = mutableListOf(start)
        val left = (0 until n).filter { it != start }.toMutableSet()
        while (left.isNotEmpty()) {
            val here = route.last()
            val next = left.minBy { m.seconds[here][it] }
            route += next
            left -= next
        }

        // 2-opt on an open path; the first stop stays fixed.
        var improved = true
        var best = cost(route, m)
        while (improved) {
            improved = false
            for (i in 1 until n - 1) {
                for (k in i + 1 until n) {
                    val candidate = route.subList(0, i) + route.subList(i, k + 1).reversed() + route.subList(k + 1, n)
                    val c = cost(candidate, m)
                    if (c + 1e-6 < best) {
                        route.clear(); route += candidate
                        best = c
                        improved = true
                    }
                }
            }
        }
        return route
    }

    fun cost(route: List<Int>, m: TravelMatrix): Double =
        route.zipWithNext().sumOf { (a, b) -> m.seconds[a][b] }

    fun modeFor(meters: Double): TravelMode = when {
        meters <= WALK_MAX_METERS -> TravelMode.WALK
        meters <= AUTO_MAX_METERS -> TravelMode.AUTO
        else -> TravelMode.TAXI
    }

    fun legBetween(m: TravelMatrix, from: Int, to: Int): Leg {
        val meters = m.meters[from][to]
        val mode = modeFor(meters)
        val seconds = if (mode == TravelMode.WALK) meters / WALK_METERS_PER_SECOND else m.seconds[from][to]
        return Leg(meters, seconds, mode)
    }

    /**
     * Splits [places] (already in visiting order, matching the rows of [m]) into days.
     * A day starts at [dayStart] and fills up to the pace's active hours; a day is never left empty.
     */
    fun plan(places: List<Place>, m: TravelMatrix, pace: Pace, dayStart: Int = 9 * 60): List<DayPlan> {
        require(places.size == m.size) { "places and matrix must match" }
        if (places.isEmpty()) return emptyList()

        val limit = dayStart + pace.activeHours * 60
        val days = mutableListOf<DayPlan>()
        var stops = mutableListOf<PlannedStop>()
        var legs = mutableListOf<Leg>()
        var clock = dayStart

        places.forEachIndexed { i, place ->
            val visit = place.category.visitMinutes.coerceAtLeast(15)
            if (stops.isEmpty()) {
                stops += PlannedStop(place, clock, clock + visit)
                clock += visit
                return@forEachIndexed
            }
            val leg = legBetween(m, i - 1, i)
            val arrive = clock + (leg.seconds / 60).roundToInt()
            if (arrive + visit > limit) {
                days += DayPlan(days.size + 1, stops, legs)
                stops = mutableListOf(); legs = mutableListOf()
                clock = dayStart
                stops += PlannedStop(place, clock, clock + visit)
                clock += visit
            } else {
                legs += leg
                stops += PlannedStop(place, arrive, arrive + visit)
                clock = arrive + visit
            }
        }
        if (stops.isNotEmpty()) days += DayPlan(days.size + 1, stops, legs)
        return days
    }

    /** Straight-line distance in metres. */
    fun haversine(a: LatLng, b: LatLng): Double {
        val r = 6_371_000.0
        val dLat = (b.lat - a.lat) * PI / 180
        val dLng = (b.lng - a.lng) * PI / 180
        val h = sin(dLat / 2) * sin(dLat / 2) +
            cos(a.lat * PI / 180) * cos(b.lat * PI / 180) * sin(dLng / 2) * sin(dLng / 2)
        return 2 * r * asin(sqrt(h))
    }

    /** Rough matrix for when routing is unavailable: winding hill roads (×1.5) at 25 km/h. */
    fun estimateMatrix(points: List<LatLng>): TravelMatrix {
        val meters = points.map { a -> points.map { b -> haversine(a, b) * 1.5 } }
        val seconds = meters.map { row -> row.map { it / (25_000.0 / 3600) } }
        return TravelMatrix(seconds, meters)
    }
}

fun formatClock(minutes: Int): String {
    val h = (minutes / 60) % 24
    val m = minutes % 60
    return "${h.toString().padStart(2, '0')}:${m.toString().padStart(2, '0')}"
}

fun formatDuration(seconds: Double): String {
    val mins = (seconds / 60).roundToInt().coerceAtLeast(1)
    return if (mins < 60) "$mins min" else "${mins / 60} h ${(mins % 60).toString().padStart(2, '0')} min"
}

fun formatDistance(meters: Double): String =
    if (meters < 1000) "${meters.roundToInt()} m" else "${((meters / 100).roundToInt() / 10.0)} km"
