import SwiftUI
import shared

struct ContentView: View {
    @StateObject var viewModel: IOSWeatherViewModel
    @StateObject private var locationProvider = LocationProvider()

    var body: some View {
        ZStack {
            WeatherBackground(isDay: currentWeather?.isDay ?? true)
                .ignoresSafeArea()

            ScrollView {
                VStack(alignment: .leading, spacing: 14) {
                    Text("Current weather")
                        .font(.headline)
                        .fontWeight(.semibold)
                        .foregroundColor(.white.opacity(0.88))
                    Text(locationProvider.placeName ?? "Finding your area")
                        .font(.title2)
                        .fontWeight(.bold)
                        .foregroundColor(.white)

                    if let locationError = locationProvider.errorMessage {
                        MessageCard(message: locationError)
                    } else {
                        switch viewModel.state {
                        case is ResponseStateLoading<WeatherViewState>:
                            LoadingCard()

                        case let success as ResponseStateSuccess<WeatherViewState>:
                            if let weather = success.data {
                                WeatherDashboard(weather: weather)
                            } else {
                                MessageCard(message: "No weather data available")
                            }

                        case let error as ResponseStateError<WeatherViewState>:
                            MessageCard(message: error.message ?? "Unknown error")

                        default:
                            LoadingCard()
                        }
                    }
                }
                .padding(20)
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

    private var currentWeather: WeatherViewState? {
        guard let success = viewModel.state as? ResponseStateSuccess<WeatherViewState> else {
            return nil
        }
        return success.data
    }
}

private struct WeatherDashboard: View {
    let weather: WeatherViewState

    var body: some View {
        VStack(spacing: 14) {
            VStack(alignment: .leading, spacing: 18) {
                HStack(alignment: .center, spacing: 12) {
                    Text(weather.conditionSymbol)
                        .font(.system(size: 54))
                        .frame(width: 68, height: 68)

                    VStack(alignment: .leading, spacing: 4) {
                        Text(weather.conditionTitle)
                            .font(.title2)
                            .fontWeight(.bold)
                            .foregroundColor(Color(red: 0.09, green: 0.13, blue: 0.2))
                        Text(weather.conditionDescription)
                            .font(.subheadline)
                            .foregroundColor(Color(red: 0.31, green: 0.38, blue: 0.44))
                    }
                }

                HStack(spacing: 8) {
                    WeatherPill(text: weather.updateSummaryLabel)
                    WeatherPill(text: weather.sampleIntervalLabel)
                }

                HStack(alignment: .firstTextBaseline, spacing: 4) {
                    Text(weather.temperature)
                        .font(.system(size: 76, weight: .bold, design: .rounded))
                        .foregroundColor(Color(red: 0.07, green: 0.09, blue: 0.14))
                    Text(weather.temperatureUnit)
                        .font(.title2)
                        .fontWeight(.semibold)
                        .foregroundColor(Color(red: 0.19, green: 0.26, blue: 0.34))
                }
            }
            .padding(22)
            .background(.white.opacity(0.94))
            .clipShape(RoundedRectangle(cornerRadius: 8, style: .continuous))
            .shadow(color: .black.opacity(0.12), radius: 18, x: 0, y: 10)

            if weather.hasOfficialAlert {
                OfficialAlertCard(weather: weather)
            }

            HStack(spacing: 12) {
                MetricTile(
                    label: "Wind",
                    value: "\(weather.windSpeed) \(weather.windSpeedUnit)",
                    footer: "\(weather.windDirectionLabel) · \(weather.windDirection)\(weather.windDirectionUnit)"
                )
                MetricTile(
                    label: "Light",
                    value: weather.dayPeriodLabel,
                    footer: "Code \(weather.weatherCode)"
                )
            }

            HStack(spacing: 12) {
                MetricTile(
                    label: "Elevation",
                    value: "\(weather.elevation) \(weather.elevationUnit)",
                    footer: "Above sea level"
                )
                MetricTile(
                    label: "Condition",
                    value: weather.conditionTitle,
                    footer: weather.dayPeriodLabel
                )
            }
        }
    }
}

private struct OfficialAlertCard: View {
    let weather: WeatherViewState

    private var severityColor: Color {
        switch weather.officialAlertSeverity {
        case "Warning":
            return Color(red: 0.73, green: 0.11, blue: 0.11)
        case "Alert":
            return Color(red: 0.76, green: 0.26, blue: 0.05)
        default:
            return Color(red: 0.71, green: 0.33, blue: 0.04)
        }
    }

    private var surfaceColor: Color {
        switch weather.officialAlertSeverity {
        case "Warning":
            return Color(red: 0.996, green: 0.886, blue: 0.886)
        case "Alert":
            return Color(red: 1.0, green: 0.929, blue: 0.835)
        default:
            return Color(red: 0.996, green: 0.953, blue: 0.78)
        }
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            Text(weather.officialAlertSeverity ?? "Official warning")
                .font(.caption)
                .fontWeight(.bold)
                .foregroundColor(severityColor)
            Text(weather.officialAlertTitle ?? "Official weather warning")
                .font(.title3)
                .fontWeight(.bold)
                .foregroundColor(Color(red: 0.09, green: 0.13, blue: 0.2))
            if let summary = weather.officialAlertSummary {
                Text(summary)
                    .font(.subheadline)
                    .foregroundColor(Color(red: 0.31, green: 0.38, blue: 0.44))
            }
            if let source = weather.officialAlertSourceLabel {
                WeatherInfoRow(label: "Source", value: source)
            }
            if let issued = weather.officialAlertIssuedAt {
                WeatherInfoRow(label: "Issued", value: issued)
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(18)
        .background(surfaceColor)
        .clipShape(RoundedRectangle(cornerRadius: 8, style: .continuous))
    }
}

private struct WeatherPill: View {
    let text: String

    var body: some View {
        Text(text)
            .font(.caption)
            .fontWeight(.semibold)
            .foregroundColor(Color(red: 0.14, green: 0.27, blue: 0.33))
            .padding(.horizontal, 12)
            .padding(.vertical, 8)
            .background(Color(red: 0.94, green: 0.97, blue: 0.98))
            .clipShape(RoundedRectangle(cornerRadius: 8, style: .continuous))
            .lineLimit(1)
            .minimumScaleFactor(0.78)
    }
}

private struct WeatherInfoRow: View {
    let label: String
    let value: String

    var body: some View {
        HStack {
            Text(label)
                .font(.subheadline)
                .foregroundColor(Color(red: 0.39, green: 0.45, blue: 0.55))
            Spacer(minLength: 12)
            Text(value)
                .font(.subheadline)
                .fontWeight(.semibold)
                .foregroundColor(Color(red: 0.12, green: 0.16, blue: 0.22))
                .multilineTextAlignment(.trailing)
        }
    }
}

private struct MetricTile: View {
    let label: String
    let value: String
    let footer: String

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            Text(label)
                .font(.caption)
                .fontWeight(.semibold)
                .foregroundColor(Color(red: 0.39, green: 0.45, blue: 0.55))
            Text(value)
                .font(.headline)
                .fontWeight(.bold)
                .foregroundColor(Color(red: 0.09, green: 0.13, blue: 0.2))
                .lineLimit(2)
                .minimumScaleFactor(0.78)
            Text(footer)
                .font(.caption)
                .foregroundColor(Color(red: 0.31, green: 0.38, blue: 0.44))
                .lineLimit(2)
                .minimumScaleFactor(0.78)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(16)
        .background(.white.opacity(0.9))
        .clipShape(RoundedRectangle(cornerRadius: 8, style: .continuous))
    }
}

private struct LoadingCard: View {
    var body: some View {
        VStack(spacing: 14) {
            ProgressView()
                .tint(.white)
            Text("Finding local weather")
                .font(.headline)
                .foregroundColor(.white)
        }
        .frame(maxWidth: .infinity, minHeight: 220)
    }
}

private struct MessageCard: View {
    let message: String

    var body: some View {
        Text(message)
            .font(.body)
            .fontWeight(.semibold)
            .foregroundColor(Color(red: 0.6, green: 0.2, blue: 0.07))
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(20)
            .background(.white.opacity(0.94))
            .clipShape(RoundedRectangle(cornerRadius: 8, style: .continuous))
    }
}

private struct WeatherBackground: View {
    let isDay: Bool

    var body: some View {
        LinearGradient(
            colors: isDay
                ? [
                    Color(red: 0.17, green: 0.55, blue: 0.62),
                    Color(red: 0.95, green: 0.7, blue: 0.29),
                    Color(red: 0.97, green: 0.96, blue: 0.91)
                ]
                : [
                    Color(red: 0.12, green: 0.15, blue: 0.27),
                    Color(red: 0.36, green: 0.24, blue: 0.45),
                    Color(red: 0.06, green: 0.09, blue: 0.16)
                ],
            startPoint: .top,
            endPoint: .bottom
        )
    }
}
