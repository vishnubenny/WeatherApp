# 06 — iOS Presentation

Back to [main README](../../README.md) · Previous: [05 — Android Presentation](05-presentation-android.md)

The iOS app lives in `iosApp/iosApp/` (SwiftUI + a tiny bit of Core Location glue). It consumes the
exact same shared `WeatherViewModel` Koin singleton as Android, via `import shared`
(the generated CocoaPods framework — see
[08 — Build & Tooling](08-build-and-tooling.md) for how that framework gets built/refreshed).

## App startup

```mermaid
flowchart TD
    Main["iOSApp (@main struct)"] -->|init| InitKoin["KoinIosKt.doInitKoinIos(extraModules: [])"]
    Main -->|body: WindowGroup| GetVM["KoinInterop().getWeatherViewModel()<br/>(resolves the single shared WeatherViewModel)"]
    GetVM --> WrapVM["IOSWeatherViewModel(weatherViewModel:)"]
    WrapVM --> ContentView["ContentView(viewModel: iosViewModel)"]
```

`KoinInterop` (`shared/.../base/di/KoinInterop.kt`) exists purely because Swift cannot call Koin's
generic `get()` directly — it's a small Kotlin `KoinComponent` object exposing
`getWeatherViewModel(): WeatherViewModel` for Swift to call.

## `IOSWeatherViewModel` — bridging a Kotlin `StateFlow` into SwiftUI

`iosApp/iosApp/weather/presentation/IOSWeatherViewModel.swift`:

```mermaid
sequenceDiagram
    participant Shared as WeatherViewModel (Kotlin, shared singleton)
    participant Bridge as IOSWeatherViewModel (Swift, ObservableObject)
    participant View as ContentView / WeatherDashboard (SwiftUI)

    Bridge->>Shared: init: FlowInteropKt.watchIOS(<br/>weatherViewModel.weatherStateFlow,<br/>scope: weatherViewModel.scope(),<br/>block: ...)
    Note over Bridge,Shared: watchIOS (iosMain/base/flow/FlowInterop.kt)<br/>launches scope.launch(Dispatchers.Main) { flow.collectLatest { block(it) } }
    Shared-->>Bridge: each emission -> block(newState)
    Bridge->>Bridge: DispatchQueue.main.async { self.state = newState }<br/>(@Published var state: ResponseState<WeatherViewState>)
    Bridge-->>View: SwiftUI re-renders on @Published change

    View->>Bridge: getWeather(locationContext:)
    Bridge->>Shared: weatherViewModel.getWeather(locationContext:)
```

`@Published var state: ResponseState<WeatherViewState> = ResponseStateLoading()` starts in the
Kotlin `Loading` state (constructed directly from Swift since `ResponseState` is a Kotlin sealed
class exposed to Obj-C/Swift) before the first real emission arrives.

## `LocationProvider` — Core Location wrapper

`iosApp/iosApp/weather/presentation/LocationProvider.swift` is a `CLLocationManagerDelegate`
`ObservableObject` with:

```mermaid
flowchart TD
    Req["requestLocation()"] --> AuthStatus{"locationManager.authorizationStatus"}
    AuthStatus -->|notDetermined| AskPerm["requestWhenInUseAuthorization()"]
    AuthStatus -->|authorizedAlways/WhenInUse| ReqLoc["locationManager.requestLocation()"]
    AuthStatus -->|denied/restricted| PermErr["errorMessage = permission required message"]

    AskPerm -->|delegate callback| DidChange["locationManagerDidChangeAuthorization(_:)"]
    DidChange -->|now authorized| ReqLoc
    DidChange -->|denied/restricted| PermErr

    ReqLoc -->|delegate callback, success| DidUpdate["locationManager(_:didUpdateLocations:)"]
    ReqLoc -->|delegate callback, failure| DidFail["locationManager(_:didFailWithError:)<br/>errorMessage = error.localizedDescription<br/>(this is where kCLErrorDomain errors surface)"]

    DidUpdate --> Reverse["updateLocationContext(for: location)<br/>CLGeocoder().reverseGeocodeLocation(...)"]
    Reverse -->|placemark found| BuildCtx["LocationContext(lat, lon,<br/>district: subAdministrativeArea ?? locality,<br/>state: administrativeArea, country: country,<br/>displayName: subLocality,locality,administrativeArea,country joined)"]
    Reverse -->|no placemark| BuildCtxMinimal["LocationContext(lat, lon, district: nil, state: nil, country: nil, displayName: nil)"]
    BuildCtx --> Callback["DispatchQueue.main.async {<br/>placeName = displayName<br/>onLocationContext?(locationContext) }"]
    BuildCtxMinimal --> Callback
```

`ContentView` wires the callback in `.onAppear`:

```swift
locationProvider.onLocationContext = { locationContext in
    viewModel.getWeather(locationContext: locationContext)
}
locationProvider.requestLocation()
```

so a location fix always triggers exactly one `getWeather` call through the shared view model —
mirroring the Android `loadWeatherForCurrentLocation()` -> `viewModel.getWeather(locationContext)`
call in [05 — Android Presentation](05-presentation-android.md). There is currently no pull-to-refresh
equivalent wired beyond whatever retry buttons call `locationProvider.requestLocation()` again
(see `ContentView.swift` error/retry action closures).

> If the simulator shows "Finding your area" indefinitely or a `kCLErrorDomain error 0`, that is
> `didFailWithError` firing from Core Location itself (no GPS fix available in the simulator) — it
> is not a bug in `LocationProvider` or the weather pipeline. Fix via Simulator
> **Features → Location → Custom Location…/Apple** and confirm location permission is granted to
> the app. See [08 — Build & Tooling](08-build-and-tooling.md) for more.

## `ContentView.swift` structure

| Type | Role |
|---|---|
| `ContentView` | Top-level view: owns `@StateObject private var locationProvider`, takes `viewModel: IOSWeatherViewModel`, shows the location header + permission/error banners, and hosts `WeatherDashboard` once data is available. |
| `WeatherDashboard` (private) | Main success layout: current temperature, condition, metric cards — the SwiftUI equivalent of Android's `WeatherContent`. |
| `OfficialAlertCard` (private) | IMD alert card — SwiftUI equivalent of Android's `OfficialAlertCard`, shown when `viewState.hasOfficialAlert`. |
| `WeatherMetricCard`, `WeatherStatusPill`, `WeatherInfoRow` | Small reusable building blocks for the metrics grid, mirroring Android's `MetricCard`/`WeatherPill`/`WeatherDetailRow`. |
| `WeatherLoadingCard`, `WeatherMessageCard` | Loading and error/empty states. |
| `WeatherBackground` | Day/night gradient background, SwiftUI equivalent of Android's `Modifier.weatherBackground`. |

## Required Info.plist keys

`iosApp/iosApp/Info.plist` must contain a location usage description
(`NSLocationWhenInUseUsageDescription`) for `requestWhenInUseAuthorization()` to succeed — without
it, iOS silently denies the permission prompt.

Continue to [07 — End-to-End Request Flow](07-end-to-end-request-flow.md).
