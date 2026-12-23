package com.ritik.musafir

import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import org.maplibre.compose.map.ProvideDesktopMapPresentationHost
import org.maplibre.compose.map.rememberDesktopAwtMapPresentationHost

fun main() = application {
    Window(
        onCloseRequest = ::exitApplication,
        title = "Musafir",
        state = rememberWindowState(width = 1200.dp, height = 820.dp),
    ) {
        // The map draws with this window's graphics context.
        ProvideDesktopMapPresentationHost(host = rememberDesktopAwtMapPresentationHost(window)) {
            App()
        }
    }
}
