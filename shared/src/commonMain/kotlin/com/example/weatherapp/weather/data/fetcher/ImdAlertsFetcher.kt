package com.example.weatherapp.weather.data.fetcher

import com.example.weatherapp.weather.data.backend.ImdAlertsBackend
import com.example.weatherapp.weather.data.model.ImdDistrictWarningRecord

class ImdAlertsFetcher(
    private val backend: ImdAlertsBackend
) {
    suspend fun getDistrictWarnings(): List<ImdDistrictWarningRecord> = backend.getDistrictWarnings()
}
