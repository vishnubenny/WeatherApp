package com.example.weatherapp.weather.data.repository

import com.example.weatherapp.weather.data.model.WeatherReport
import com.example.weatherapp.weather.domain.model.LocationContext
import kotlinx.coroutines.flow.Flow

interface WeatherRepository {
    suspend fun getWeather(locationContext: LocationContext): Flow<WeatherReport>
}
