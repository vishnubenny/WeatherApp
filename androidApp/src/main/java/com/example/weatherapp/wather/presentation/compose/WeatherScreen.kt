package com.example.weatherapp.wather.presentation.compose

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.weatherapp.base.ResponseState
import com.example.weatherapp.wather.presentation.AndroidWeatherViewModel
import com.example.weatherapp.weather.domain.model.WeatherViewState
import org.koin.androidx.compose.koinViewModel

@Composable
fun WeatherScreen(
    viewModel: AndroidWeatherViewModel = koinViewModel()
) {
    val context = LocalContext.current
    val state by viewModel.weatherStateFlow.collectAsState()
    var locationError by remember { mutableStateOf<String?>(null) }

    fun loadWeatherForCurrentLocation() {
        locationError = null
        context.getCurrentLocation(
            onLocation = { location ->
                viewModel.getWeather(
                    lat = location.latitude,
                    lon = location.longitude
                )
            },
            onError = { message ->
                locationError = message
            }
        )
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val hasLocationPermission =
            permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true

        if (hasLocationPermission) {
            loadWeatherForCurrentLocation()
        } else {
            locationError = "Location permission is required to show weather for your area."
        }
    }

    LaunchedEffect(Unit) {
        if (context.hasLocationPermission()) {
            loadWeatherForCurrentLocation()
        } else {
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        if (locationError != null) {
            ErrorView(locationError ?: "Unable to get current location.")
        } else {
            when (state) {
                is ResponseState.Loading -> LoadingView()
                is ResponseState.Success -> WeatherContent((state as ResponseState.Success).data)
                is ResponseState.Error -> ErrorView(
                    (state as ResponseState.Error).message ?: "Unknown error"
                )
            }
        }
    }
}

@Composable
fun LoadingView() {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        CircularProgressIndicator()
    }
}

@Composable
fun ErrorView(message: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text = "Error: $message", color = MaterialTheme.colorScheme.error)
    }
}

@Composable
fun WeatherContent(viewState: WeatherViewState) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Weather Info", style = MaterialTheme.typography.headlineSmall)

        Text("Location: ${viewState.location}")
        Text("Temperature: ${viewState.temperature} ${viewState.temperatureUnit}")
        Text("Wind Speed: ${viewState.windSpeed} ${viewState.windSpeedUnit}")
    }
}

private fun Context.hasLocationPermission(): Boolean =
    ContextCompat.checkSelfPermission(
        this,
        Manifest.permission.ACCESS_FINE_LOCATION
    ) == PackageManager.PERMISSION_GRANTED ||
        ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

private fun Context.hasFineLocationPermission(): Boolean =
    ContextCompat.checkSelfPermission(
        this,
        Manifest.permission.ACCESS_FINE_LOCATION
    ) == PackageManager.PERMISSION_GRANTED

@SuppressLint("MissingPermission")
private fun Context.getCurrentLocation(
    onLocation: (Location) -> Unit,
    onError: (String) -> Unit
) {
    if (!hasLocationPermission()) {
        onError("Location permission is required to show weather for your area.")
        return
    }

    val locationManager = getSystemService(Context.LOCATION_SERVICE) as LocationManager
    val requestedProviders = if (hasFineLocationPermission()) {
        listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
    } else {
        listOf(LocationManager.NETWORK_PROVIDER)
    }
    val providers = requestedProviders
        .filter { provider -> locationManager.isProviderEnabled(provider) }

    if (providers.isEmpty()) {
        onError("Turn on location services to show weather for your area.")
        return
    }

    val lastKnownLocation = providers
        .mapNotNull { provider -> locationManager.getLastKnownLocation(provider) }
        .maxByOrNull { location -> location.time }

    if (lastKnownLocation != null) {
        onLocation(lastKnownLocation)
        return
    }

    val listener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            locationManager.removeUpdates(this)
            onLocation(location)
        }

        override fun onProviderDisabled(provider: String) = Unit
        override fun onProviderEnabled(provider: String) = Unit
        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
    }

    providers.forEach { provider ->
        locationManager.requestLocationUpdates(
            provider,
            0L,
            0f,
            listener,
            Looper.getMainLooper()
        )
    }
}

@Preview(showBackground = true)
@Composable
fun WeatherScreenPreview() {
    val dummyState = ResponseState.Success(
        WeatherViewState(
            temperature = "27.5",
            temperatureUnit = "°C",
            windSpeed = "15.2",
            windSpeedUnit = "km/h",
            windDirection = "180",
            windDirectionUnit = "°",
            weatherCode = "2",
            isDay = true,
            time = "2025-06-12T14:00",
            conditionCode = 0,
            location = ""
        )
    )

    MaterialTheme {
        Surface {
            WeatherContent(dummyState.data)
        }
    }
}
