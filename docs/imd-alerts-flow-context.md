# IMD Alerts Flow Context

## Refined Requirement

Add India official weather alerts and warnings from IMD alongside the existing Open-Meteo weather report.

Scope:
- Keep Open-Meteo as the primary forecast source for current weather.
- Add IMD as a secondary official warning layer for India only.
- Use the existing shared KMP layering pattern:
  `Backend -> Fetcher -> Repository -> UseCase -> Converter/ViewState -> ViewModel -> Android/iOS UI`
- Show IMD warnings in the weather screen without replacing the current forecast UI.
- Resolve warnings using the user's latest latitude and longitude whenever weather is fetched or refreshed.

Out of scope for the first iteration:
- Non-India alerts
- Push notifications
- Background polling
- Historical alert archive
- Multiple warning providers

## Official Source

Primary warning source:
- IMD District-wise Warnings API
- Official reference: `https://api.imd.gov.in/public/api_reference.html`
- Listed endpoint: `https://api.imd.gov.in/api/v1/districtwarning`

Important note:
- IMD's API portal presents itself as a controlled API platform.
- Before implementation, verify whether this project can access the endpoint anonymously or needs an API key/header.

## Product Intent

The screen should answer two different user needs:
- "What is the weather like right now?"
  Source: Open-Meteo
- "Is there any official warning I should care about?"
  Source: IMD

The warning layer should feel official and high-signal:
- Show severity first
- Show the warning type in human language
- Show which day the warning applies to
- Hide technical IMD codes from the main UI

## Data Flow

### Existing flow

1. Device location is fetched on Android/iOS.
2. Shared weather flow calls Open-Meteo with `lat` and `lon`.
3. Response is converted into `WeatherViewState`.
4. Shared `WeatherViewModel` exposes `StateFlow<ResponseState<WeatherViewState>>`.

### Proposed flow with IMD

1. Device location is fetched on Android/iOS.
2. Shared weather use case receives `lat` and `lon`.
3. Open-Meteo backend fetches current weather.
4. IMD warning backend resolves the matching India district warning for the same coordinates.
5. Repository combines forecast + alert payload into one domain model.
6. Converter maps the combined model into one `WeatherViewState`.
7. UI renders:
   - current weather section
   - official alert section when IMD data is available

## Suggested Shared Layers

### Data models

Add IMD-specific data models, separate from Open-Meteo:
- `ImdDistrictWarningResponse`
- `ImdWarningDay`
- `ImdWarningSeverity`
- `ImdWarningType`

Add an aggregate weather payload:
- `WeatherReport`
  - `weather: WeatherResponse`
  - `imdAlert: ImdAlertSummary?`

### Backend layer

Add a dedicated IMD backend:
- `ImdAlertsBackend`
  - fetch raw IMD district warning data

Possible challenge:
- IMD warnings are district-based, while the app currently works from `lat/lon`.
- We may need one of these:
  - an IMD district lookup API
  - a static district mapping dataset
  - reverse geocoding to district name, then matching against IMD district records

### Fetcher layer

Add:
- `ImdAlertsFetcher`

Responsibilities:
- load IMD warning payload
- normalize missing/empty warning data
- return warning candidates for the user's India district

### Repository layer

Refine the repository contract from weather-only to combined report:

Current:
- `Flow<WeatherResponse>`

Proposed:
- `Flow<WeatherReport>`

Responsibilities:
- fetch Open-Meteo weather
- fetch IMD warnings
- combine them into a single shared model

### Use case layer

Refine:
- `WeatherUseCase.getWeather(lat, lon)`

Responsibilities:
- orchestrate both providers
- tolerate IMD warning failures without losing the main weather forecast

Recommended behavior:
- If Open-Meteo fails: whole screen is error
- If Open-Meteo succeeds and IMD fails: show forecast and suppress alert card

### Converter / View state

Extend `WeatherViewState` with optional alert UI state:
- `officialAlertTitle: String?`
- `officialAlertSeverity: String?`
- `officialAlertColor: String?`
- `officialAlertSummary: String?`
- `officialAlertDays: List<String>`
- `officialAlertSourceLabel: String?`
- `hasOfficialAlert: Boolean`

Recommended wording:
- source label: `Official warning from IMD`

## UI Behavior

### Display rules

When IMD returns no warning:
- show no alert card

When IMD returns warning data:
- show a distinct official warning card below the main weather summary
- prioritize highest severity among available days

### Severity mapping

IMD day color codes from the official reference:
- `1` -> Green -> No warning
- `2` -> Yellow -> Watch
- `3` -> Orange -> Alert
- `4` -> Red -> Warning

UI recommendation:
- hide green as a card unless the product explicitly wants a reassuring "No official warning" state
- show yellow/orange/red only

### Warning type mapping

Map IMD warning codes to user-facing labels:
- `2` -> Heavy Rain
- `4` -> Thunderstorm and Lightning
- `8` -> Strong Surface Winds
- `9` -> Heat Wave
- `15` -> Fog
- `16` -> Very Heavy Rain
- `17` -> Extremely Heavy Rain

If multiple warning codes exist for a day:
- show the most severe-looking or first mapped label
- expose additional warnings in supporting text

## Flow Context Decisions

These choices keep the feature aligned with the current app architecture:

1. Single screen state:
   Keep one shared `WeatherViewState` so Android and iOS stay in sync.

2. Partial resilience:
   IMD is additive. Forecast should still render if IMD fails.

3. Location-driven resolution:
   Alert lookup should run from the same refreshed location used for forecast.

4. Provider separation:
   Open-Meteo and IMD should stay in separate backends and models.

5. User-facing clarity:
   Weather and warning are different concepts and should be presented as separate visual blocks.

## Open Questions Before Build

1. IMD access:
   Does `districtwarning` require an API key or custom header in practice?

2. District resolution:
   What is the cleanest way to map `lat/lon` to IMD district identifiers?

3. Alert breadth:
   Should we show only Day 1 warnings, or summarize all five IMD days?

4. UX density:
   Should the warning card be compact by default, with expandable detail for multi-day alerts?

## Recommended First Iteration

1. Fetch Open-Meteo as today.
2. Reverse geocode current location to India district/state.
3. Fetch IMD district warnings.
4. Match the nearest district name.
5. Show Day 1 warning card only.
6. If available, expose Day 2-Day 5 as compact chips below the main warning.

## Acceptance Criteria

- Weather refresh fetches both current weather and IMD warnings from the latest location.
- Forecast remains visible even if IMD warning fetch fails.
- Warning UI appears only for actionable IMD severity states.
- Android and iOS render the same alert content from shared state.
- All IMD technical codes are converted into readable labels before reaching the UI.
