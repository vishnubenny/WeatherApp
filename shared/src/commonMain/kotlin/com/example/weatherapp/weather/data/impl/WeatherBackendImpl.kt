package com.example.weatherapp.weather.data.impl

import com.example.weatherapp.weather.data.backend.WeatherBackend
import com.example.weatherapp.weather.data.model.WeatherResponse
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.parameter

class WeatherBackendImpl(
    private val client: HttpClient
) : WeatherBackend {

    override suspend fun getWeatherRaw(
        latitude: Double,
        longitude: Double
    ): WeatherResponse {
        return client.get("https://api.open-meteo.com/v1/forecast") {
            parameter("latitude", latitude)
            parameter("longitude", longitude)
            parameter("current_weather", true)
            parameter("timezone", "auto")
        }.body()
    }
}
