package com.example.weatherapp.weather.presentation.di

import com.example.weatherapp.weather.data.backend.ImdAlertsBackend
import com.example.weatherapp.weather.data.backend.WeatherBackend
import com.example.weatherapp.weather.data.fetcher.ImdAlertsFetcher
import com.example.weatherapp.weather.data.fetcher.WeatherApiFetcher
import com.example.weatherapp.weather.data.imd.ImdAlertsConfig
import com.example.weatherapp.weather.data.impl.ImdAlertsBackendImpl
import com.example.weatherapp.weather.data.impl.WeatherBackendImpl
import com.example.weatherapp.weather.data.impl.WeatherRepositoryImpl
import com.example.weatherapp.weather.data.repository.WeatherRepository
import com.example.weatherapp.weather.domain.converter.WeatherViewStateConverter
import com.example.weatherapp.weather.domain.imd.ImdDistrictMatcher
import com.example.weatherapp.weather.domain.imd.ImdWarningMapper
import com.example.weatherapp.weather.domain.usecase.WeatherUseCase
import com.example.weatherapp.weather.presentation.WeatherViewModel
import org.koin.dsl.module

val weatherModule = module {
    single<WeatherBackend> { WeatherBackendImpl(get()) }
    single { ImdAlertsConfig(apiKey = "", enabled = false) }
    single<ImdAlertsBackend> { ImdAlertsBackendImpl(get(), get()) }
    single { WeatherApiFetcher(get()) }
    single { ImdAlertsFetcher(get()) }
    single { ImdDistrictMatcher() }
    single { ImdWarningMapper() }
    single<WeatherRepository> { WeatherRepositoryImpl(get(), get(), get(), get()) }
    single { WeatherViewStateConverter() }
    single { WeatherUseCase(get(), get()) }
    single { WeatherViewModel(get(), get()) }
}
