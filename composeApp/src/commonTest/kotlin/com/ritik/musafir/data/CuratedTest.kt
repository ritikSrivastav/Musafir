package com.ritik.musafir.data

import com.ritik.musafir.planner.LatLng
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CuratedTest {
    @Test fun rohtangPermitOnlyNearThePass() {
        assertTrue(Curated.permitsAt(LatLng(32.37, 77.25)).any { it.id == "rohtang" })
        assertTrue(Curated.permitsAt(LatLng(32.2432, 77.1892)).none { it.id == "rohtang" }) // Manali town
    }

    @Test fun kedarnathNeedsCharDhamRegistration() {
        assertTrue(Curated.permitsAt(LatLng(30.7352, 79.0669)).any { it.id == "chardham" })
    }

    @Test fun kunzumClosedInDecember() {
        val kunzum = Curated.seasonalRoads.first { it.name.startsWith("Kunzum") }
        assertTrue(!Curated.isOpen(kunzum, 12))
        assertTrue(Curated.isOpen(kunzum, 8))
    }

    @Test fun weatherAlerts() {
        val days = listOf(
            DayWeather("2026-12-23", 73, 2.0, -6.0, 8.0, 12.0),
            DayWeather("2026-12-24", 0, 10.0, -2.0, 0.0, 0.0),
        )
        val alerts = WeatherApi.alerts(days)
        assertEquals(1, alerts.size)
        assertTrue(alerts[0].text.startsWith("Snow 12 cm"))
    }

    @Test fun monthIsValid() {
        assertTrue(currentMonthIst() in 1..12)
    }
}
