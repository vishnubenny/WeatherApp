package com.example.weatherapp.weather.domain.imd

import com.example.weatherapp.weather.data.model.ImdDistrictWarningRecord
import com.example.weatherapp.weather.domain.model.LocationContext

class ImdDistrictMatcher {

    fun match(
        locationContext: LocationContext,
        records: List<ImdDistrictWarningRecord>
    ): ImdDistrictWarningRecord? {
        val district = locationContext.district.normalize() ?: return null
        if (records.isEmpty()) return null

        val exactMatches = records.filter { it.district.normalize() == district }
        if (exactMatches.size == 1) return exactMatches.first()

        val state = locationContext.state.normalize()
        val stateMatches = if (state != null) {
            exactMatches.filter { it.state.normalize() == state }
        } else {
            emptyList()
        }

        return when {
            stateMatches.size == 1 -> stateMatches.first()
            exactMatches.size == 1 -> exactMatches.first()
            else -> null
        }
    }

    fun isIndia(locationContext: LocationContext): Boolean =
        locationContext.country.normalize() in setOf("india", "bharat", "in")

    private fun String?.normalize(): String? = this
        ?.trim()
        ?.lowercase()
        ?.replace(Regex("[^a-z0-9 ]"), " ")
        ?.replace(Regex("\\s+"), " ")
        ?.takeIf { it.isNotBlank() }
}
