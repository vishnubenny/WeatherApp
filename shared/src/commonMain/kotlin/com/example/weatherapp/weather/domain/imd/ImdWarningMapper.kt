package com.example.weatherapp.weather.domain.imd

import com.example.weatherapp.weather.data.model.ImdAlertSummary
import com.example.weatherapp.weather.data.model.ImdDistrictWarningRecord

class ImdWarningMapper {

    fun toAlertSummary(record: ImdDistrictWarningRecord): ImdAlertSummary? {
        val dayAlerts = buildList {
            addDayAlert(dayIndex = 1, codes = record.day1Codes, color = record.day1Color)
            addDayAlert(dayIndex = 2, codes = record.day2Codes, color = record.day2Color)
            addDayAlert(dayIndex = 3, codes = record.day3Codes, color = record.day3Color)
            addDayAlert(dayIndex = 4, codes = record.day4Codes, color = record.day4Color)
            addDayAlert(dayIndex = 5, codes = record.day5Codes, color = record.day5Color)
        }

        val actionable = dayAlerts.filter { it.colorCode >= 2 }
        if (actionable.isEmpty()) return null

        val primary = actionable.maxWithOrNull(
            compareBy<DayAlert> { it.colorCode }.thenByDescending { 6 - it.dayIndex }
        ) ?: return null

        return ImdAlertSummary(
            headline = primary.title,
            severity = primary.severityLabel,
            severityColorCode = primary.colorCode,
            summary = primary.summary,
            sourceLabel = "Official warning from IMD",
            dayLabels = actionable.map { "Day ${it.dayIndex}: ${it.title}" },
            issuedAtLabel = record.issuedLabel(),
            isActionable = true
        )
    }

    private fun MutableList<DayAlert>.addDayAlert(
        dayIndex: Int,
        codes: String?,
        color: Int?
    ) {
        val colorCode = color ?: return
        if (colorCode <= 1) return

        val parsedCodes = codes.orEmpty()
            .split(",", "/", " ")
            .mapNotNull { token -> token.trim().toIntOrNull() }

        val titles = parsedCodes.map { code -> warningLabel(code) }.distinct()
        val title = titles.firstOrNull() ?: genericTitle(colorCode)
        val extra = titles.drop(1)
        val summary = if (extra.isEmpty()) {
            title
        } else {
            "$title and ${extra.joinToString()}"
        }

        add(
            DayAlert(
                dayIndex = dayIndex,
                title = title,
                summary = summary,
                colorCode = colorCode,
                severityLabel = severityLabel(colorCode)
            )
        )
    }

    private fun warningLabel(code: Int): String = when (code) {
        2 -> "Light rain"
        4 -> "Thunderstorms"
        7 -> "Moderate rain"
        9 -> "Thunderstorm alert"
        12 -> "Heavy rain"
        14 -> "Severe thunderstorms"
        15 -> "Very severe thunderstorms"
        16 -> "Weather warning"
        17, 31 -> "Thunderstorms with hail"
        32 -> "Severe dust storm"
        33 -> "High lightning risk"
        else -> "Official weather warning"
    }

    private fun genericTitle(colorCode: Int): String = when (colorCode) {
        2 -> "Watch"
        3 -> "Alert"
        4 -> "Warning"
        else -> "Weather warning"
    }

    private fun severityLabel(colorCode: Int): String = when (colorCode) {
        2 -> "Watch"
        3 -> "Alert"
        4 -> "Warning"
        else -> "Notice"
    }

    private fun ImdDistrictWarningRecord.issuedLabel(): String? {
        val date = issuedDate?.takeIf { it.isNotBlank() }
        val time = issuedUtc?.takeIf { it.isNotBlank() }
        return listOfNotNull(time, date).joinToString(" · ").ifBlank { null }
    }

    private data class DayAlert(
        val dayIndex: Int,
        val title: String,
        val summary: String,
        val colorCode: Int,
        val severityLabel: String
    )
}
