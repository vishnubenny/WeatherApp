# IMD Alerts Refined Plan

## Goal

Add official India weather alerts from IMD on top of the existing Open-Meteo weather experience, while keeping the current shared KMP architecture clean and resilient.

## Build Strategy

We should implement this in thin vertical slices, not as one large rewrite.

Why:
- the current weather flow already works
- IMD introduces two unknowns:
  - API access/auth requirements
  - district resolution from `lat/lon`
- we want forecast UX to stay stable even if IMD is unavailable

## Phase 0: Validate IMD access

### Objective

Confirm that the IMD warnings endpoint can actually be called from this app environment.

### Tasks

1. Verify the real request shape for:
   - `https://api.imd.gov.in/api/v1/districtwarning`

2. Check whether the API requires:
   - API key
   - bearer token
   - origin restrictions
   - account registration

3. Capture one real sample response for:
   - all districts
   - a single district if supported

### Deliverable

A working sample payload and a confirmed auth strategy.

### Decision gate

If IMD requires credentials we do not have yet:
- pause implementation
- add backend contract and feature flag, but do not wire the live call

## Phase 1: Add IMD warning data layer

### Objective

Introduce IMD as a separate source without disturbing the Open-Meteo integration.

### Tasks

1. Add IMD backend interfaces and models:
   - `ImdAlertsBackend`
   - `ImdDistrictWarningResponse`
   - `ImdDistrictWarningRecord`

2. Add IMD fetcher:
   - `ImdAlertsFetcher`

3. Keep provider boundaries clear:
   - Open-Meteo stays in `WeatherBackend`
   - IMD stays in `ImdAlertsBackend`

4. Update DI:
   - register new backend and fetcher in the shared module

### Deliverable

Shared code can fetch raw IMD warning data independently from weather data.

## Phase 2: Resolve district from location

### Objective

Map the user’s latest `lat/lon` to the IMD district warning record we should use.

### Options

1. Reverse geocode district name on device, then match IMD district names
2. Use an IMD mapping endpoint if one exists
3. Introduce a static normalization/matching table for district naming mismatches

### Recommended approach

Start with reverse geocoded district/state matching because:
- the app already uses native location/geocoding
- it avoids adding another external lookup dependency
- it fits the existing platform flow

### Tasks

1. Extend platform location flow to expose:
   - district
   - state
   - country

2. Normalize strings for matching:
   - trim
   - uppercase/lowercase handling
   - punctuation cleanup
   - common district naming aliases

3. Add matcher logic in shared code:
   - prefer exact district match
   - fall back to district + state combination
   - fail safely with no IMD alert if unmatched

### Deliverable

Given `lat/lon` and geocoded district info, the system can select one IMD district warning record.

## Phase 3: Create a combined weather report flow

### Objective

Move from weather-only responses to a combined weather + warning report.

### Tasks

1. Introduce aggregate model:
   - `WeatherReport`
     - `weather: WeatherResponse`
     - `imdAlert: ImdAlertSummary?`

2. Update repository contract:
   - from `Flow<WeatherResponse>`
   - to `Flow<WeatherReport>`

3. Update repository implementation:
   - fetch Open-Meteo
   - fetch IMD warnings
   - combine them

4. Keep graceful degradation:
   - Open-Meteo failure -> error state
   - IMD failure -> successful weather response with `imdAlert = null`

### Deliverable

The shared use case can return a unified report while treating IMD as additive.

## Phase 4: Extend shared view state

### Objective

Expose user-ready alert content from shared code so Android and iOS render the same thing.

### Tasks

1. Extend `WeatherViewState` with optional alert fields:
   - `hasOfficialAlert`
   - `officialAlertTitle`
   - `officialAlertSeverity`
   - `officialAlertSummary`
   - `officialAlertColor`
   - `officialAlertSourceLabel`
   - `officialAlertDays`

2. Add IMD mapping rules:
   - warning code -> human label
   - color code -> severity

3. Prioritize alert content:
   - use Day 1 as headline
   - include later-day summaries if meaningful

### Deliverable

One shared view state drives both weather and official warnings.

## Phase 5: Add warning UI layer

### Objective

Render IMD warnings as a distinct, official-looking alert block beneath the main weather content.

### Tasks

1. Add alert card to Android weather screen
2. Add alert card to iOS weather screen
3. Use clear severity presentation:
   - Yellow -> Watch
   - Orange -> Alert
   - Red -> Warning

4. Keep it high-signal:
   - headline warning type
   - official source label
   - brief summary
   - optional day chips

### UI rules

- No card when there is no actionable alert
- Do not expose raw IMD codes in the main UI
- Forecast remains the primary visual block
- Warning should feel official, not decorative

### Deliverable

Users can see official IMD warnings alongside the forecast on both platforms.

## Phase 6: Refresh and failure behavior

### Objective

Make sure IMD alerts follow the same refresh cycle as weather.

### Tasks

1. Ensure pull-to-refresh:
   - re-fetches location
   - re-fetches Open-Meteo
   - re-fetches IMD warning data

2. Add edge-state behavior:
   - outside India -> hide IMD section
   - district unresolved -> hide IMD section
   - IMD unavailable -> hide IMD section but keep weather

### Deliverable

Refresh gives a full, location-aware weather + warning update.

## Phase 7: Testing and verification

### Objective

Protect the integration from regressions and mapping mistakes.

### Tasks

1. Unit test IMD warning code mapping
2. Unit test severity color mapping
3. Unit test district match normalization
4. Unit test combined repository fallback behavior
5. Manually verify:
   - India location with no warning
   - India location with warning
   - non-India location
   - IMD fetch failure

### Deliverable

Confidence that the weather experience remains stable and warnings are trustworthy.

## Recommended Delivery Order

1. Validate IMD access
2. Add raw IMD backend/fetcher
3. Solve district matching
4. Introduce `WeatherReport`
5. Extend `WeatherViewState`
6. Add Android and iOS warning cards
7. Add tests and fallback polish

## Risks

### IMD auth risk

The API portal appears controlled. If live access is gated, backend work may need credentials before UI integration can be completed.

### District matching risk

Reverse geocoded district names may not exactly match IMD district labels. A normalization layer is likely necessary.

### Data freshness risk

Open-Meteo and IMD have different update cadences. The UI should avoid implying both are refreshed at the exact same moment.

## Success Criteria

- Open-Meteo remains the primary current weather report
- IMD warnings appear only for India and only when actionable
- Weather still works when IMD is unavailable
- Both platforms show the same warning content from shared state
- Refresh updates weather and warnings from the latest location
