package com.ritik.musafir.data

import com.ritik.musafir.model.Category
import com.ritik.musafir.model.Place
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.client.statement.bodyAsText
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
private data class SearchRequest(
    @SerialName("p_q") val query: String? = null,
    @SerialName("p_cat") val category: Category? = null,
    @SerialName("p_lat") val lat: Double? = null,
    @SerialName("p_lng") val lng: Double? = null,
    @SerialName("p_radius_km") val radiusKm: Double? = null,
    @SerialName("p_limit") val limit: Int? = null,
)

class ApiException(message: String) : Exception(message)

/**
 * Talks to Supabase's REST API (PostgREST). The publishable key is meant to be public;
 * row level security in schema.sql makes `places` read-only for it.
 * Publishable keys are not JWTs, so they go in the `apikey` header only.
 */
class PlacesApi(
    private val baseUrl: String,
    private val publishableKey: String,
) {
    @OptIn(ExperimentalSerializationApi::class)
    private val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false // omit nulls so the SQL defaults apply
    }

    // No engine named: Ktor picks OkHttp from the classpath on Android and desktop.
    private val client = HttpClient {
        install(ContentNegotiation) { json(json) }
        install(HttpTimeout) { requestTimeoutMillis = 15_000 }
        defaultRequest {
            header("apikey", publishableKey)
        }
    }

    suspend fun search(
        query: String?,
        category: Category?,
        lat: Double? = null,
        lng: Double? = null,
        radiusKm: Double? = null,
        limit: Int = 30,
    ): List<Place> {
        val response = client.post("${baseUrl.trimEnd('/')}/rest/v1/rpc/search_places") {
            contentType(ContentType.Application.Json)
            setBody(SearchRequest(query?.takeIf { it.isNotBlank() }, category, lat, lng, radiusKm, limit))
        }
        if (!response.status.isSuccess()) {
            throw ApiException("Search failed (${response.status.value}): ${response.bodyAsText().take(200)}")
        }
        return response.body()
    }
}
