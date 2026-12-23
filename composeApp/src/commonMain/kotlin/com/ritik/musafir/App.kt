package com.ritik.musafir

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.ritik.musafir.data.PlacesApi
import com.ritik.musafir.data.RoutingApi
import com.ritik.musafir.data.WeatherApi
import com.ritik.musafir.data.WikiApi
import com.ritik.musafir.ui.MapScreen
import com.ritik.musafir.ui.TravelTheme

/** Shared entry point for Android and desktop. */
@Composable
fun App() {
    val api = remember { PlacesApi(AppConfig.SUPABASE_URL, AppConfig.SUPABASE_PUBLISHABLE_KEY) }
    val routing = remember { RoutingApi() }
    val wiki = remember { WikiApi() }
    val weather = remember { WeatherApi() }
    TravelTheme {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            MapScreen(api, routing, wiki, weather)
        }
    }
}
