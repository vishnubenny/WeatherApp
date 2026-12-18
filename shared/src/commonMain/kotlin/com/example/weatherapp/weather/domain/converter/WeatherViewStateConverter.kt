package com.example.weatherapp.weather.domain.converter

import com.example.weatherapp.base.ResponseState
import com.example.weatherapp.base.flow.Converter
import com.example.weatherapp.weather.data.model.WeatherReport
import com.example.weatherapp.weather.domain.model.WeatherViewState

class WeatherViewStateConverter : Converter<WeatherReport, ResponseState<WeatherViewState>> {

    override fun apply(input: WeatherReport): ResponseState<WeatherViewState> =
        getWeatherViewState(input)

    private fun getWeatherViewState(weatherReport: WeatherReport):
        ResponseState<WeatherViewState> = ResponseState.Success(convert(weatherReport))

    private fun convert(report: WeatherReport): WeatherViewState {
        val response = report.weather
        val alert = report.imdAlert
        val weather = response.currentWeather
        val units = response.currentWeatherUnits
        val weatherCode = weather?.weatherCode ?: -1
        val latitude = response.latitude
        val longitude = response.longitude
        val condition = weatherCode.toCondition()

        return WeatherViewState(
            temperature = weather?.temperature.formatNumber(),
            temperatureUnit = units?.temperature ?: "°C",
            windSpeed = weather?.windSpeed.formatNumber(),
            windSpeedUnit = units?.windSpeed ?: "km/h",
            windDirection = weather?.windDirection?.toString() ?: "--",
            windDirectionUnit = units?.windDirection ?: "°",
            windDirectionLabel = weather?.windDirection.toCompassDirection(),
            weatherCode = weather?.weatherCode?.toString() ?: "--",
            time = weather?.time ?: "--",
            observationTimeLabel = weather?.time.toObservationLabel(),
            updateSummaryLabel = weather?.time.toUpdateSummaryLabel(),
            sampleIntervalLabel = weather?.interval.toSampleIntervalLabel(),
            isDay = weather?.isDay == 1,
            dayPeriodLabel = if (weather?.isDay == 1) "Day" else "Night",
            conditionCode = weatherCode,
            conditionTitle = condition.title,
            conditionDescription = condition.description,
            conditionSymbol = condition.symbol,
            location = listOfNotNull(response.timezone, response.timezoneAbbreviation)
                .distinct()
                .joinToString(" ")
                .ifBlank { "Current location" },
            coordinatesLabel = latitude.formatCoordinate("N", "S") + ", " +
                longitude.formatCoordinate("E", "W"),
            elevation = response.elevation.formatNumber(),
            elevationUnit = "m",
            timezone = response.timezone ?: "--",
            hasOfficialAlert = alert?.isActionable == true,
            officialAlertTitle = alert?.headline,
            officialAlertSeverity = alert?.severity,
            officialAlertSummary = alert?.summary,
            officialAlertSourceLabel = alert?.sourceLabel,
            officialAlertColorCode = alert?.severityColorCode,
            officialAlertDayLabels = alert?.dayLabels ?: emptyList(),
            officialAlertIssuedAt = alert?.issuedAtLabel
        )
    }

    private data class WeatherCondition(
        val title: String,
        val description: String,
        val symbol: String
    )

    private fun Int.toCondition(): WeatherCondition = when (this) {
        0 -> WeatherCondition("Clear sky", "Bright and settled conditions", "☀")
        1 -> WeatherCondition("Mainly clear", "Mostly open sky with a few clouds", "🌤")
        2 -> WeatherCondition("Partly cloudy", "A mix of sun and cloud cover", "⛅")
        3 -> WeatherCondition("Overcast", "Cloud cover is dominating the sky", "☁")
        45, 48 -> WeatherCondition("Fog", "Low visibility from fog or mist", "🌫")
        51, 53, 55 -> WeatherCondition("Drizzle", "Light rainfall in the area", "🌦")
        56, 57 -> WeatherCondition("Freezing drizzle", "Icy drizzle may make surfaces slick", "🌧")
        61, 63, 65 -> WeatherCondition("Rain", "Rain is moving through your area", "🌧")
        66, 67 -> WeatherCondition("Freezing rain", "Rain may freeze on exposed surfaces", "🌧")
        71, 73, 75 -> WeatherCondition("Snow", "Snowfall is currently reported", "❄")
        77 -> WeatherCondition("Snow grains", "Fine granular snow is falling", "❄")
        80, 81, 82 -> WeatherCondition("Rain showers", "Intermittent showers nearby", "🌦")
        85, 86 -> WeatherCondition("Snow showers", "Intermittent snow showers nearby", "🌨")
        95 -> WeatherCondition("Thunderstorm", "Storm activity is currently reported", "⛈")
        96, 99 -> WeatherCondition("Thunderstorm with hail", "Storms may include hail", "⛈")
        else -> WeatherCondition("Weather update", "Current conditions from Open-Meteo", "◐")
    }

    private fun Double?.formatNumber(): String {
        if (this == null) return "--"
        val rounded = kotlin.math.round(this * 10.0) / 10.0
        return if (rounded % 1.0 == 0.0) {
            rounded.toInt().toString()
        } else {
            rounded.toString()
        }
    }

    private fun Double?.formatCoordinate(positive: String, negative: String): String {
        if (this == null) return "--"
        val direction = if (this >= 0) positive else negative
        val rounded = kotlin.math.round(kotlin.math.abs(this) * 100.0) / 100.0
        return "${rounded.formatNumber()}°$direction"
    }

    private fun Int?.toCompassDirection(): String {
        if (this == null) return "--"
        val directions = listOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
        val index = kotlin.math.round(((this % 360) / 45.0)).toInt() % directions.size
        return directions[index]
    }

    private fun String?.toObservationLabel(): String {
        if (this.isNullOrBlank()) return "--"
        val parts = split("T")
        if (parts.size != 2) return this
        return "${parts[1]} · ${parts[0]}"
    }

    private fun String?.toUpdateSummaryLabel(): String {
        if (this.isNullOrBlank()) return "Latest sample unavailable"
        val parts = split("T")
        val time = if (parts.size == 2) parts[1] else this
        return "Updated $time"
    }

    private fun Int?.toSampleIntervalLabel(): String {
        if (this == null || this <= 0) return "Latest model sample"
        val minutes = this / 60
        return if (minutes > 0) {
            "$minutes-min weather sample"
        } else {
            "$this-sec weather sample"
        }
    }
}
