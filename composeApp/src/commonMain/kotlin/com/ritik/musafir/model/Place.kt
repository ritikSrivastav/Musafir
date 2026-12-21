package com.ritik.musafir.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Matches the `place_category` enum in backend/schema.sql. */
@Serializable
enum class Category(val label: String) {
    @SerialName("scenic") SCENIC("Scenic"),
    @SerialName("religious") RELIGIOUS("Religious"),
    @SerialName("trekking") TREKKING("Trekking"),
    @SerialName("mountain") MOUNTAIN("Mountains"),
    @SerialName("lake") LAKE("Lakes"),
    @SerialName("waterfall") WATERFALL("Waterfalls"),
    @SerialName("heritage") HERITAGE("Heritage"),
    @SerialName("attraction") ATTRACTION("Attractions"),
    @SerialName("activity") ACTIVITY("Activities"),
    @SerialName("stay") STAY("Stays"),
    @SerialName("food") FOOD("Food"),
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

/** Human-readable state name for the two launch states; falls back to the code. */
fun stateName(code: String): String = when (code) {
    "HP" -> "Himachal Pradesh"
    "UT" -> "Uttarakhand"
    else -> code
}
