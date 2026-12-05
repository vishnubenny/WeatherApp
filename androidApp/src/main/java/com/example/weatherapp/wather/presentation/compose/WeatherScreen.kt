package com.example.weatherapp.wather.presentation.compose

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.Looper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.weatherapp.base.ResponseState
import com.example.weatherapp.wather.presentation.AndroidWeatherViewModel
import com.example.weatherapp.weather.domain.model.LocationContext
import com.example.weatherapp.weather.domain.model.WeatherViewState
import java.util.Locale
import kotlin.coroutines.resume
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WeatherScreen(
    viewModel: AndroidWeatherViewModel = koinViewModel()
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state by viewModel.weatherStateFlow.collectAsState()
    var locationError by remember { mutableStateOf<String?>(null) }
    var deviceLocationName by remember { mutableStateOf<String?>(null) }
    var isRefreshing by remember { mutableStateOf(false) }

    fun loadWeatherForCurrentLocation(fromRefresh: Boolean = false) {
        if (fromRefresh) {
            isRefreshing = true
        }
        locationError = null
        context.getCurrentLocation(
            onLocation = { location ->
                scope.launch {
                    val locationContext = context.resolveLocationContext(location)
                    deviceLocationName = locationContext.displayName
                    viewModel.getWeather(locationContext)
                }
            },
            onError = { message ->
                isRefreshing = false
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
            isRefreshing = false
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

    LaunchedEffect(state) {
        if (state !is ResponseState.Loading) {
            isRefreshing = false
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = {
                if (context.hasLocationPermission()) {
                    loadWeatherForCurrentLocation(fromRefresh = true)
                } else {
                    isRefreshing = true
                    locationPermissionLauncher.launch(
                        arrayOf(
                            Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION
                        )
                    )
                }
            }
        ) {
            if (locationError != null) {
                ErrorView(locationError ?: "Unable to get current location.")
            } else {
                when (state) {
                    is ResponseState.Loading -> LoadingView()
                    is ResponseState.Success -> WeatherContent(
                        viewState = (state as ResponseState.Success).data,
                        deviceLocationName = deviceLocationName
                    )
                    is ResponseState.Error -> ErrorView(
                        (state as ResponseState.Error).message ?: "Unknown error"
                    )
                }
            }
        }
    }
}

@Composable
fun LoadingView() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .weatherBackground(isDay = true),
        contentAlignment = Alignment.Center
    ) {
        CircularProgressIndicator(color = Color.White)
    }
}

@Composable
fun ErrorView(message: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .weatherBackground(isDay = false)
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.92f)),
            shape = RoundedCornerShape(8.dp)
        ) {
            Text(
                modifier = Modifier.padding(20.dp),
                text = message,
                color = Color(0xFF9A3412),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
fun WeatherContent(
    viewState: WeatherViewState,
    deviceLocationName: String? = null
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .weatherBackground(viewState.isDay)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = "Current weather",
            color = Color.White.copy(alpha = 0.88f),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )

        Text(
            text = deviceLocationName ?: "Finding your area",
            color = Color.White,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(8.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.94f)),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        modifier = Modifier.size(68.dp),
                        text = viewState.conditionSymbol,
                        fontSize = 48.sp
                    )
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = viewState.conditionTitle,
                            color = Color(0xFF172033),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = viewState.conditionDescription,
                            color = Color(0xFF506070),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    WeatherPill(viewState.updateSummaryLabel)
                    WeatherPill(viewState.sampleIntervalLabel)
                }

                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = viewState.temperature,
                        color = Color(0xFF111827),
                        fontSize = 72.sp,
                        lineHeight = 72.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        modifier = Modifier.padding(bottom = 10.dp),
                        text = viewState.temperatureUnit,
                        color = Color(0xFF314256),
                        fontSize = 24.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MetricCard(
                modifier = Modifier.weight(1f),
                label = "Wind",
                value = "${viewState.windSpeed} ${viewState.windSpeedUnit}",
                footer = "${viewState.windDirectionLabel} · ${viewState.windDirection}${viewState.windDirectionUnit}"
            )
            MetricCard(
                modifier = Modifier.weight(1f),
                label = "Light",
                value = viewState.dayPeriodLabel,
                footer = "Code ${viewState.weatherCode}"
            )
        }

        if (viewState.hasOfficialAlert) {
            OfficialAlertCard(viewState)
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MetricCard(
                modifier = Modifier.weight(1f),
                label = "Elevation",
                value = "${viewState.elevation} ${viewState.elevationUnit}",
                footer = "Above sea level"
            )
            MetricCard(
                modifier = Modifier.weight(1f),
                label = "Condition",
                value = viewState.conditionTitle,
                footer = viewState.dayPeriodLabel
            )
        }
    }
}

@Composable
private fun OfficialAlertCard(viewState: WeatherViewState) {
    val alertColor = when (viewState.officialAlertColorCode) {
        4 -> Color(0xFFB91C1C)
        3 -> Color(0xFFC2410C)
        else -> Color(0xFFB45309)
    }
    val surfaceColor = when (viewState.officialAlertColorCode) {
        4 -> Color(0xFFFEE2E2)
        3 -> Color(0xFFFFEDD5)
        else -> Color(0xFFFEF3C7)
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        colors = CardDefaults.cardColors(containerColor = surfaceColor)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = viewState.officialAlertSeverity ?: "Official warning",
                color = alertColor,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = viewState.officialAlertTitle ?: "Official weather warning",
                color = Color(0xFF172033),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            viewState.officialAlertSummary?.let { summary ->
                Text(
                    text = summary,
                    color = Color(0xFF4B5563),
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                viewState.officialAlertDayLabels.forEach { dayLabel ->
                    AlertDayChip(dayLabel)
                }
            }
            viewState.officialAlertSourceLabel?.let { sourceLabel ->
                WeatherDetailRow(label = "Source", value = sourceLabel)
            }
            viewState.officialAlertIssuedAt?.let { issuedAt ->
                WeatherDetailRow(label = "Issued", value = issuedAt)
            }
        }
    }
}

@Composable
private fun WeatherPill(text: String) {
    Box(
        modifier = Modifier
            .background(
                color = Color(0xFFEFF6F8),
                shape = RoundedCornerShape(8.dp)
            )
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Text(
            text = text,
            color = Color(0xFF244554),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun AlertDayChip(text: String) {
    Box(
        modifier = Modifier
            .background(
                color = Color.White.copy(alpha = 0.72f),
                shape = RoundedCornerShape(8.dp)
            )
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Text(
            text = text,
            color = Color(0xFF7C2D12),
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun WeatherDetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = Color(0xFF64748B),
            style = MaterialTheme.typography.bodyMedium
        )
        Text(
            text = value,
            color = Color(0xFF1F2937),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun MetricCard(
    modifier: Modifier = Modifier,
    label: String,
    value: String,
    footer: String
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.9f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = label,
                color = Color(0xFF64748B),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = value,
                color = Color(0xFF172033),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = footer,
                color = Color(0xFF506070),
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

private suspend fun Context.resolveLocationContext(location: Location): LocationContext {
    val geocoder = Geocoder(this, Locale.getDefault())

    val address = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            kotlinx.coroutines.suspendCancellableCoroutine { continuation ->
                geocoder.getFromLocation(
                    location.latitude,
                    location.longitude,
                    1
                ) { addresses ->
                    continuation.resume(addresses.firstOrNull())
                }
            }
        } else {
            @Suppress("DEPRECATION")
            geocoder.getFromLocation(location.latitude, location.longitude, 1)
                ?.firstOrNull()
        }
    }.getOrNull()

    return LocationContext(
        latitude = location.latitude,
        longitude = location.longitude,
        district = address?.subAdminArea ?: address?.locality,
        state = address?.adminArea,
        country = address?.countryName,
        displayName = address?.toDisplayName()
    )
}

private fun android.location.Address.toDisplayName(): String? =
    listOfNotNull(
        subLocality,
        locality,
        adminArea,
        countryName
    )
        .distinct()
        .joinToString(", ")
        .ifBlank { null }

private fun Modifier.weatherBackground(isDay: Boolean): Modifier {
    val colors = if (isDay) {
        listOf(Color(0xFF2B8C9F), Color(0xFFF2B84B), Color(0xFFF7F4EA))
    } else {
        listOf(Color(0xFF1F2544), Color(0xFF5B3D73), Color(0xFF0F172A))
    }
    return background(Brush.verticalGradient(colors))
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
            windDirectionLabel = "S",
            weatherCode = "2",
            observationTimeLabel = "14:00 · 2025-06-12",
            updateSummaryLabel = "Updated 14:00",
            sampleIntervalLabel = "15-min weather sample",
            isDay = true,
            dayPeriodLabel = "Day",
            time = "2025-06-12T14:00",
            conditionCode = 0,
            conditionTitle = "Partly cloudy",
            conditionDescription = "A mix of sun and cloud cover",
            conditionSymbol = "⛅",
            location = "Asia/Kolkata IST",
            coordinatesLabel = "12.97°N, 77.59°E",
            elevation = "920",
            elevationUnit = "m",
            timezone = "Asia/Kolkata",
            hasOfficialAlert = true,
            officialAlertTitle = "Heavy rain",
            officialAlertSeverity = "Alert",
            officialAlertSummary = "Heavy rain and thunderstorms may affect the district.",
            officialAlertSourceLabel = "Official warning from IMD",
            officialAlertColorCode = 3,
            officialAlertDayLabels = listOf("Day 1: Heavy rain", "Day 2: Thunderstorms"),
            officialAlertIssuedAt = "0830 · 2025-06-12"
        )
    )

    MaterialTheme {
        Surface {
            WeatherContent(
                viewState = dummyState.data,
                deviceLocationName = "Indiranagar, Bengaluru, India"
            )
        }
    }
}
