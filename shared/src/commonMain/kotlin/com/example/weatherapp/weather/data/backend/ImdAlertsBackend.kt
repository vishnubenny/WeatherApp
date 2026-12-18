package com.example.weatherapp.weather.data.backend

import com.example.weatherapp.weather.data.model.ImdDistrictWarningRecord

interface ImdAlertsBackend {
    suspend fun getDistrictWarnings(): List<ImdDistrictWarningRecord>
}
