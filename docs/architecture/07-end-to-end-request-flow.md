# 07 — End-to-End Request Flow

Back to [main README](../../README.md) · Previous: [06 — iOS Presentation](06-presentation-ios.md)

A single diagram tying together everything in docs 02-06: from app launch, through location
acquisition (platform-specific), through the shared Kotlin pipeline, to rendered UI, on both
platforms.

```mermaid
sequenceDiagram
    autonumber
    participant User
    participant PlatformUI as Platform UI<br/>(WeatherScreen.kt / ContentView.swift)
    participant PlatformLoc as Platform location<br/>(LocationManager+Geocoder / CLLocationManager+CLGeocoder)
    participant PlatformVM as Platform ViewModel<br/>(AndroidWeatherViewModel / IOSWeatherViewModel)
    participant SharedVM as shared WeatherViewModel
    participant UC as WeatherUseCase
    participant Conv as WeatherViewStateConverter
    participant Repo as WeatherRepositoryImpl
    participant OM as Open-Meteo API
    participant IMD as IMD district-warning API

    User->>PlatformUI: opens app / pulls to refresh
    PlatformUI->>PlatformLoc: request permission + current location
    PlatformLoc-->>PlatformUI: CLLocation / android.location.Location
    PlatformUI->>PlatformLoc: reverse geocode (district/state/country/displayName)
    PlatformLoc-->>PlatformUI: LocationContext(lat, lon, district, state, country, displayName)

    PlatformUI->>PlatformVM: getWeather(locationContext)
    PlatformVM->>SharedVM: getWeather(locationContext)<br/>(same shared singleton instance on both platforms)
    SharedVM->>UC: weatherUseCase.getWeather(locationContext)<br/>(inside scope().launch { })

    UC->>Repo: weatherRepository.getWeather(locationContext)
    Repo->>OM: GET /v1/forecast?latitude&longitude&current_weather=true&timezone=auto
    OM-->>Repo: WeatherResponse (current_weather, units, elevation, timezone...)

    alt locationContext.country is India
        Repo->>IMD: GET /api/v1/districtwarning (only if ImdAlertsConfig.canFetch)
        IMD-->>Repo: List<ImdDistrictWarningRecord>
        Repo->>Repo: ImdDistrictMatcher.match() + ImdWarningMapper.toAlertSummary()
    else not India, or IMD disabled/failed
        Repo->>Repo: imdAlert = null (never fails the primary weather result)
    end

    Repo-->>UC: Flow<WeatherReport(weather, imdAlert)>
    UC->>Conv: mapper(WeatherViewStateConverter) on each emission
    Conv-->>UC: ResponseState.Success(WeatherViewState)
    UC->>UC: startFlow(Loading) emits Loading first;<br/>onError(GenericErrorConverter) catches exceptions
    UC-->>SharedVM: Flow<ResponseState<WeatherViewState>>
    SharedVM->>SharedVM: weatherState.emit(it) into MutableStateFlow

    SharedVM-->>PlatformVM: weatherStateFlow (StateFlow)<br/>Android: Kotlin collectAsState() directly<br/>iOS: FlowInteropKt.watchIOS bridges to @Published
    PlatformVM-->>PlatformUI: new ResponseState<WeatherViewState>
    PlatformUI->>User: renders Loading / Success (weather + optional IMD alert card) / Error
```

## Where to make a change

| You want to... | Touch these files (see linked doc for detail) |
|---|---|
| Change what data is fetched / add a new backend | `weather/data/backend`, `weather/data/impl`, `weather/data/fetcher`, wire into `WeatherRepositoryImpl` — [03](03-data-layer.md) |
| Change how raw data becomes display text/labels | `weather/domain/converter/WeatherViewStateConverter.kt` — [04](04-domain-layer.md) |
| Change IMD matching/severity rules | `weather/domain/imd/ImdDistrictMatcher.kt`, `ImdWarningMapper.kt` — [04](04-domain-layer.md) |
| Add a field to the UI state | `weather/domain/model/WeatherViewState.kt` + its converter mapping, then both `WeatherScreen.kt` (Android) and `ContentView.swift` (iOS) — [04](04-domain-layer.md), [05](05-presentation-android.md), [06](06-presentation-ios.md) |
| Change Android permission/location behavior | `androidApp/.../compose/WeatherScreen.kt` bottom helpers — [05](05-presentation-android.md) |
| Change iOS permission/location behavior | `iosApp/iosApp/weather/presentation/LocationProvider.swift` — [06](06-presentation-ios.md) |
| Add a new Koin-provided dependency | `shared/.../weather/presentation/di/weatherModule.kt` (or a new module added to `sharedModules.kt`) — [02](02-dependency-injection.md) |
| Rebuild/refresh the iOS framework after a shared-module change | See [08 — Build & Tooling](08-build-and-tooling.md) |

Continue to [08 — Build & Tooling](08-build-and-tooling.md).
