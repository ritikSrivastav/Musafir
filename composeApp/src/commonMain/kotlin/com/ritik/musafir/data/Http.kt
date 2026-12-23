package com.ritik.musafir.data

import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.header
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json

class ApiException(message: String) : Exception(message)

@OptIn(ExperimentalSerializationApi::class)
internal val AppJson = Json {
    ignoreUnknownKeys = true
    explicitNulls = false // omit nulls so SQL defaults apply
}

/** One shared HTTP client. No engine named: Ktor picks OkHttp from the classpath on Android and desktop. */
internal val SharedHttp: HttpClient by lazy {
    HttpClient {
        install(ContentNegotiation) { json(AppJson) }
        install(HttpTimeout) { requestTimeoutMillis = 25_000 }
        defaultRequest {
            // Wikimedia and OSRM ask clients to identify themselves.
            header("User-Agent", "Musafir/0.2 (https://github.com/ritikSrivastav/Musafir)")
        }
    }
}
