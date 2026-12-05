package com.example.weatherapp.weather.data.model

data class ImdAlertSummary(
    val headline: String,
    val severity: String,
    val severityColorCode: Int,
    val summary: String,
    val sourceLabel: String,
    val dayLabels: List<String>,
    val issuedAtLabel: String? = null,
    val isActionable: Boolean
)
