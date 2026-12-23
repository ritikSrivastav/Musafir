package com.ritik.musafir.data

import com.ritik.musafir.planner.ItineraryPlanner
import com.ritik.musafir.planner.LatLng
import com.ritik.musafir.planner.TravelMatrix
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.http.isSuccess
import kotlinx.serialization.Serializable

/**
 * Road routing through an OSRM server. The default is the public OSRM demo, which is fine for
 * development but rate-limited; production should use our own server (see the spec).
 * Every call falls back to a straight-line estimate, so planning still works offline.
 */
class RoutingApi(private val baseUrl: String = "https://router.project-osrm.org") {

    @Serializable
    private data class TableResponse(
        val code: String,
        val durations: List<List<Double?>>? = null,
        val distances: List<List<Double?>>? = null,
    )

    @Serializable
    private data class RouteResponse(val code: String, val routes: List<Route> = emptyList())

    @Serializable
    private data class Route(val distance: Double, val duration: Double, val geometry: Geometry)

    @Serializable
    private data class Geometry(val coordinates: List<List<Double>>)

    private fun coords(points: List<LatLng>) = points.joinToString(";") { "${it.lng},${it.lat}" }

    /** Driving time and distance between every pair of points. Gaps OSRM can't route are estimated. */
    suspend fun matrix(points: List<LatLng>): TravelMatrix {
        val estimate = ItineraryPlanner.estimateMatrix(points)
        if (points.size < 2) return estimate
        return try {
            val response = SharedHttp.get("${baseUrl.trimEnd('/')}/table/v1/driving/${coords(points)}?annotations=duration,distance")
            if (!response.status.isSuccess()) return estimate
            val table: TableResponse = response.body()
            val d = table.durations ?: return estimate
            val m = table.distances ?: return estimate
            TravelMatrix(
                seconds = d.mapIndexed { i, row -> row.mapIndexed { j, v -> v ?: estimate.seconds[i][j] } },
                meters = m.mapIndexed { i, row -> row.mapIndexed { j, v -> v ?: estimate.meters[i][j] } },
            )
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            estimate
        }
    }

    /** Road geometry through [points] in order; straight lines if routing fails. */
    suspend fun path(points: List<LatLng>): List<LatLng> {
        if (points.size < 2) return points
        return try {
            val response = SharedHttp.get("${baseUrl.trimEnd('/')}/route/v1/driving/${coords(points)}?overview=full&geometries=geojson")
            if (!response.status.isSuccess()) return points
            val route: RouteResponse = response.body()
            route.routes.firstOrNull()?.geometry?.coordinates?.map { LatLng(lat = it[1], lng = it[0]) } ?: points
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            points
        }
    }
}
