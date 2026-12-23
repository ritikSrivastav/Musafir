package com.ritik.musafir.data

import com.ritik.musafir.model.Place
import com.ritik.musafir.planner.Pace
import com.russhwolf.settings.Settings
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer

/** A trip kept on the device, so it opens without network. Route times are re-estimated offline. */
@Serializable
data class SavedTrip(val name: String, val pace: Pace, val stops: List<Place>)

/** Saved trips in the platform's key-value store (SharedPreferences on Android, Preferences on desktop). */
class SavedTrips(private val settings: Settings = Settings()) {
    private val serializer = ListSerializer(SavedTrip.serializer())

    fun all(): List<SavedTrip> =
        settings.getStringOrNull(KEY)?.let { runCatching { AppJson.decodeFromString(serializer, it) }.getOrNull() }
            .orEmpty()

    /** Saves [trip], replacing any trip with the same name. */
    fun save(trip: SavedTrip) {
        val updated = all().filter { it.name != trip.name } + trip
        settings.putString(KEY, AppJson.encodeToString(serializer, updated))
    }

    fun delete(name: String) {
        settings.putString(KEY, AppJson.encodeToString(serializer, all().filter { it.name != name }))
    }

    private companion object {
        const val KEY = "saved_trips_v1"
    }
}
