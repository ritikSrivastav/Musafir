package com.ritik.musafir.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Matches the `place_category` enum in backend/schema.sql. */
@Serializable
enum class Category(val label: String, val visitMinutes: Int) {
    @SerialName("scenic") SCENIC("Scenic", 60),
    @SerialName("religious") RELIGIOUS("Religious", 60),
    @SerialName("trekking") TREKKING("Trekking", 240),
    @SerialName("mountain") MOUNTAIN("Mountains", 90),
    @SerialName("lake") LAKE("Lakes", 75),
    @SerialName("waterfall") WATERFALL("Waterfalls", 75),
    @SerialName("heritage") HERITAGE("Heritage", 90),
    @SerialName("attraction") ATTRACTION("Attractions", 60),
    @SerialName("activity") ACTIVITY("Activities", 180),
    @SerialName("stay") STAY("Stays", 0),
    @SerialName("food") FOOD("Food", 60),
}

/** One row returned by the `search_places` RPC. */
@Serializable
data class Place(
    val id: Long,
    val name: String,
    val category: Category,
    val subcategory: String? = null,
    val state: String,
    val lat: Double,
    val lng: Double,
    @SerialName("distance_km") val distanceKm: Double? = null,
    val score: Float = 0f,
)

/** Extra fields for the place page, from the `get_place` RPC. */
@Serializable
data class PlaceDetails(
    val id: Long,
    val name: String,
    @SerialName("name_hi") val nameHi: String? = null,
    val category: Category,
    val subcategory: String? = null,
    val state: String,
    val lat: Double,
    val lng: Double,
    @SerialName("elevation_m") val elevationM: Int? = null,
    val wikidata: String? = null,
    val wikipedia: String? = null,
    val website: String? = null,
    val wikivoyage: String? = null,
    @SerialName("opening_hours") val openingHours: String? = null,
    val description: String? = null,
)

/** Human-readable state name; falls back to the code. */
fun stateName(code: String): String = when (code) {
    "HP" -> "Himachal Pradesh"
    "UT" -> "Uttarakhand"
    else -> code
}
