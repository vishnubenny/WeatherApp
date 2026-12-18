# 05 — Android Presentation

Back to [main README](../../README.md) · Previous: [04 — Domain Layer](04-domain-layer.md)

Everything Android-specific lives in `androidApp/src/main/java/com/example/weatherapp/`. The
screen is a single Compose function, `WeatherScreen`, which owns permission requests, location
acquisition, and rendering all UI states.

> Note: the package segment is `wather` (not `weather`) — this is a pre-existing typo in the
> codebase, kept as-is for compatibility. Don't "fix" it without a deliberate, repo-wide rename.

## `AndroidWeatherViewModel`

`androidApp/.../wather/presentation/AndroidWeatherViewModel.kt`:

```kotlin
class AndroidWeatherViewModel(
    private val sharedWeatherViewModel: WeatherViewModel   // the single shared Koin instance
) : BaseViewModel(sharedWeatherViewModel) {                // BaseViewModel.init re-parents the scope — see 02
    val weatherStateFlow = sharedWeatherViewModel.weatherStateFlow
    fun getWeather(locationContext: LocationContext) = sharedWeatherViewModel.getWeather(locationContext)
}
```

It is a near-transparent passthrough: Compose never talks to the shared `WeatherViewModel`
directly, it always goes through this Android `ViewModel` so standard Android lifecycle/Koin
`viewModel {}` integration (`koinViewModel()` in Compose, survives configuration changes) applies.

## `WeatherScreen` flow

```mermaid
flowchart TD
    Launch(["WeatherScreen() composed<br/>viewModel = koinViewModel()"]) --> HasPerm{"context.hasLocationPermission()?<br/>(ACCESS_FINE_LOCATION or ACCESS_COARSE_LOCATION)"}

    HasPerm -->|yes, LaunchedEffect(Unit)| LoadNow["loadWeatherForCurrentLocation()"]
    HasPerm -->|no| RequestPerm["locationPermissionLauncher.launch(<br/>[FINE, COARSE])"]
    RequestPerm -->|granted either| LoadNow
    RequestPerm -->|denied both| ShowPermError["locationError = permission message<br/>-> ErrorView"]

    LoadNow --> GetLoc["context.getCurrentLocation(onLocation, onError)"]
    GetLoc --> HasProvider{"any of GPS_PROVIDER/NETWORK_PROVIDER enabled?"}
    HasProvider -->|no| LocDisabledErr["onError('Turn on location services...')"]
    HasProvider -->|yes| LastKnown{"a provider has a lastKnownLocation?"}
    LastKnown -->|yes, newest by time| UseLocation["onLocation(location)"]
    LastKnown -->|no| RequestUpdates["locationManager.requestLocationUpdates(...)<br/>one-shot LocationListener, removes itself after first fix"]
    RequestUpdates --> UseLocation

    UseLocation --> Geocode["context.resolveLocationContext(location)<br/>Geocoder (async on API 33+, sync below)"]
    Geocode --> BuildCtx["LocationContext(lat, lon,<br/>district = subAdminArea ?: locality,<br/>state = adminArea, country = countryName,<br/>displayName = subLocality,locality,adminArea,countryName joined)"]
    BuildCtx --> CallVM["viewModel.getWeather(locationContext)"]
    CallVM --> Collect["state = viewModel.weatherStateFlow.collectAsState()"]

    Collect --> Render{"locationError != null?"}
    Render -->|yes| ErrorView1["ErrorView(locationError)"]
    Render -->|no, switch on ResponseState| StateSwitch{"state"}
    StateSwitch -->|Loading| LoadingView
    StateSwitch -->|Success| WeatherContent["WeatherContent(viewState, deviceLocationName)"]
    StateSwitch -->|Error| ErrorView2["ErrorView(message)"]
```

### Pull-to-refresh

`WeatherScreen` wraps content in a `PullToRefreshBox`. Pulling to refresh re-checks permission
(re-requesting if needed) and calls `loadWeatherForCurrentLocation(fromRefresh = true)`, which sets
`isRefreshing = true`; a `LaunchedEffect(state)` clears `isRefreshing` as soon as the collected
state stops being `ResponseState.Loading`.

### UI composition pieces (all in `WeatherScreen.kt`)

| Composable | Purpose |
|---|---|
| `LoadingView()` | Centered spinner shown while `ResponseState.Loading` and no location error. |
| `ErrorView(message)` | Centered error message/icon, for both location errors and `ResponseState.Error`. |
| `WeatherContent(viewState, deviceLocationName)` | Main success layout: temperature, condition, metric cards (wind/elevation/etc. via `MetricCard`), location/coordinates. |
| `OfficialAlertCard(viewState)` | Rendered only when `viewState.hasOfficialAlert`; shows IMD headline/severity/summary/day chips (`AlertDayChip`). |
| `MetricCard`, `WeatherPill`, `WeatherDetailRow` | Small reusable building blocks for the metrics grid. |
| `Modifier.weatherBackground(isDay)` | Day/night vertical gradient background. |

### Location helpers (bottom of `WeatherScreen.kt`)

| Function | Responsibility |
|---|---|
| `Context.hasLocationPermission()` / `.hasFineLocationPermission()` | `ContextCompat.checkSelfPermission` checks for `ACCESS_FINE_LOCATION`/`ACCESS_COARSE_LOCATION`. |
| `Context.getCurrentLocation(onLocation, onError)` | Picks enabled providers (`GPS_PROVIDER` only if fine permission granted, else `NETWORK_PROVIDER` only), tries `getLastKnownLocation` first (newest by timestamp), else registers a one-shot `LocationListener` via `requestLocationUpdates(provider, 0L, 0f, listener, Looper.getMainLooper())` that removes itself after the first fix. |
| `Context.resolveLocationContext(location): LocationContext` | Reverse-geocodes via `Geocoder` (suspend-wrapped async API on Android 13+/`TIRAMISU`, blocking call below that) and builds the shared `LocationContext`. |
| `Address.toDisplayName()` | Joins `subLocality, locality, adminArea, countryName` (distinct, blank-safe) for the header label. |

### Manifest requirement

`androidApp/src/main/AndroidManifest.xml` declares `ACCESS_FINE_LOCATION` and
`ACCESS_COARSE_LOCATION` permissions — required for the permission launcher above to have anything
to request.

Continue to [06 — iOS Presentation](06-presentation-ios.md).
