import SwiftUI
import shared

struct ContentView: View {
    @StateObject var viewModel: IOSWeatherViewModel
    @StateObject private var locationProvider = LocationProvider()

    var body: some View {
        VStack {
            if let locationError = locationProvider.errorMessage {
                Text("Error: \(locationError)")
                    .foregroundColor(.red)
            } else {
                switch viewModel.state {
                case is ResponseStateLoading<WeatherViewState>:
                    ProgressView("Loading...")

                case let success as ResponseStateSuccess<WeatherViewState>:
                    if let weather = success.data {
                        Text("Location: \(weather.location)")
                            .font(.subheadline)
                        Text("Temperature: \(weather.temperature) \(weather.temperatureUnit)")
                            .font(.title2)
                        Text("Wind Speed: \(weather.windSpeed) \(weather.windSpeedUnit)")
                            .font(.subheadline)
                    } else {
                        Text("No weather data available")
                    }

                case let error as ResponseStateError<WeatherViewState>:
                    Text("Error: \(error.message ?? "Unknown error")")
                        .foregroundColor(.red)

                default:
                    Text("Idle")
                        .foregroundColor(.gray)
                }
            }
        }
        .padding()
        .onAppear {
            locationProvider.onLocation = { coordinate in
                viewModel.getWeather(
                    lat: coordinate.latitude,
                    lon: coordinate.longitude
                )
            }
            locationProvider.requestLocation()
        }
    }
}
