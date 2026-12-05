package com.example.weatherapp.wather.presentation

import com.example.weatherapp.base.BaseViewModel
import com.example.weatherapp.weather.domain.model.LocationContext
import com.example.weatherapp.weather.presentation.WeatherViewModel

class AndroidWeatherViewModel(
    private val sharedWeatherViewModel: WeatherViewModel
) : BaseViewModel(sharedWeatherViewModel) {

    val weatherStateFlow = sharedWeatherViewModel.weatherStateFlow

    fun getWeather(locationContext: LocationContext) {
        sharedWeatherViewModel.getWeather(locationContext)
    }
}
