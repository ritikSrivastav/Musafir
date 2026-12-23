package com.ritik.musafir.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ritik.musafir.data.Curated
import com.ritik.musafir.data.DayWeather
import com.ritik.musafir.data.PermitRule
import com.ritik.musafir.data.SeasonalRoad
import com.ritik.musafir.data.WeatherApi
import com.ritik.musafir.data.Who
import com.ritik.musafir.data.currentMonthIst
import com.ritik.musafir.data.isMonsoon
import com.ritik.musafir.data.monthName
import com.ritik.musafir.model.Place
import com.ritik.musafir.planner.LatLng

private val WarnBg = Color(0xFFFFF1E0)
private val WarnText = Color(0xFF8A4B00)
private val InfoBg = Color(0xFFE6F2F1)

/**
 * "Before you go" for one place: 3-day weather with warnings, permits, passes that shut in winter,
 * curated treks nearby, live road status link and emergency numbers.
 */
@Composable
fun BeforeYouGo(place: Place, weatherApi: WeatherApi) {
    val at = LatLng(place.lat, place.lng)
    val month = remember { currentMonthIst() }
    var weather by remember(place.id) { mutableStateOf<List<DayWeather>?>(null) }
    LaunchedEffect(place.id) { weather = weatherApi.forecast(place.lat, place.lng) }

    val permits = remember(place.id) { Curated.permitsAt(at) }
    val roads = remember(place.id) { Curated.roadsNear(at) }
    val treks = remember(place.id) { Curated.treksNear(at) }
    val uri = LocalUriHandler.current

    Column(Modifier.fillMaxWidth().padding(top = 16.dp)) {
        Text("Before you go", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)

        weather?.takeIf { it.isNotEmpty() }?.let { days ->
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                days.forEach { d ->
                    Column(
                        Modifier.weight(1f).background(InfoBg, RoundedCornerShape(12.dp)).padding(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(d.label, style = MaterialTheme.typography.labelSmall)
                        Text(d.emoji)
                        Text("${d.maxC.toInt()}° / ${d.minC.toInt()}°", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
            WeatherApi.alerts(days).forEach { Warning(it.text) }
        }
        if (weather?.isEmpty() == true) {
            Text("Weather unavailable offline.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        roads.forEach { r -> RoadLine(r, month) }
        if (isMonsoon(month) && place.state in setOf("HP", "UT")) {
            Warning("Monsoon (Jul–Sep): landslides often close hill roads. Keep a spare day and check road status each morning.")
        }
        permits.forEach { PermitCard(it) }

        if (treks.isNotEmpty()) {
            Spacer(Modifier.size(8.dp))
            treks.forEach { t ->
                Column(Modifier.fillMaxWidth().background(InfoBg, RoundedCornerShape(12.dp)).padding(10.dp).padding(bottom = 2.dp)) {
                    Text("🥾 ${t.name} trek", fontWeight = FontWeight.SemiBold)
                    Text(
                        "${t.difficulty} · ${t.days} · up to ~${t.maxAltitudeM} m\nBest: ${t.bestMonths} · Starts from ${t.startsFrom}" +
                            (t.permit?.let { "\nPermit: $it" } ?: ""),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                Spacer(Modifier.size(6.dp))
            }
        }

        val (label, url) = Curated.roadStatusUrl(place.state)
        Text(
            "Live road status: $label",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(top = 8.dp).clickable { uri.openUri(url) },
        )
        Text(Curated.EMERGENCY, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            "Rules checked Dec 2026; fees and dates change, so confirm on the official site.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
fun Warning(text: String) {
    Text(
        "⚠️ $text",
        style = MaterialTheme.typography.bodySmall,
        color = WarnText,
        modifier = Modifier.fillMaxWidth().padding(top = 6.dp).background(WarnBg, RoundedCornerShape(10.dp)).padding(8.dp),
    )
}

@Composable
private fun RoadLine(r: SeasonalRoad, month: Int) {
    if (Curated.isOpen(r, month)) {
        Text(
            "🛣️ ${r.name}: usually open in ${monthName(month)}. ${r.note}",
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(top = 6.dp),
        )
    } else {
        Warning("${r.name} is usually closed by snow in ${monthName(month)}. ${r.note}")
    }
}

@Composable
fun PermitCard(rule: PermitRule) {
    val uri = LocalUriHandler.current
    Column(Modifier.fillMaxWidth().padding(top = 6.dp).background(WarnBg, RoundedCornerShape(12.dp)).padding(10.dp)) {
        Text("🪪 ${rule.title}", fontWeight = FontWeight.SemiBold, color = WarnText)
        if (rule.who != Who.EVERYONE) Text(rule.who.label, style = MaterialTheme.typography.labelSmall, color = WarnText)
        Text(rule.summary, style = MaterialTheme.typography.bodySmall)
        Text(rule.howTo, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 2.dp))
        rule.officialUrl?.let { url ->
            Text(
                "Official site",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 4.dp).clickable { uri.openUri(url) },
            )
        }
    }
}

/** Trip-wide alerts: permits and closed passes along the route, and weather warnings at the stops. */
@Composable
fun TripAlerts(stops: List<Place>, route: List<LatLng>, weatherApi: WeatherApi) {
    val month = remember { currentMonthIst() }
    val points = remember(stops, route) {
        // Every stop, plus about every 2 km of the route (OSRM geometry points are dense).
        stops.map { LatLng(it.lat, it.lng) } + route.filterIndexed { i, _ -> i % 20 == 0 }
    }
    val permits = remember(points) { points.flatMap { Curated.permitsAt(it) }.distinctBy { it.id } }
    val closed = remember(points) {
        points.flatMap { Curated.roadsNear(it) }.distinctBy { it.name }.filterNot { Curated.isOpen(it, month) }
    }
    var weatherAlerts by remember(stops) { mutableStateOf<List<String>>(emptyList()) }
    LaunchedEffect(stops) {
        // Weather at up to 3 spread-out stops keeps it to 3 quick requests.
        val sample = if (stops.size <= 3) stops else listOf(stops.first(), stops[stops.size / 2], stops.last())
        weatherAlerts = sample.flatMap { s ->
            WeatherApi.alerts(weatherApi.forecast(s.lat, s.lng)).map { "${s.name}: ${it.text}" }
        }.distinct()
    }
    val monsoon = isMonsoon(month) && stops.any { it.state in setOf("HP", "UT") }
    if (permits.isEmpty() && closed.isEmpty() && weatherAlerts.isEmpty() && !monsoon) return

    Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        Text("Trip alerts", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        closed.forEach { Warning("${it.name} is usually closed by snow in ${monthName(month)}. ${it.note}") }
        weatherAlerts.forEach { Warning(it) }
        if (monsoon) Warning("Monsoon (Jul–Sep): landslides often close hill roads. Keep a spare day.")
        permits.forEach { PermitCard(it) }
    }
}
