package com.example.weatherapp.weather.presentation

import com.example.weatherapp.base.ResponseState
import com.example.weatherapp.base.viewmodel.SharedViewModel
import com.example.weatherapp.weather.domain.model.LocationContext
import com.example.weatherapp.weather.domain.model.WeatherViewState
import com.example.weatherapp.weather.domain.usecase.WeatherUseCase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class WeatherViewModel(
    private val weatherUseCase: WeatherUseCase,
    scope: CoroutineScope
) : SharedViewModel(scope) {

    private val weatherState =
        MutableStateFlow<ResponseState<WeatherViewState>>(ResponseState.Loading())
    val weatherStateFlow: StateFlow<ResponseState<WeatherViewState>> = weatherState.asStateFlow()

    fun getWeather(locationContext: LocationContext) {
        scope().launch {
            weatherUseCase.getWeather(locationContext).collect {
                weatherState.emit(it)
            }
        }
    }
}
