package com.ritik.musafir.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.ritik.musafir.planner.LatLng
import kotlinx.coroutines.launch
import org.maplibre.compose.map.DefaultMapRuntime
import org.maplibre.compose.offline.DownloadProgress
import org.maplibre.compose.offline.DownloadStatus
import org.maplibre.compose.offline.OfflinePack
import org.maplibre.compose.offline.OfflinePackDefinition
import org.maplibre.compose.offline.OfflineStorageState
import org.maplibre.compose.offline.offlineStorage
import org.maplibre.spatialk.geojson.BoundingBox

private const val MARGIN_DEGREES = 0.05 // about 5 km around the route

/**
 * Downloads the map of the trip area (zoom 8–14: roads, villages and trails) so the map
 * works without signal. Named after the trip.
 */
@Composable
fun OfflineDownloadButton(tripName: String, path: List<LatLng>, modifier: Modifier = Modifier) {
    val storage = DefaultMapRuntime.instance.offlineStorage
    val state by storage.state.collectAsState()
    val scope = rememberCoroutineScope()
    val pixelRatio = LocalDensity.current.density
    OutlinedButton(
        enabled = state is OfflineStorageState.Ready && path.isNotEmpty(),
        onClick = {
            scope.launch {
                val pack = storage.create(
                    definition = OfflinePackDefinition.TilePyramid(
                        styleUrl = MAP_STYLE_URL,
                        bounds = BoundingBox(
                            west = path.minOf { it.lng } - MARGIN_DEGREES,
                            south = path.minOf { it.lat } - MARGIN_DEGREES,
                            east = path.maxOf { it.lng } + MARGIN_DEGREES,
                            north = path.maxOf { it.lat } + MARGIN_DEGREES,
                        ),
                        pixelRatio = pixelRatio,
                        minZoom = 8.0,
                        maxZoom = 14.0,
                    ),
                    metadata = tripName.encodeToByteArray(),
                )
                storage.resume(pack)
            }
        },
        modifier = modifier,
    ) { Text("Offline map") }
}

/** Downloaded map areas with their progress and a Delete button. */
@Composable
fun OfflinePackList() {
    val storage = DefaultMapRuntime.instance.offlineStorage
    val state by storage.state.collectAsState()
    val scope = rememberCoroutineScope()
    val packs = (state as? OfflineStorageState.Ready)?.packs.orEmpty()
    if (packs.isEmpty()) return
    Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        Text("Offline maps", style = MaterialTheme.typography.titleSmall)
        packs.forEach { pack -> PackRow(pack, onDelete = { scope.launch { storage.delete(pack) } }) }
    }
}

@Composable
private fun PackRow(pack: OfflinePack, onDelete: () -> Unit) {
    val metadata by pack.metadata.collectAsState()
    val progress by pack.downloadProgress.collectAsState()
    Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(metadata?.decodeToString() ?: "Map area", modifier = Modifier.weight(1f))
            TextButton(onClick = onDelete) { Text("Delete") }
        }
        when (val p = progress) {
            is DownloadProgress.Healthy -> {
                val fraction = if (p.requiredResourceCount > 0) p.completedResourceCount.toFloat() / p.requiredResourceCount else 0f
                LinearProgressIndicator(progress = { fraction }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.size(2.dp))
                Text(
                    when (p.status) {
                        DownloadStatus.Complete -> "Ready offline"
                        DownloadStatus.Paused -> "Paused"
                        else -> "Downloading… ${(fraction * 100).toInt()}%"
                    },
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            is DownloadProgress.Error -> Text("Download failed: ${p.message}", color = MaterialTheme.colorScheme.error)
            else -> Text("Waiting…", style = MaterialTheme.typography.bodySmall)
        }
    }
}
