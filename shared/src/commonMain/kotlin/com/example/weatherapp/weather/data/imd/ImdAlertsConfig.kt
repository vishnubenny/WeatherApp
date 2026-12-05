package com.example.weatherapp.weather.data.imd

/**
 * IMD district warnings require an API key in the live endpoint.
 * Keep this disabled until a working key is supplied.
 */
data class ImdAlertsConfig(
    val apiKey: String = "",
    val enabled: Boolean = false
) {
    val canFetch: Boolean
        get() = enabled && apiKey.isNotBlank()
}
