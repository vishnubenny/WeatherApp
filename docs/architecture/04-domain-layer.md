# 04 — Domain Layer

Back to [main README](../../README.md) · Previous: [03 — Data Layer](03-data-layer.md)

The domain layer turns a raw `WeatherReport` (Open-Meteo + optional IMD record) into the single
UI-ready `WeatherViewState` both platforms render, and wraps the whole thing in the shared
`ResponseState<T>` loading/success/error envelope.

## `WeatherUseCase` pipeline

```mermaid
flowchart LR
    Repo["WeatherRepository.getWeather(locationContext)<br/>Flow&lt;WeatherReport&gt;"] --> Mapper["mapper(WeatherViewStateConverter)<br/>Flow&lt;ResponseState&lt;WeatherViewState&gt;&gt;"]
    Mapper --> Start["startFlow(ResponseState.Loading())<br/>(emits Loading first)"]
    Start --> OnError["onError(GenericErrorConverter())<br/>(catches exceptions -> ResponseState.Error)"]
    OnError --> Out(["Flow&lt;ResponseState&lt;WeatherViewState&gt;&gt;<br/>collected by WeatherViewModel.getWeather()"])
```

`mapper`, `startFlow`, and `onError` are the generic `Flow` extensions in
`base/flow/FlowExtension.kt`, built on the small `Converter<T, R>` interface
(`base/flow/Converter.kt`). This is the standard pattern in this codebase for "transform a flow of
raw data into a flow of UI state with built-in loading/error handling" — reuse it for new
features rather than writing bespoke `try/catch`/`onStart` code.

## `WeatherViewStateConverter` — field-by-field mapping

`WeatherViewStateConverter.convert(report: WeatherReport): WeatherViewState`
(`weather/domain/converter/WeatherViewStateConverter.kt`) is the single place that turns raw API
units/codes into display strings. Notable mappings:

| Output field(s) | Derived from | Logic |
|---|---|---|
| `temperature`, `windSpeed`, `elevation` | `CurrentWeather.temperature` / `.windSpeed` / `WeatherResponse.elevation` | `formatNumber()`: rounds to 1 decimal, drops the decimal if it's a whole number, else `"--"` if null. |
| `windDirectionLabel` | `CurrentWeather.windDirection` (degrees) | `toCompassDirection()`: rounds to nearest of 8 compass points (N/NE/E/SE/S/SW/W/NW). |
| `observationTimeLabel`, `updateSummaryLabel` | `CurrentWeather.time` (ISO `yyyy-MM-ddTHH:mm`) | Splits on `"T"` and reformats as `"HH:mm · yyyy-MM-dd"` / `"Updated HH:mm"`. |
| `sampleIntervalLabel` | `CurrentWeather.interval` (seconds) | `>=60s` -> `"N-min weather sample"`, else `"N-sec weather sample"`, else `"Latest model sample"`. |
| `isDay`, `dayPeriodLabel` | `CurrentWeather.isDay` (`1`/`0`) | `isDay == 1` -> `true` / `"Day"`, else `false` / `"Night"`. |
| `conditionCode`, `conditionTitle`, `conditionDescription`, `conditionSymbol` | `CurrentWeather.weatherCode` | `Int.toCondition()`: a fixed WMO-code -> `(title, description, emoji symbol)` lookup table (clear/cloudy/fog/drizzle/rain/snow/thunderstorm variants); unknown codes fall back to a generic "Weather update" entry. |
| `location` | `WeatherResponse.timezone` + `.timezoneAbbreviation` | Joined, distinct, falls back to `"Current location"`. |
| `coordinatesLabel` | `WeatherResponse.latitude`/`.longitude` | `formatCoordinate()`: rounds to 2 decimals and appends `N/S`/`E/W`. |
| `hasOfficialAlert`, `officialAlert*` fields | `WeatherReport.imdAlert` (`ImdAlertSummary?`) | Pass-through; `hasOfficialAlert = alert?.isActionable == true`. All `officialAlert*` fields are `null`/empty when there is no alert. |

`WeatherViewState` itself (`weather/domain/model/WeatherViewState.kt`) is a flat, already-formatted
data class — by design there is **no further formatting logic on either platform**; Android
Compose and SwiftUI just lay out these strings.

## IMD district-matching & alert-mapping logic

```mermaid
flowchart TD
    LC["LocationContext<br/>(latitude, longitude, district, state, country, displayName)"] --> IsIndia{"ImdDistrictMatcher.isIndia()<br/>country normalized in {india, bharat, in}"}
    IsIndia -->|false| Skip(["imdAlert = null, no IMD call made"])
    IsIndia -->|true| Match["ImdDistrictMatcher.match(locationContext, records)"]

    Match --> Normalize["normalize(): trim, lowercase,<br/>strip non [a-z0-9 ], collapse spaces"]
    Normalize --> Exact{"records with district == locationContext.district"}
    Exact -->|0 matches| NoMatch(["null"])
    Exact -->|exactly 1| Found(["that record"])
    Exact -->|2+ matches, same district name in multiple states| ByState{"filter further by state"}
    ByState -->|exactly 1| Found
    ByState -->|still 0 or 2+| NoMatch

    Found --> Mapper["ImdWarningMapper.toAlertSummary(record)"]
    Mapper --> Days["Build a DayAlert for each of day1..day5<br/>where color code > 1 (skip 'no warning')"]
    Days --> Actionable{"any DayAlert.colorCode >= 2?"}
    Actionable -->|no| NullSummary(["null — alert considered non-actionable"])
    Actionable -->|yes| Primary["pick the most severe, then earliest day<br/>(compareBy colorCode, thenByDescending 6-dayIndex)"]
    Primary --> Summary(["ImdAlertSummary(headline, severity, colorCode,<br/>summary, sourceLabel, dayLabels, issuedAtLabel, isActionable=true)"])
```

- **Severity color codes**: `2` = Watch, `3` = Alert, `4`(+) = Warning (see
  `ImdWarningMapper.severityLabel`/`genericTitle`). Day codes (e.g. `2`, `4`, `7`, `12`, `14`, `16`,
  `17`/`31`, `32`, `33`) map to specific human-readable warning text
  (`ImdWarningMapper.warningLabel`); anything else -> `"Official weather warning"`.
- Any exception while matching/mapping is swallowed in
  `WeatherRepositoryImpl.resolveImdAlert` via `runCatching { }.getOrNull()` — a broken/missing IMD
  feed never surfaces as an error to the user, it just means no alert card is shown.

## Key files

| File | Responsibility |
|---|---|
| `weather/domain/usecase/WeatherUseCase.kt` | The `Flow` pipeline above: repository -> converter -> loading/error wrapping. |
| `weather/domain/converter/WeatherViewStateConverter.kt` | `WeatherReport` -> `ResponseState<WeatherViewState>`, all display formatting. |
| `weather/domain/model/LocationContext.kt` | Platform-agnostic location: lat/long plus optional reverse-geocoded `district`/`state`/`country`/`displayName`. Built independently on Android (`Geocoder`) and iOS (`CLGeocoder`) — see [05](05-presentation-android.md)/[06](06-presentation-ios.md). |
| `weather/domain/model/WeatherViewState.kt` | Flat, pre-formatted UI state consumed directly by both Compose and SwiftUI. |
| `weather/domain/imd/ImdDistrictMatcher.kt` | `isIndia()` + `match()` — resolves which (if any) `ImdDistrictWarningRecord` applies to a `LocationContext`. |
| `weather/domain/imd/ImdWarningMapper.kt` | `toAlertSummary()` — turns a matched record's 5-day warning codes into a single `ImdAlertSummary`, or `null` if nothing is actionable. |
| `base/ResponseState.kt` | `sealed class ResponseState<T> { Loading, Success(data), Error(throwable, message) }` — the universal state wrapper. |
| `base/api/GenericErrorConverter.kt` | `Converter<Throwable, ResponseState<T>>` — classifies Ktor/serialization/IO exceptions into `ResponseState.Error`. |
| `base/flow/Converter.kt`, `base/flow/FlowExtension.kt` | The generic `Converter<T, R>` interface and `Flow<T>.mapper/onError/startFlow` extensions used throughout. |

Continue to [05 — Android Presentation](05-presentation-android.md) or
[06 — iOS Presentation](06-presentation-ios.md).
