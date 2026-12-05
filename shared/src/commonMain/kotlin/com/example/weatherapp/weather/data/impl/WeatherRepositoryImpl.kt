package com.example.weatherapp.weather.data.impl

import com.example.weatherapp.weather.data.fetcher.ImdAlertsFetcher
import com.example.weatherapp.weather.data.fetcher.WeatherApiFetcher
import com.example.weatherapp.weather.data.model.WeatherReport
import com.example.weatherapp.weather.data.repository.WeatherRepository
import com.example.weatherapp.weather.domain.imd.ImdDistrictMatcher
import com.example.weatherapp.weather.domain.imd.ImdWarningMapper
import com.example.weatherapp.weather.domain.model.LocationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.flowOn

class WeatherRepositoryImpl(
    private val weatherApiFetcher: WeatherApiFetcher,
    private val imdAlertsFetcher: ImdAlertsFetcher,
    private val districtMatcher: ImdDistrictMatcher,
    private val warningMapper: ImdWarningMapper
) : WeatherRepository {

    override suspend fun getWeather(locationContext: LocationContext): Flow<WeatherReport> {
        return weatherApiFetcher.getWeather(locationContext.latitude, locationContext.longitude)
            .map { weatherResponse ->
                val imdAlert = resolveImdAlert(locationContext)
                WeatherReport(
                    weather = weatherResponse,
                    imdAlert = imdAlert
                )
            }
            .flowOn(Dispatchers.IO)
    }

    private suspend fun resolveImdAlert(locationContext: LocationContext) =
        if (!districtMatcher.isIndia(locationContext)) {
            null
        } else {
            runCatching {
                val record = districtMatcher.match(
                    locationContext = locationContext,
                    records = imdAlertsFetcher.getDistrictWarnings()
                )
                record?.let(warningMapper::toAlertSummary)
            }.getOrNull()
        }
}
