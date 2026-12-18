# IMD Alerts Execution Plan

## Objective

Implement IMD official India weather alerts in the existing weather flow with the least disruptive change set, while keeping Open-Meteo as the primary forecast source.

This plan is written to be directly executable.

## Ready-to-Build Outcome

When this work is done:
- weather still comes from Open-Meteo
- official India warnings come from IMD
- pull-to-refresh re-fetches location, weather, and warnings
- Android and iOS render the same warning content from shared state
- if IMD is unavailable, the forecast still works

## Assumptions

These assumptions should stay explicit until validated:

- IMD warnings are only relevant when the resolved country is India
- IMD district labels may not exactly match reverse-geocoded district names
- Open-Meteo and IMD do not share the same update cadence
- IMD warning fetch must never be allowed to sink the primary forecast UX
- platform geocoding will be the source of district/state/country for the first iteration

## Non-Goals

This plan does not include:
- push notifications
- background refresh
- non-India warning providers
- user-selectable provider switching
- long-range alert history or archive browsing

## Stop Condition

Do not start the full integration until this is confirmed:
- IMD `districtwarning` can be called from this app context
- the auth story is known

If IMD requires credentials we do not have:
- complete scaffolding only
- keep IMD disabled behind repository fallback

If district matching quality is too poor in real samples:
- stop before UI rollout
- keep IMD internal behind a feature gate
- add a normalization/mapping layer before exposing alerts to users

## Hard Requirements

These are not optional:

- Open-Meteo remains the source of the main forecast card
- IMD warning content is clearly separated from forecast content
- IMD failure degrades to forecast-only success
- raw IMD codes never reach the user-facing UI
- new IMD logic lives in shared code, not split differently per platform
- refresh uses the latest resolved location context, not stale district data

## Feature Gating

Add a small feature gate so the app can ship safely if IMD access is unstable.

Suggested approach:
- add `imdAlertsEnabled: Boolean = true` in a shared config object or repository constructor parameter

Behavior when disabled:
- repository returns `imdAlert = null`
- no warning card is rendered
- no IMD-specific user-facing error is shown

## Implementation Order

### Step 1: Validate IMD live access

Goal:
- verify whether IMD can be called anonymously or needs auth

Actions:
- test `https://api.imd.gov.in/api/v1/districtwarning`
- capture one sample response
- document required headers/auth
- record whether the endpoint supports:
  - all-district fetch
  - district-specific lookup
  - cache headers or freshness hints

Exit criteria:
- one successful request path is reproducible
- sample payload is documented
- auth requirements are documented
- we know whether the first iteration is:
  - live IMD integration
  - scaffold-only with the feature gate disabled

## Step 2: Add shared IMD models

Create these files in:
- `shared/src/commonMain/kotlin/com/example/weatherapp/weather/data/model/`

Files:
- `ImdDistrictWarningResponse.kt`
- `ImdDistrictWarningRecord.kt`
- `ImdAlertSummary.kt`
- `WeatherReport.kt`

Model intent:
- `ImdDistrictWarningRecord`
  - raw IMD district row
  - district name
  - issue date/time
  - `Day_1` to `Day_5`
  - `Day1_Color` to `Day5_Color`

- `ImdAlertSummary`
  - normalized alert chosen for UI
  - headline title
  - severity
  - summary
  - source label
  - day chips

- `WeatherReport`
  - `weather: WeatherResponse`
  - `imdAlert: ImdAlertSummary?`

Recommended minimum fields:
- `ImdDistrictWarningRecord`
  - `objId`
  - `district`
  - `issuedDate`
  - `issuedUtc`
  - `day1Codes`
  - `day2Codes`
  - `day3Codes`
  - `day4Codes`
  - `day5Codes`
  - `day1Color`
  - `day2Color`
  - `day3Color`
  - `day4Color`
  - `day5Color`

- `ImdAlertSummary`
  - `headline`
  - `severity`
  - `severityColorCode`
  - `summary`
  - `sourceLabel`
  - `dayLabels`
  - `issuedAtLabel`
  - `isActionable`

Done when:
- shared code has a clean contract for combined weather + warning data

## Step 3: Add IMD backend layer

Create:
- `shared/src/commonMain/kotlin/com/example/weatherapp/weather/data/backend/ImdAlertsBackend.kt`
- `shared/src/commonMain/kotlin/com/example/weatherapp/weather/data/impl/ImdAlertsBackendImpl.kt`

Backend API:
- `suspend fun getDistrictWarnings(): List<ImdDistrictWarningRecord>`

Rules:
- keep IMD completely separate from `WeatherBackend`
- do not add IMD logic to `WeatherBackendImpl`
- keep IMD request construction encapsulated in the IMD backend only
- use a conservative timeout if the shared HTTP client does not already enforce one

Done when:
- raw IMD warning rows can be fetched independently

## Step 4: Add IMD fetcher

Create:
- `shared/src/commonMain/kotlin/com/example/weatherapp/weather/data/fetcher/ImdAlertsFetcher.kt`

Fetcher responsibilities:
- fetch warning rows from IMD backend
- normalize empty/null cases
- expose warning rows to repository logic

Recommended signature:
- `suspend fun getDistrictWarnings(): List<ImdDistrictWarningRecord>`

Do not put district matching in the fetcher.

Done when:
- repository can ask for warning rows through a stable fetcher API

## Step 5: Add district resolution input to the flow

Current limitation:
- shared weather flow only receives `lat` and `lon`
- IMD warnings are district-based

Plan:
- extend platform location resolution so the app can provide district/state/country with the coordinates

Create shared input model:
- `shared/src/commonMain/kotlin/com/example/weatherapp/weather/domain/model/LocationContext.kt`

Suggested fields:
- `latitude: Double`
- `longitude: Double`
- `district: String?`
- `state: String?`
- `country: String?`
- `displayName: String?`

Rules:
- `country` should be normalized before shared matching logic uses it
- `district` and `state` may be null, and the flow must handle that safely
- `displayName` is for UI only and should not drive IMD matching

Update platform callers:
- Android location path in [WeatherScreen.kt](/Users/vishnubenny/AndroidStudioProjects/kmp/WeatherApp/androidApp/src/main/java/com/example/weatherapp/wather/presentation/compose/WeatherScreen.kt:1)
- iOS location path in [LocationProvider.swift](/Users/vishnubenny/AndroidStudioProjects/kmp/WeatherApp/iosApp/iosApp/weather/presentation/LocationProvider.swift:1) and [ContentView.swift](/Users/vishnubenny/AndroidStudioProjects/kmp/WeatherApp/iosApp/iosApp/ContentView.swift:1)

Done when:
- weather fetch entrypoint has district-aware location context

## Step 6: Add district matcher

Create:
- `shared/src/commonMain/kotlin/com/example/weatherapp/weather/domain/imd/ImdDistrictMatcher.kt`

Responsibilities:
- normalize district/state names
- match geocoded district to IMD district rows

Matching order:
1. exact district match
2. normalized district match
3. district + state match
4. no match -> `null`
5. if multiple records still match, prefer exact district + state over district-only

Normalization rules:
- trim whitespace
- uppercase/lowercase normalize
- remove punctuation where useful
- support a few alias fixes if needed

Implementation note:
- keep alias rules isolated in one map so they are easy to expand and unit test

Done when:
- given `LocationContext` and IMD rows, we can pick one best warning record

## Step 7: Update repository to combined flow

Update:
- [WeatherRepository.kt](/Users/vishnubenny/AndroidStudioProjects/kmp/WeatherApp/shared/src/commonMain/kotlin/com/example/weatherapp/weather/data/repository/WeatherRepository.kt:1)
- `WeatherRepositoryImpl.kt`

Contract change:
- from `Flow<WeatherResponse>`
- to `Flow<WeatherReport>`

Recommended signature:
- `suspend fun getWeather(locationContext: LocationContext): Flow<WeatherReport>`

Repository behavior:
- fetch Open-Meteo weather
- if country is not India, skip IMD and return `imdAlert = null`
- if country is India, fetch IMD warnings
- resolve district match
- convert raw IMD record into `ImdAlertSummary?`

Fallback rules:
- Open-Meteo failure -> fail whole request
- IMD failure -> return weather only
- district unresolved -> return weather only
- IMD disabled by feature gate -> return weather only
- no actionable warning -> return weather with `imdAlert = null`

Done when:
- shared repository returns one combined report

## Step 8: Update use case input

Update:
- [WeatherUseCase.kt](/Users/vishnubenny/AndroidStudioProjects/kmp/WeatherApp/shared/src/commonMain/kotlin/com/example/weatherapp/weather/domain/usecase/WeatherUseCase.kt:1)
- [WeatherViewModel.kt](/Users/vishnubenny/AndroidStudioProjects/kmp/WeatherApp/shared/src/commonMain/kotlin/com/example/weatherapp/weather/presentation/WeatherViewModel.kt:1)
- Android wrapper view model if needed
- iOS caller path if needed

Change:
- from `getWeather(lat, lon)`
- to `getWeather(locationContext)`

Recommended migration path:
- update shared signatures first
- adapt Android caller next
- adapt iOS caller next
- remove old coordinate-only entrypoints only after both callers compile

Done when:
- the shared flow accepts one location object instead of loose coordinates

## Step 9: Extend WeatherViewState

Update:
- [WeatherViewState.kt](/Users/vishnubenny/AndroidStudioProjects/kmp/WeatherApp/shared/src/commonMain/kotlin/com/example/weatherapp/weather/domain/model/WeatherViewState.kt:1)
- [WeatherViewStateConverter.kt](/Users/vishnubenny/AndroidStudioProjects/kmp/WeatherApp/shared/src/commonMain/kotlin/com/example/weatherapp/weather/domain/converter/WeatherViewStateConverter.kt:1)

Add fields:
- `hasOfficialAlert: Boolean`
- `officialAlertTitle: String?`
- `officialAlertSeverity: String?`
- `officialAlertSummary: String?`
- `officialAlertSourceLabel: String?`
- `officialAlertColorCode: Int?`
- `officialAlertDayLabels: List<String>`
- `officialAlertIssuedAt: String?`

Converter behavior:
- continue mapping weather as today
- add optional IMD alert block only when actionable

UI wording:
- source label: `Official warning from IMD`

Done when:
- both platforms can render identical alert content from shared state

## Step 10: Add IMD mapping helpers

Create:
- `shared/src/commonMain/kotlin/com/example/weatherapp/weather/domain/imd/ImdWarningMapper.kt`

Responsibilities:
- map IMD warning codes to readable labels
- map IMD day colors to severity names
- decide whether a warning is actionable
- create a compact summary for UI

Must also handle:
- multiple codes in one day
- empty day values
- conflicting severities across days
- unknown codes by degrading to generic warning text

Recommended mappings:
- color `1` -> no warning
- color `2` -> watch
- color `3` -> alert
- color `4` -> warning

Initial display policy:
- only show yellow/orange/red
- prefer Day 1 as headline
- use Day 2-Day 5 as supporting chips if present

Headline rule:
- if Day 1 is green but a later day is actionable, do not surface a misleading non-alert headline
- choose the highest actionable day as the summary anchor, and label the day clearly

Done when:
- no raw IMD codes leak into UI

## Step 11: Add warning card to Android

Update:
- [WeatherScreen.kt](/Users/vishnubenny/AndroidStudioProjects/kmp/WeatherApp/androidApp/src/main/java/com/example/weatherapp/wather/presentation/compose/WeatherScreen.kt:1)

Add:
- warning card below the current weather block
- severity-driven styling
- short summary
- source label
- optional day chips

Rules:
- do not render card for `hasOfficialAlert = false`
- keep weather card primary
- include source label and issued time when present

Done when:
- Android shows official IMD warnings clearly and unobtrusively

## Step 12: Add warning card to iOS

Update:
- [ContentView.swift](/Users/vishnubenny/AndroidStudioProjects/kmp/WeatherApp/iosApp/iosApp/ContentView.swift:1)

Add:
- SwiftUI warning card matching the Android content model

Rules:
- same shared content, platform-native presentation
- include source label and issued time when present

Done when:
- iOS shows the same IMD warning content as Android

## Step 13: Connect refresh flow

Update current refresh behavior so it re-fetches:
- location
- Open-Meteo weather
- IMD warning data

Refresh contract:
- one refresh gesture triggers one end-to-end fetch cycle
- there is no separate manual IMD refresh path
- stale IMD alert content is replaced by the latest resolved result or hidden if unavailable

Files likely touched:
- [WeatherScreen.kt](/Users/vishnubenny/AndroidStudioProjects/kmp/WeatherApp/androidApp/src/main/java/com/example/weatherapp/wather/presentation/compose/WeatherScreen.kt:1)
- [ContentView.swift](/Users/vishnubenny/AndroidStudioProjects/kmp/WeatherApp/iosApp/iosApp/ContentView.swift:1)
- shared weather view model/use case if signatures changed

Done when:
- pull-to-refresh updates both forecast and official alert state

## Step 14: Test coverage

Add tests for:
- district normalization and matching
- warning code mapping
- severity color mapping
- repository fallback when IMD fails
- repository skip when location is outside India
- repository behavior when district is null
- repository behavior when multiple district candidates exist
- converter behavior for no-alert vs actionable-alert states

Likely test targets:
- `shared/src/commonTest/...`

Done when:
- core alert logic is unit tested in shared code

## Step 15: Manual verification

Verify these scenarios:

1. India location, no active warning
- weather shows
- no IMD card

2. India location, active warning
- weather shows
- IMD card shows severity and summary

3. Non-India location
- weather shows
- IMD card hidden

4. IMD failure
- weather shows
- no IMD card

5. Pull-to-refresh
- location refreshed
- forecast refreshed
- alert refreshed

6. India location, IMD returns green/no-warning
- weather shows
- warning card hidden

7. India location, district cannot be matched confidently
- weather shows
- warning card hidden

## Exact First Build Slice

If we want the smallest practical first slice, do this:

1. Validate IMD access
2. Add IMD models + backend + fetcher
3. Add `LocationContext`
4. Update repository to return `WeatherReport`
5. Add shared alert fields to `WeatherViewState`
6. Render a basic warning card on both platforms

This gets us end-to-end value without overbuilding.

## Rollback Plan

If IMD access or matching proves unreliable late in development:

1. leave shared models and fallback logic in place
2. set `imdAlertsEnabled = false`
3. keep UI tolerant of `imdAlert = null`
4. ship forecast-only behavior without reverting unrelated weather changes

## Recommended First Commit Breakdown

To reduce merge risk, split implementation roughly like this:

1. docs + IMD models + backend interfaces
2. IMD backend/fetcher + DI
3. `LocationContext` + caller signature updates
4. district matcher + mapper + tests
5. repository/use case combined flow
6. shared view state + converter
7. Android warning card
8. iOS warning card
9. refresh and fallback polish

## Definition of Done

- IMD alerts are integrated into the shared flow, not platform-only
- weather remains usable even when IMD is down
- all user-facing warning text is readable and non-technical
- Android and iOS use the same shared alert state
- refresh updates the alert layer from the latest location
