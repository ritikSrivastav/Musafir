package com.ritik.musafir.planner

import com.ritik.musafir.model.Category
import com.ritik.musafir.model.Place
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ItineraryPlannerTest {

    private fun place(id: Long, lat: Double, lng: Double, cat: Category = Category.SCENIC) =
        Place(id = id, name = "P$id", category = cat, state = "HP", lat = lat, lng = lng)

    @Test
    fun orderVisitsPointsAlongALineInSequence() {
        // Points on a line, given out of order; starting at the west end the best path is west → east.
        val pts = listOf(LatLng(32.0, 77.00), LatLng(32.0, 77.30), LatLng(32.0, 77.10), LatLng(32.0, 77.20))
        val order = ItineraryPlanner.order(ItineraryPlanner.estimateMatrix(pts), start = 0)
        assertEquals(listOf(0, 2, 3, 1), order)
    }

    @Test
    fun orderKeepsTheStartAndVisitsEveryStopOnce() {
        val pts = List(8) { LatLng(32.0 + (it * 37 % 11) / 100.0, 77.0 + (it * 53 % 13) / 100.0) }
        val order = ItineraryPlanner.order(ItineraryPlanner.estimateMatrix(pts), start = 3)
        assertEquals(3, order.first())
        assertEquals((0 until 8).toSet(), order.toSet())
        assertEquals(8, order.size)
    }

    @Test
    fun modeDependsOnDistance() {
        assertEquals(TravelMode.WALK, ItineraryPlanner.modeFor(800.0))
        assertEquals(TravelMode.AUTO, ItineraryPlanner.modeFor(5_000.0))
        assertEquals(TravelMode.TAXI, ItineraryPlanner.modeFor(40_000.0))
    }

    @Test
    fun planSplitsIntoDaysWhenThePaceIsFull() {
        // Five 4-hour treks a few km apart: a relaxed 6-hour day fits only one.
        val places = List(5) { place(it.toLong(), 32.0, 77.0 + it * 0.03, Category.TREKKING) }
        val m = ItineraryPlanner.estimateMatrix(places.map { LatLng(it.lat, it.lng) })
        val days = ItineraryPlanner.plan(places, m, Pace.RELAXED)
        assertEquals(5, days.size)
        assertTrue(days.all { it.stops.size == 1 && it.legs.isEmpty() })
        assertEquals(9 * 60, days[1].stops[0].arrival)
    }

    @Test
    fun planKeepsTimesMovingForward() {
        val places = List(4) { place(it.toLong(), 32.24, 77.18 + it * 0.005) }
        val m = ItineraryPlanner.estimateMatrix(places.map { LatLng(it.lat, it.lng) })
        val days = ItineraryPlanner.plan(places, m, Pace.NORMAL)
        assertEquals(1, days.size)
        val stops = days[0].stops
        assertEquals(3, days[0].legs.size)
        stops.zipWithNext().forEach { (a, b) -> assertTrue(b.arrival >= a.leave) }
    }

    @Test
    fun formatting() {
        assertEquals("09:05", formatClock(9 * 60 + 5))
        assertEquals("1 h 05 min", formatDuration(65 * 60.0))
        assertEquals("850 m", formatDistance(850.0))
        assertEquals("12.3 km", formatDistance(12_340.0))
    }
}
