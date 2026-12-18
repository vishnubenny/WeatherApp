package com.example.weatherapp.weather.data.backend

import com.example.weatherapp.weather.data.model.WeatherResponse

interface WeatherBackend {
    /**
     * Fetches the primary weather report from Open-Meteo for the provided coordinates.
     * Returns the exact structure as defined by the Open-Meteo API.
     */
    suspend fun getWeatherRaw(
        latitude: Double,
        longitude: Double
    ): WeatherResponse
}
