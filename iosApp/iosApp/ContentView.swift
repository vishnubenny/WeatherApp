import SwiftUI
import shared

struct ContentView: View {
    @StateObject var viewModel: IOSWeatherViewModel
    @StateObject private var locationProvider = LocationProvider()

    private var currentWeather: WeatherViewState? {
        guard let success = viewModel.state as? ResponseStateSuccess<WeatherViewState> else {
            return nil
        }
        return success.data
    }

    var body: some View {
        ZStack {
            WeatherBackground(isDay: currentWeather?.isDay ?? true)
                .ignoresSafeArea()

            ScrollView {
                VStack(alignment: .leading, spacing: 22) {
                    locationHeader
                    weatherContent
                }
                .padding(.horizontal, 20)
                .padding(.top, 16)
                .padding(.bottom, 32)
            }
            .refreshable {
                locationProvider.requestLocation()
            }
        }
        .onAppear {
            locationProvider.onLocationContext = { locationContext in
                viewModel.getWeather(locationContext: locationContext)
            }
            locationProvider.requestLocation()
        }
    }

    private var locationHeader: some View {
        HStack(spacing: 12) {
            Image(systemName: "location.fill")
                .font(.system(size: 16, weight: .semibold))
                .foregroundColor(.accentColor)
                .frame(width: 42, height: 42)
                .background(.regularMaterial, in: Circle())
                .accessibilityHidden(true)

            VStack(alignment: .leading, spacing: 3) {
                Text("Current weather")
                    .font(.subheadline)
                    .foregroundColor(.secondary)
                Text(locationProvider.placeName ?? "Finding your area")
                    .font(.headline)
                    .fontWeight(.semibold)
                    .foregroundColor(.primary)
                    .lineLimit(2)
                    .minimumScaleFactor(0.85)
            }

            Spacer(minLength: 8)

            Button {
                locationProvider.requestLocation()
            } label: {
                Image(systemName: "arrow.clockwise")
                    .font(.system(size: 16, weight: .semibold))
                    .frame(width: 42, height: 42)
            }
            .buttonStyle(.bordered)
            .clipShape(Circle())
            .accessibilityLabel("Refresh weather")
        }
    }

    @ViewBuilder
    private var weatherContent: some View {
        if let locationError = locationProvider.errorMessage {
            WeatherMessageCard(
                title: "Location unavailable",
                message: locationError,
                symbol: "location.slash.fill",
                action: locationProvider.requestLocation
            )
        } else {
            switch viewModel.state {
            case is ResponseStateLoading<WeatherViewState>:
                WeatherLoadingCard()

            case let success as ResponseStateSuccess<WeatherViewState>:
                if let weather = success.data {
                    WeatherDashboard(weather: weather)
                } else {
                    WeatherMessageCard(
                        title: "Weather unavailable",
                        message: "No weather data is available right now.",
                        symbol: "cloud.slash.fill",
                        action: locationProvider.requestLocation
                    )
                }

            case let error as ResponseStateError<WeatherViewState>:
                WeatherMessageCard(
                    title: "Weather unavailable",
                    message: error.message ?? "Something went wrong while loading the weather.",
                    symbol: "exclamationmark cloud.fill",
                    action: locationProvider.requestLocation
                )

            default:
                WeatherLoadingCard()
            }
        }
    }
}

private struct WeatherDashboard: View {
    let weather: WeatherViewState

    private let columns = [
        GridItem(.flexible(), spacing: 12),
        GridItem(.flexible(), spacing: 12)
    ]

    var body: some View {
        VStack(spacing: 16) {
            currentConditions

            if weather.hasOfficialAlert {
                OfficialAlertCard(weather: weather)
            }

            LazyVGrid(columns: columns, spacing: 12) {
                WeatherMetricCard(
                    label: "Wind",
                    value: "\(weather.windSpeed) \(weather.windSpeedUnit)",
                    detail: "\(weather.windDirectionLabel) · \(weather.windDirection)\(weather.windDirectionUnit)",
                    symbol: "wind"
                )
                WeatherMetricCard(
                    label: "Light",
                    value: weather.dayPeriodLabel,
                    detail: "Code \(weather.weatherCode)",
                    symbol: weather.isDay ? "sun.max.fill" : "moon.stars.fill"
                )
                WeatherMetricCard(
                    label: "Elevation",
                    value: "\(weather.elevation) \(weather.elevationUnit)",
                    detail: "Above sea level",
                    symbol: "mountain.2.fill"
                )
                WeatherMetricCard(
                    label: "Condition",
                    value: weather.conditionTitle,
                    detail: weather.dayPeriodLabel,
                    symbol: "cloud.fill"
                )
            }
        }
    }

    private var currentConditions: some View {
        VStack(alignment: .leading, spacing: 20) {
            HStack(alignment: .top, spacing: 12) {
                VStack(alignment: .leading, spacing: 6) {
                    Text(weather.conditionTitle)
                        .font(.title2.weight(.bold))
                        .foregroundColor(.primary)
                    Text(weather.conditionDescription)
                        .font(.subheadline)
                        .foregroundColor(.secondary)
                        .fixedSize(horizontal: false, vertical: true)
                }

                Spacer(minLength: 4)

                Text(weather.conditionSymbol)
                    .font(.system(size: 52))
                    .accessibilityHidden(true)
            }

            HStack(alignment: .firstTextBaseline, spacing: 5) {
                Text(weather.temperature)
                    .font(.system(size: 76, weight: .semibold, design: .rounded))
                    .tracking(-3)
                    .foregroundColor(.primary)
                    .lineLimit(1)
                    .minimumScaleFactor(0.7)
                Text(weather.temperatureUnit)
                    .font(.title2.weight(.medium))
                    .foregroundColor(.secondary)
            }
            .accessibilityElement(children: .combine)
            .accessibilityLabel("Temperature \(weather.temperature) \(weather.temperatureUnit)")

            ViewThatFits(in: .horizontal) {
                HStack(spacing: 8) {
                    WeatherStatusPill(text: weather.updateSummaryLabel, symbol: "clock")
                    WeatherStatusPill(text: weather.sampleIntervalLabel, symbol: "timer")
                }

                VStack(alignment: .leading, spacing: 8) {
                    WeatherStatusPill(text: weather.updateSummaryLabel, symbol: "clock")
                    WeatherStatusPill(text: weather.sampleIntervalLabel, symbol: "timer")
                }
            }
        }
        .padding(22)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(.regularMaterial, in: RoundedRectangle(cornerRadius: 26, style: .continuous))
        .overlay {
            RoundedRectangle(cornerRadius: 26, style: .continuous)
                .stroke(Color.primary.opacity(0.06), lineWidth: 1)
        }
        .shadow(color: .black.opacity(0.06), radius: 16, x: 0, y: 8)
    }
}

private struct OfficialAlertCard: View {
    let weather: WeatherViewState

    private var severityColor: Color {
        switch weather.officialAlertColorCode {
        case 4:
            return Color(red: 0.72, green: 0.12, blue: 0.16)
        case 3:
            return Color(red: 0.78, green: 0.30, blue: 0.08)
        default:
            return Color(red: 0.68, green: 0.40, blue: 0.05)
        }
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 14) {
            Label(weather.officialAlertSeverity ?? "Official warning", systemImage: "exclamationmark.triangle.fill")
                .font(.subheadline.weight(.bold))
                .foregroundColor(severityColor)

            Text(weather.officialAlertTitle ?? "Official weather warning")
                .font(.title3.weight(.bold))
                .foregroundColor(.primary)
                .fixedSize(horizontal: false, vertical: true)

            if let summary = weather.officialAlertSummary {
                Text(summary)
                    .font(.subheadline)
                    .foregroundColor(.secondary)
                    .fixedSize(horizontal: false, vertical: true)
            }

            if !weather.officialAlertDayLabels.isEmpty {
                ScrollView(.horizontal, showsIndicators: false) {
                    HStack(spacing: 8) {
                        ForEach(Array(weather.officialAlertDayLabels.enumerated()), id: \.offset) { item in
                            Text(item.element)
                                .font(.caption.weight(.semibold))
                                .foregroundColor(severityColor)
                                .padding(.horizontal, 11)
                                .padding(.vertical, 8)
                                .background(severityColor.opacity(0.10), in: Capsule())
                        }
                    }
                }
            }

            if let source = weather.officialAlertSourceLabel {
                WeatherInfoRow(label: "Source", value: source)
            }
            if let issued = weather.officialAlertIssuedAt {
                WeatherInfoRow(label: "Issued", value: issued)
            }
        }
        .padding(18)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background {
            RoundedRectangle(cornerRadius: 22, style: .continuous)
                .fill(Color(uiColor: .secondarySystemGroupedBackground))
                .overlay {
                    RoundedRectangle(cornerRadius: 22, style: .continuous)
                        .fill(severityColor.opacity(0.08))
                }
        }
        .overlay {
            RoundedRectangle(cornerRadius: 22, style: .continuous)
                .stroke(severityColor.opacity(0.24), lineWidth: 1)
        }
        .accessibilityElement(children: .combine)
    }
}

private struct WeatherMetricCard: View {
    let label: String
    let value: String
    let detail: String
    let symbol: String

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            Label(label, systemImage: symbol)
                .font(.subheadline.weight(.medium))
                .foregroundColor(.secondary)
                .lineLimit(1)
                .minimumScaleFactor(0.8)

            Text(value)
                .font(.title3.weight(.bold))
                .foregroundColor(.primary)
                .lineLimit(2)
                .minimumScaleFactor(0.75)
                .frame(maxWidth: .infinity, minHeight: 28, alignment: .leading)

            Text(detail)
                .font(.caption)
                .foregroundColor(.secondary)
                .lineLimit(2)
                .minimumScaleFactor(0.8)
        }
        .frame(maxWidth: .infinity, minHeight: 126, alignment: .leading)
        .padding(16)
        .background(Color(uiColor: .secondarySystemGroupedBackground), in: RoundedRectangle(cornerRadius: 22, style: .continuous))
        .overlay {
            RoundedRectangle(cornerRadius: 22, style: .continuous)
                .stroke(Color.primary.opacity(0.05), lineWidth: 1)
        }
    }
}

private struct WeatherStatusPill: View {
    let text: String
    let symbol: String

    var body: some View {
        Label(text, systemImage: symbol)
            .font(.caption.weight(.medium))
            .foregroundColor(.secondary)
            .lineLimit(1)
            .minimumScaleFactor(0.8)
            .padding(.horizontal, 11)
            .padding(.vertical, 8)
            .background(Color.primary.opacity(0.05), in: Capsule())
    }
}

private struct WeatherInfoRow: View {
    let label: String
    let value: String

    var body: some View {
        HStack(alignment: .firstTextBaseline, spacing: 12) {
            Text(label)
                .font(.subheadline)
                .foregroundColor(.secondary)
            Spacer(minLength: 8)
            Text(value)
                .font(.subheadline.weight(.semibold))
                .foregroundColor(.primary)
                .multilineTextAlignment(.trailing)
        }
    }
}

private struct WeatherLoadingCard: View {
    var body: some View {
        VStack(spacing: 16) {
            ProgressView()
                .controlSize(.large)
            VStack(spacing: 4) {
                Text("Finding local weather")
                    .font(.headline)
                Text("Getting the latest conditions for your area")
                    .font(.subheadline)
                    .foregroundColor(.secondary)
                    .multilineTextAlignment(.center)
            }
        }
        .frame(maxWidth: .infinity)
        .padding(28)
        .background(.regularMaterial, in: RoundedRectangle(cornerRadius: 24, style: .continuous))
    }
}

private struct WeatherMessageCard: View {
    let title: String
    let message: String
    let symbol: String
    let action: () -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 14) {
            Label(title, systemImage: symbol)
                .font(.headline)
                .foregroundColor(.primary)
            Text(message)
                .font(.subheadline)
                .foregroundColor(.secondary)
                .fixedSize(horizontal: false, vertical: true)
            Button(action: action) {
                Label("Try Again", systemImage: "arrow.clockwise")
                    .frame(maxWidth: .infinity)
            }
            .buttonStyle(.borderedProminent)
            .padding(.top, 2)
        }
        .padding(20)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(Color(uiColor: .secondarySystemGroupedBackground), in: RoundedRectangle(cornerRadius: 24, style: .continuous))
    }
}

private struct WeatherBackground: View {
    let isDay: Bool

    var body: some View {
        ZStack(alignment: .top) {
            Color(uiColor: .systemGroupedBackground)
            LinearGradient(
                colors: isDay
                    ? [Color.cyan.opacity(0.18), Color.orange.opacity(0.07), .clear]
                    : [Color.indigo.opacity(0.20), Color.purple.opacity(0.08), .clear],
                startPoint: .topLeading,
                endPoint: .bottomTrailing
            )
            .frame(height: 420)
        }
    }
}
