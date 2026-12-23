package com.ritik.musafir.data

import com.ritik.musafir.model.Category
import com.ritik.musafir.model.Place
import com.ritik.musafir.model.PlaceDetails
import io.ktor.client.call.body
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.content.TextContent
import io.ktor.http.isSuccess
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
private data class SearchRequest(
    @SerialName("p_q") val query: String? = null,
    @SerialName("p_cat") val category: Category? = null,
    @SerialName("p_lat") val lat: Double? = null,
    @SerialName("p_lng") val lng: Double? = null,
    @SerialName("p_radius_km") val radiusKm: Double? = null,
    @SerialName("p_limit") val limit: Int? = null,
)

@Serializable
private data class GetPlaceRequest(@SerialName("p_id") val id: Long)

/**
 * Talks to Supabase's REST API (PostgREST). The publishable key is meant to be public;
 * row level security in schema.sql makes `places` read-only for it.
 * Publishable keys are not JWTs, so they go in the `apikey` header only.
 */
class PlacesApi(
    private val baseUrl: String,
    private val publishableKey: String,
) {
    private suspend fun rpc(name: String, jsonBody: String): HttpResponse {
        val response = SharedHttp.post("${baseUrl.trimEnd('/')}/rest/v1/rpc/$name") {
            header("apikey", publishableKey)
            setBody(TextContent(jsonBody, ContentType.Application.Json))
        }
        if (!response.status.isSuccess()) {
            throw ApiException("$name failed (${response.status.value}): ${response.bodyAsText().take(200)}")
        }
        return response
    }

    suspend fun search(
        query: String?,
        category: Category?,
        lat: Double? = null,
        lng: Double? = null,
        radiusKm: Double? = null,
        limit: Int = 30,
    ): List<Place> =
        rpc(
            "search_places",
            AppJson.encodeToString(
                SearchRequest.serializer(),
                SearchRequest(query?.takeIf { it.isNotBlank() }, category, lat, lng, radiusKm, limit),
            ),
        ).body()

    /** Places near a point, nearest first, optionally of one category. */
    suspend fun nearby(lat: Double, lng: Double, radiusKm: Double, category: Category? = null, limit: Int = 12): List<Place> =
        search(query = null, category = category, lat = lat, lng = lng, radiusKm = radiusKm, limit = 100)
            .sortedBy { it.distanceKm ?: Double.MAX_VALUE }
            .take(limit)

    suspend fun getPlace(id: Long): PlaceDetails? =
        rpc("get_place", AppJson.encodeToString(GetPlaceRequest.serializer(), GetPlaceRequest(id))).body()
}
