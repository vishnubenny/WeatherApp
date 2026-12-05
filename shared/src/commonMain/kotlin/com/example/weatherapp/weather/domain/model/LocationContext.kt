package com.example.weatherapp.weather.domain.model

data class LocationContext(
    val latitude: Double,
    val longitude: Double,
    val district: String? = null,
    val state: String? = null,
    val country: String? = null,
    val displayName: String? = null
)
