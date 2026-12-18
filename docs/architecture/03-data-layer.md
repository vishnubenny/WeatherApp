# 03 — Data Layer

Back to [main README](../../README.md) · Previous: [02 — Dependency Injection](02-dependency-injection.md)

The data layer fetches raw weather from Open-Meteo and, when the location is inside India, merges
in an optional IMD district-warning record. It is entirely in `shared/src/commonMain` — no
platform-specific networking code exists; Ktor's engine is the only thing that differs per
platform (CIO on Android, Darwin on iOS), via the `createHttpClient()` `expect`/`actual` pair.

## Request flow

```mermaid
flowchart TD
    Start(["WeatherRepositoryImpl.getWeather(locationContext)"]) --> Fetch["weatherApiFetcher.getWeather(lat, lon)<br/>-> Flow&lt;WeatherResponse&gt;"]
    Fetch --> Backend["WeatherBackendImpl.getWeatherRaw()<br/>GET https://api.open-meteo.com/v1/forecast<br/>?latitude&longitude&current_weather=true&timezone=auto"]
    Backend --> Map["map { weatherResponse -> ... }"]
    Map --> ResolveAlert{"resolveImdAlert(locationContext)"}

    ResolveAlert -->|"districtMatcher.isIndia() == false"| NoAlert["imdAlert = null"]
    ResolveAlert -->|"isIndia() == true"| TryFetch["imdAlertsFetcher.getDistrictWarnings()"]
    TryFetch --> ImdBackend["ImdAlertsBackendImpl.getDistrictWarnings()<br/>GET https://api.imd.gov.in/api/v1/districtwarning<br/>(only if ImdAlertsConfig.canFetch)"]
    ImdBackend --> MatchRecord["ImdDistrictMatcher.match(locationContext, records)"]
    MatchRecord -->|found| MapRecord["ImdWarningMapper.toAlertSummary(record)"]
    MatchRecord -->|not found / error, via runCatching| NoAlert
    MapRecord --> HasAlert["imdAlert = ImdAlertSummary"]

    NoAlert --> Report
    HasAlert --> Report["WeatherReport(weather, imdAlert)"]
    Report --> FlowOn["flowOn(Dispatchers.IO)"]
    FlowOn --> Out(["Flow&lt;WeatherReport&gt; returned to WeatherUseCase"])
```

All of this happens inside a single `.map { ... }` on the Open-Meteo flow, so an IMD lookup
failure (network error, bad JSON, no match) is swallowed by `runCatching { }.getOrNull()` in
`WeatherRepositoryImpl.resolveImdAlert` — **the primary weather result is never blocked or failed
by an IMD problem.**

## Key files

| File | Responsibility |
|---|---|
| `weather/data/backend/WeatherBackend.kt` | Interface: `suspend fun getWeatherRaw(lat, lon): WeatherResponse`. |
| `weather/data/impl/WeatherBackendImpl.kt` | Open-Meteo HTTP call via Ktor `HttpClient`. Endpoint: `GET https://api.open-meteo.com/v1/forecast` with params `latitude`, `longitude`, `current_weather=true`, `timezone=auto`. |
| `weather/data/backend/ImdAlertsBackend.kt` | Interface: `suspend fun getDistrictWarnings(): List<ImdDistrictWarningRecord>`. |
| `weather/data/impl/ImdAlertsBackendImpl.kt` | IMD HTTP call (`GET https://api.imd.gov.in/api/v1/districtwarning`), gated by `ImdAlertsConfig.canFetch`. Parses a loosely-structured JSON payload (array, or object with `data`/`records`/`result` keys, or a single object) into `ImdDistrictWarningRecord` using tolerant key lookups (`stringOrNull`/`intOrNull` try multiple possible key spellings, e.g. `Day_1`/`day_1`/`day1`). |
| `weather/data/imd/ImdAlertsConfig.kt` | `data class ImdAlertsConfig(apiKey: String = "", enabled: Boolean = false)`; `canFetch = enabled && apiKey.isNotBlank()`. **Currently bound in `weatherModule.kt` as `ImdAlertsConfig(apiKey = "", enabled = false)` — IMD alerts are disabled by default until a real key is supplied.** |
| `weather/data/fetcher/WeatherApiFetcher.kt` | Wraps `WeatherBackend.getWeatherRaw` in a cold `Flow` (`flow { emit(backend.getWeatherRaw(...)) }`). |
| `weather/data/fetcher/ImdAlertsFetcher.kt` | Thin suspend-function pass-through to `ImdAlertsBackend`. |
| `weather/data/repository/WeatherRepository.kt` | Interface: `suspend fun getWeather(locationContext): Flow<WeatherReport>`. |
| `weather/data/impl/WeatherRepositoryImpl.kt` | Orchestrates the flow above: fetch weather, conditionally resolve IMD alert, combine into `WeatherReport`, run on `Dispatchers.IO`. |
| `weather/data/model/WeatherResponse.kt`, `CurrentWeather.kt`, `CurrentWeatherUnits.kt` | `@Serializable` wire models mirroring the Open-Meteo JSON response exactly (field names via `@SerialName`). |
| `weather/data/model/ImdDistrictWarningRecord.kt` | Raw per-district warning record (5-day codes + color severities, loosely typed since the upstream schema is inconsistent). |
| `weather/data/model/ImdAlertSummary.kt` | Normalized, UI-ready alert summary produced by `ImdWarningMapper` (see [04 — Domain Layer](04-domain-layer.md)). |
| `weather/data/model/WeatherReport.kt` | `data class WeatherReport(weather: WeatherResponse, imdAlert: ImdAlertSummary? = null)` — the repository's single output type. |
| `base/network/HttpClientProvider.kt` | `expect fun createHttpClient(): HttpClient`. |
| `shared/src/androidMain/.../HttpClientProvider.android.kt` | `actual` using the Ktor `CIO` engine. |
| `shared/src/iosMain/.../HttpClientProvider.ios.kt` | `actual` using the Ktor `Darwin` engine. |

## Enabling IMD alerts for real

To turn on live IMD district warnings, change the binding in
`shared/.../weather/presentation/di/weatherModule.kt`:

```kotlin
single { ImdAlertsConfig(apiKey = "<real-key>", enabled = true) }
```

No other code change is required — `ImdAlertsBackendImpl` already checks `config.canFetch` before
making the network call, and `WeatherRepositoryImpl` already treats a `null`/failed alert as "no
alert" rather than an error.

Continue to [04 — Domain Layer](04-domain-layer.md).
