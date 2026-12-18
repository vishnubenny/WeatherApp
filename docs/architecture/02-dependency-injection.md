# 02 — Dependency Injection (Koin)

Back to [main README](../../README.md) · Previous: [01 — Module Overview](01-module-overview.md)

The app uses [Koin](https://insert-koin.io/) for dependency injection, with one **shared** Koin
graph that both platforms start, plus a small platform-only module on Android for the
platform `ViewModel` wrapper.

## Startup & module graph

```mermaid
flowchart TB
    subgraph AndroidStart["Android startup"]
        AppOnCreate["App.onCreate()<br/>(androidApp/base/App.kt)"]
    end
    subgraph IosStart["iOS startup"]
        IosAppInit["iOSApp.init()<br/>(iosApp/iOSApp.swift)"]
    end

    AppOnCreate -->|initKoin(appDeclaration = androidContext(this), platformModules = appModules)| InitKoin
    IosAppInit -->|KoinIosKt.doInitKoinIos(extraModules: [])| InitKoinIos["initKoinIos()<br/>(iosMain/base/di/KoinIos.kt)"]
    InitKoinIos --> InitKoin["initKoin()<br/>(commonMain/base/di/initKoin.kt)"]

    InitKoin -->|modules()| SharedModules["sharedModules<br/>= [networkModule, weatherModule]"]
    InitKoin -->|modules()| PlatformModules["platformModules<br/>(Android: appModules, iOS: none)"]

    SharedModules --> WeatherModule["weatherModule<br/>(presentation/di/weatherModule.kt)"]
    PlatformModules --> AppWeatherModule["appWeatherModule<br/>(androidApp only)"]

    WeatherModule --> SharedVM["single WeatherViewModel"]
    AppWeatherModule --> AndroidVM["viewModel AndroidWeatherViewModel"]
    AndroidVM -->|get shared instance| SharedVM
```

### Key files

| File | Role |
|---|---|
| `shared/.../base/di/initKoin.kt` | `startKoin { modules(*sharedModules, *platformModules) }` — the single real Koin bootstrap function, used by both platforms. |
| `shared/.../base/di/sharedModules.kt` | `val sharedModules = listOf(networkModule, weatherModule)` — modules present on every platform. |
| `shared/.../base/di/networkModule.kt` | Binds `single { MainScope() }` (the default `CoroutineScope` used to construct `WeatherViewModel`) and the Ktor `HttpClient` (via platform `createHttpClient()` actual). |
| `shared/.../weather/presentation/di/weatherModule.kt` | Binds the entire weather feature graph (see table below). |
| `shared/.../base/di/KoinInterop.kt` | `KoinInterop : KoinComponent` — a Swift-callable singleton used **only from iOS** (`KoinInterop().getWeatherViewModel()`), since Swift can't call Koin's `get()` directly. |
| `shared/src/iosMain/.../base/di/KoinIos.kt` | `initKoinIos()` — thin iOS-only wrapper calling `initKoin(platformModules = extraModules)`; exposed to Swift as `KoinIosKt.doInitKoinIos(extraModules:)`. |
| `androidApp/.../base/di/appModules.kt` | `val appModules = listOf(appWeatherModule)` — Android-only modules, passed as `platformModules` into `initKoin`. |
| `androidApp/.../wather/presentation/di/weatherModule.kt` | `val appWeatherModule = module { viewModel { AndroidWeatherViewModel(get()) } }` — uses Koin's Android `viewModel {}` DSL so Compose can fetch it with `koinViewModel()`. |
| `androidApp/.../base/App.kt` | Calls `initKoin(appDeclaration = { androidContext(this@App) }, platformModules = appModules)` in `Application.onCreate()`. |
| `iosApp/iosApp/iOSApp.swift` | Calls `KoinIosKt.doInitKoinIos(extraModules: [])` in the `@main` struct's `init()`, then manually constructs `KoinInterop().getWeatherViewModel()` and wraps it in `IOSWeatherViewModel`. |

### `weatherModule` bindings (all `single {}`, i.e. app-wide singletons)

```mermaid
flowchart LR
    HttpClient(("HttpClient<br/>(networkModule)"))
    WeatherBackendImpl --> HttpClient
    ImdAlertsBackendImpl --> HttpClient
    ImdAlertsBackendImpl --> ImdAlertsConfig
    WeatherApiFetcher --> WeatherBackendImpl
    ImdAlertsFetcher --> ImdAlertsBackendImpl
    WeatherRepositoryImpl --> WeatherApiFetcher
    WeatherRepositoryImpl --> ImdAlertsFetcher
    WeatherRepositoryImpl --> ImdDistrictMatcher
    WeatherRepositoryImpl --> ImdWarningMapper
    WeatherUseCase --> WeatherRepositoryImpl
    WeatherUseCase --> WeatherViewStateConverter
    WeatherViewModel --> WeatherUseCase
    WeatherViewModel -->|"get() -> MainScope() single"| MainScopeBean["MainScope()<br/>(networkModule.kt)"]
```

> **Gotcha:** `single { WeatherViewModel(get(), get()) }` resolves its second constructor argument
> (`CoroutineScope`) to the app-wide `single { MainScope() }` bean declared in `networkModule.kt`.
> That `MainScope()` instance is **not lifecycle-aware** — on Android it is immediately replaced
> (see below), but on iOS it is the scope used for the lifetime of the app process.

## Coroutine scope injection pattern

This is the trickiest part of the DI graph and is **not** ordinary constructor injection — it is
a mutable "scope swap" via the `CoroutineScoped` interface.

```mermaid
sequenceDiagram
    participant Koin
    participant WVM as WeatherViewModel (SharedViewModel)
    participant AVM as AndroidWeatherViewModel (BaseViewModel)
    participant Compose as koinViewModel() in WeatherScreen

    Koin->>WVM: single { WeatherViewModel(get(), get()) }<br/>constructs with the single { MainScope() } bean
    Note over WVM: SharedViewModel implements CoroutineScoped<br/>(scope() / setScope())

    Compose->>Koin: koinViewModel() resolves AndroidWeatherViewModel
    Koin->>AVM: viewModel { AndroidWeatherViewModel(get()) }<br/>get() resolves the SAME singleton WeatherViewModel
    AVM->>AVM: BaseViewModel.init { coroutineScoped?.setScope(viewModelScope) }
    AVM->>WVM: setScope(viewModelScope)
    Note over WVM: From now on, WeatherViewModel.scope()<br/>returns the Activity-lifecycle-aware viewModelScope

    Note over WVM,Compose: On iOS there is no BaseViewModel subclass,<br/>so WeatherViewModel keeps whatever scope Koin<br/>originally constructed it with (see 06-presentation-ios.md)
```

- `CoroutineScoped` (`base/viewmodel/CoroutineScoped.kt`) declares `setScope` / `scope()`.
- `SharedViewModel` (`base/viewmodel/SharedViewModel.kt`) is the open base class `WeatherViewModel`
  extends; it implements `CoroutineScoped` over a mutable `private var scope`.
- `BaseViewModel` (Android-only, `shared/src/androidMain/.../base/BaseViewModel.kt`) is an
  `androidx.lifecycle.ViewModel` whose `init` block calls `coroutineScoped?.setScope(viewModelScope)`
  — i.e. **Android re-parents the shared view model's coroutine scope to the Android
  `ViewModelStore` lifecycle** the first time `AndroidWeatherViewModel` is constructed.
- There is **no iOS equivalent re-parenting** today: `IOSWeatherViewModel` does not call
  `setScope`, so the scope used on iOS stays the app-wide `single { MainScope() }` bean for the
  lifetime of the process.

## Adding a new injectable type — checklist

1. Add the interface (if any) under `data/backend` or `domain`, and the implementation under
   `data/impl` or `domain/...`, following the existing interface/impl split.
2. Add a `single { ... }` (or `single<InterfaceType> { ImplType(get(), ...) }`) line to
   `shared/.../weather/presentation/di/weatherModule.kt` (or create a new `*Module.kt` + add it to
   `sharedModules.kt` if it's a new feature area entirely).
3. If the type must be reachable from Swift directly (rare — normally you go through the shared
   `WeatherViewModel`), add a accessor function to `KoinInterop.kt`.
4. If it's Android-only UI state, add it to `androidApp/.../presentation/di/weatherModule.kt` and
   list it in `appModules.kt`.

Continue to [03 — Data Layer](03-data-layer.md).
