package com.example.weatherapp.weather.domain.model

data class WeatherViewState(
    val temperature: String,
    val temperatureUnit: String,
    val windSpeed: String,
    val windSpeedUnit: String,
    val windDirection: String,
    val windDirectionUnit: String,
    val windDirectionLabel: String,
    val weatherCode: String,
    val time: String,
    val observationTimeLabel: String,
    val updateSummaryLabel: String,
    val sampleIntervalLabel: String,
    val isDay: Boolean,
    val dayPeriodLabel: String,
    val conditionCode: Int,
    val conditionTitle: String,
    val conditionDescription: String,
    val conditionSymbol: String,
    val location: String,
    val coordinatesLabel: String,
    val elevation: String,
    val elevationUnit: String,
    val timezone: String
)
