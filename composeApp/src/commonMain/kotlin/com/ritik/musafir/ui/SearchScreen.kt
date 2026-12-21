package com.ritik.musafir.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ritik.musafir.data.PlacesApi
import com.ritik.musafir.model.Category
import com.ritik.musafir.model.Place
import com.ritik.musafir.model.stateName
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

private sealed interface SearchUiState {
    data object Idle : SearchUiState
    data object Loading : SearchUiState
    data class Results(val places: List<Place>) : SearchUiState
    data class Error(val message: String) : SearchUiState
}

/**
 * Phase 1 screen: search places by name and filter by category.
 * The map (Phase 2) will sit behind this search bar.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(api: PlacesApi) {
    var query by remember { mutableStateOf("") }
    var category by remember { mutableStateOf<Category?>(null) }
    var state by remember { mutableStateOf<SearchUiState>(SearchUiState.Idle) }

    LaunchedEffect(query, category) {
        if (query.isBlank() && category == null) {
            state = SearchUiState.Idle
            return@LaunchedEffect
        }
        delay(300) // debounce typing; a new key cancels this effect
        state = SearchUiState.Loading
        state = try {
            SearchUiState.Results(api.search(query, category))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            SearchUiState.Error(e.message ?: "Something went wrong")
        }
    }

    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        Text(
            "Where to?",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = 16.dp, top = 16.dp, end = 16.dp),
        )
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { Text("Search places in Himachal and Uttarakhand") },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().padding(16.dp),
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(Category.entries) { c ->
                FilterChip(
                    selected = category == c,
                    onClick = { category = if (category == c) null else c },
                    label = { Text(c.label) },
                )
            }
        }
        Spacer(Modifier.height(8.dp))

        when (val s = state) {
            SearchUiState.Idle -> Hint("Type a place name or pick a category.")
            SearchUiState.Loading -> Box(Modifier.fillMaxWidth().padding(32.dp), Alignment.Center) {
                CircularProgressIndicator()
            }
            is SearchUiState.Error -> Hint(s.message)
            is SearchUiState.Results ->
                if (s.places.isEmpty()) Hint("No places found.")
                else LazyColumn(Modifier.fillMaxSize()) {
                    items(s.places, key = { it.id }) { place ->
                        PlaceRow(place)
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                    }
                }
        }
    }
}

@Composable
private fun PlaceRow(place: Place) {
    val km = place.distanceKm
    ListItem(
        headlineContent = { Text(place.name, fontWeight = FontWeight.Medium) },
        supportingContent = { Text("${place.category.label} · ${stateName(place.state)}") },
        trailingContent = if (km != null) {
            { Text("${(km * 10).toInt() / 10.0} km") }
        } else {
            null
        },
    )
}

@Composable
private fun Hint(text: String) {
    Text(
        text,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 24.dp),
    )
}
