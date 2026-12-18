# WeatherApp

A Kotlin Multiplatform (KMP) weather app: one shared Kotlin module drives both the Android app
(Jetpack Compose) and the iOS app (SwiftUI). Weather data comes from the
[Open-Meteo](https://open-meteo.com/) API; in India, an additional IMD (India Meteorological
Department) district-warning overlay is merged in when the device location falls inside a known
district.

## Start here (architecture & code-flow graphs)

This README is the **entry point** for any future work, question, or implementation task on this
project. Don't re-explore the whole repo from scratch — find the relevant doc below first, it
already maps the exact files, responsibilities and call order for that area.

| If you're working on / asking about...                                   | Read this doc |
|----------------------------------------------------------------------------|----------------|
| Module layout, KMP targets, what lives where                              | [`docs/architecture/01-module-overview.md`](docs/architecture/01-module-overview.md) |
| Koin dependency injection, how objects get wired/constructed               | [`docs/architecture/02-dependency-injection.md`](docs/architecture/02-dependency-injection.md) |
| Networking, backends (Open-Meteo / IMD), repository, raw -> domain data flow | [`docs/architecture/03-data-layer.md`](docs/architecture/03-data-layer.md) |
| Use cases, converters, `WeatherViewState`, `LocationContext`, IMD matching logic | [`docs/architecture/04-domain-layer.md`](docs/architecture/04-domain-layer.md) |
| Android screen: permissions, location, Compose UI, ViewModel wiring        | [`docs/architecture/05-presentation-android.md`](docs/architecture/05-presentation-android.md) |
| iOS screen: Core Location, SwiftUI, bridging shared `WeatherViewModel`     | [`docs/architecture/06-presentation-ios.md`](docs/architecture/06-presentation-ios.md) |
| The full user-facing flow end to end, on both platforms, as one diagram    | [`docs/architecture/07-end-to-end-request-flow.md`](docs/architecture/07-end-to-end-request-flow.md) |
| Gradle/CocoaPods/Xcode build wiring, how KMP changes reach Xcode, known gotchas | [`docs/architecture/08-build-and-tooling.md`](docs/architecture/08-build-and-tooling.md) |
| IMD district-alerts feature background (original planning docs)           | [`docs/imd-alerts-flow-context.md`](docs/imd-alerts-flow-context.md), [`docs/imd-alerts-implementation-plan.md`](docs/imd-alerts-implementation-plan.md), [`docs/imd-alerts-execution-plan.md`](docs/imd-alerts-execution-plan.md) |

Each doc under `docs/architecture/` is self-contained: a Mermaid diagram plus a short reference
table of exact file paths and what each file does, so you can jump straight to the right source
file instead of grepping the whole repository.

## High-level architecture

```mermaid
flowchart TB
    subgraph Android["androidApp (Jetpack Compose)"]
        AUI["WeatherScreen.kt<br/>(Compose UI + location permission)"]
        AVM["AndroidWeatherViewModel<br/>(extends BaseViewModel)"]
        AUI --> AVM
    end

    subgraph iOS["iosApp (SwiftUI)"]
        IUI["ContentView.swift<br/>(SwiftUI + LocationProvider)"]
        IVM["IOSWeatherViewModel<br/>(ObservableObject wrapper)"]
        IUI --> IVM
    end

    subgraph Shared["shared (Kotlin Multiplatform module)"]
        SVM["WeatherViewModel<br/>(presentation)"]
        UC["WeatherUseCase<br/>(domain)"]
        CONV["WeatherViewStateConverter<br/>(domain)"]
        REPO["WeatherRepositoryImpl<br/>(data)"]
        WFETCH["WeatherApiFetcher -> WeatherBackendImpl<br/>(Open-Meteo)"]
        IFETCH["ImdAlertsFetcher -> ImdAlertsBackendImpl<br/>(IMD district warnings)"]
        MATCH["ImdDistrictMatcher + ImdWarningMapper"]
        KOIN["Koin DI graph<br/>(initKoin / sharedModules)"]

        SVM --> UC --> CONV
        UC --> REPO
        REPO --> WFETCH
        REPO --> IFETCH
        REPO --> MATCH
        KOIN -.builds.-> SVM
        KOIN -.builds.-> UC
        KOIN -.builds.-> REPO
    end

    AVM --> SVM
    IVM --> SVM
    WFETCH -->|HTTPS GET| OpenMeteo[("api.open-meteo.com")]
    IFETCH -->|HTTPS GET| IMD[("api.imd.gov.in")]
```

- **`shared`**: Kotlin Multiplatform module (`shared/src/commonMain`, `androidMain`, `iosMain`).
  Contains all networking, business logic, state conversion, and the shared `WeatherViewModel`.
  Compiled for Android as a regular JVM/Android library, and for iOS as a CocoaPods-distributed
  `shared.xcframework`.
- **`androidApp`**: thin Android layer — Compose UI, Android `BaseViewModel`/Koin `viewModel {}`
  wrapper around the shared view model, Android-specific location fetching (`LocationManager` +
  `Geocoder`).
- **`iosApp`**: thin iOS layer (Xcode project + CocoaPods workspace) — SwiftUI UI, Core Location
  wrapper (`LocationProvider`), and `IOSWeatherViewModel` that bridges the shared Kotlin
  `StateFlow` into a SwiftUI `@Published` property.

## Core conventions worth knowing before changing code

- **Single shared `WeatherViewModel`** instance (Koin `single {}`) is used from *both* platforms;
  platform code never duplicates business logic, only platform plumbing (permissions, location,
  UI).
- **Coroutine scope is injected, not owned**, via the `CoroutineScoped` interface
  (`SharedViewModel` implements it). Android's `BaseViewModel.init` swaps in `viewModelScope`;
  iOS keeps whatever `CoroutineScope` Koin constructed it with (see
  [`02-dependency-injection.md`](docs/architecture/02-dependency-injection.md)).
- **`ResponseState<T>`** (`Loading` / `Success` / `Error`) is the uniform wrapper every screen
  observes; **`Converter<T, R>`** + the `mapper`/`onError`/`startFlow` `Flow` extensions
  (`base/flow/FlowExtension.kt`) are the standard way data is transformed and errors are caught in
  this codebase — reuse this pattern for new features instead of inventing a new one.
- **IMD alerts are optional and additive**: `ImdAlertsConfig.canFetch` is `false` until an API key
  is supplied, so the app runs fully functional on Open-Meteo data alone with alerts silently
  absent (see [`03-data-layer.md`](docs/architecture/03-data-layer.md)).

## Quick build/run reference

Full detail, including the CocoaPods/Xcode sync mechanism and known Gradle-wrapper/simulator
gotchas, is in [`docs/architecture/08-build-and-tooling.md`](docs/architecture/08-build-and-tooling.md).

- Android: open the project in Android Studio and run the `androidApp` configuration, or
  `./gradlew :androidApp:assembleDebug`.
- iOS: open `iosApp/iosApp.xcworkspace` (never the bare `.xcodeproj`) in Xcode and run. Xcode's
  `[CP-User] Build shared` phase runs `:shared:syncFramework` automatically on every build.
