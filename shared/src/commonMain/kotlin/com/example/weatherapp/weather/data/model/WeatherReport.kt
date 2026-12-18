package com.example.weatherapp.weather.data.model

data class WeatherReport(
    val weather: WeatherResponse,
    val imdAlert: ImdAlertSummary? = null
)
