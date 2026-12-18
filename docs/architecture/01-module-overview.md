# 01 — Module Overview

Back to [main README](../../README.md).

## Gradle / Xcode module map

```mermaid
flowchart LR
    subgraph repo["WeatherApp repo root"]
        settings["settings.gradle.kts<br/>includes :androidApp, :shared"]
    end

    subgraph shared_mod["shared/ (KMP module)"]
        common["src/commonMain<br/>business logic, models, DI graph"]
        androidMain["src/androidMain<br/>Android actuals (Ktor CIO client, BaseViewModel)"]
        iosMain["src/iosMain<br/>iOS actuals (Ktor Darwin client, Koin/Flow iOS bridges)"]
    end

    subgraph android_mod["androidApp/ (Android application module)"]
        androidUi["Compose UI, Android ViewModel, Android Koin module"]
    end

    subgraph ios_mod["iosApp/ (Xcode project + CocoaPods workspace)"]
        iosXcode["iosApp.xcodeproj / iosApp.xcworkspace"]
        iosSwift["SwiftUI views + Swift view model/location bridge"]
        podfile["Podfile -> pod 'shared', :path => '../shared'"]
    end

    settings --> shared_mod
    settings --> android_mod
    android_mod -->|project dependency| shared_mod
    podfile -->|CocoaPods local pod| shared_mod
    iosXcode --> iosSwift
    iosSwift -->|import shared| shared_mod
```

`shared` is declared once in `shared/build.gradle.kts` with three targets: `androidTarget()`,
`iosX64()`, `iosArm64()`, `iosSimulatorArm64()`, plus a `cocoapods {}` block that publishes it as
`shared.xcframework` (framework `baseName = "shared"`). `androidApp` depends on `:shared` as an
ordinary Gradle project dependency; `iosApp` depends on it as a local CocoaPods pod declared in
`iosApp/Podfile`.

## Source layout by layer (shared module)

```
shared/src/commonMain/kotlin/com/example/weatherapp/
├── base/
│   ├── ResponseState.kt                 # Loading/Success/Error wrapper used by every screen
│   ├── api/GenericErrorConverter.kt     # Throwable -> ResponseState.Error mapping
│   ├── di/                              # Koin wiring (see 02-dependency-injection.md)
│   ├── flow/                            # Converter interface + Flow extensions (mapper/onError/startFlow)
│   ├── network/HttpClientProvider.kt    # expect fun createHttpClient()
│   └── viewmodel/                       # CoroutineScoped + SharedViewModel base class
└── weather/
    ├── data/
    │   ├── backend/                     # WeatherBackend, ImdAlertsBackend interfaces
    │   ├── impl/                        # WeatherBackendImpl, ImdAlertsBackendImpl, WeatherRepositoryImpl
    │   ├── fetcher/                     # WeatherApiFetcher, ImdAlertsFetcher (thin Flow/suspend wrappers)
    │   ├── imd/ImdAlertsConfig.kt        # API key + enabled flag gate for IMD calls
    │   ├── model/                       # Wire models: WeatherResponse, CurrentWeather(Units), WeatherReport,
    │   │                                 #   ImdDistrictWarningRecord, ImdAlertSummary
    │   └── repository/WeatherRepository.kt
    ├── domain/
    │   ├── converter/WeatherViewStateConverter.kt  # WeatherReport -> ResponseState<WeatherViewState>
    │   ├── imd/                          # ImdDistrictMatcher, ImdWarningMapper (business rules for alerts)
    │   ├── model/                        # LocationContext, WeatherViewState (platform-agnostic view state)
    │   └── usecase/WeatherUseCase.kt      # Orchestrates repository -> converter -> error/loading wrapping
    └── presentation/
        ├── WeatherViewModel.kt           # Shared view model used by BOTH Android and iOS
        └── di/weatherModule.kt           # Koin bindings for this feature
```

```
shared/src/androidMain/kotlin/com/example/weatherapp/
├── Platform.android.kt                              # actual Platform
├── base/BaseViewModel.kt                             # AndroidX ViewModel that injects viewModelScope
└── base/network/HttpClientProvider.android.kt        # actual createHttpClient() -> Ktor CIO engine
```

```
shared/src/iosMain/kotlin/com/example/weatherapp/
├── Platform.ios.kt
├── base/di/KoinIos.kt                                 # doInitKoinIos(), called from Swift at app launch
├── base/flow/FlowInterop.kt                           # watchIOS(): collects a StateFlow from Swift
└── base/network/HttpClientProvider.ios.kt             # actual createHttpClient() -> Ktor Darwin engine
```

## Source layout — platform apps

```
androidApp/src/main/java/com/example/weatherapp/
├── android/MainActivity.kt                                      # sets Compose content -> WeatherScreen()
├── base/App.kt                                                  # Application.onCreate() -> initKoin(...)
├── base/di/appModules.kt                                        # Android-only Koin modules list
└── wather/presentation/                                          # NOTE: "wather" is an existing typo in the package name, kept for compatibility
    ├── AndroidWeatherViewModel.kt                                # wraps shared WeatherViewModel as a Koin viewModel
    ├── di/weatherModule.kt                                        # Koin `viewModel { AndroidWeatherViewModel(get()) }`
    └── compose/WeatherScreen.kt                                   # full screen: permissions, location, UI states
```

```
iosApp/iosApp/
├── iOSApp.swift                                  # @main entry: doInitKoinIos(), builds IOSWeatherViewModel
├── ContentView.swift                              # SwiftUI dashboard (location header, metrics, alert card)
└── weather/presentation/
    ├── IOSWeatherViewModel.swift                  # ObservableObject bridging shared WeatherViewModel
    └── LocationProvider.swift                     # CLLocationManagerDelegate + reverse geocoding -> LocationContext
```

Continue to [02 — Dependency Injection](02-dependency-injection.md).
