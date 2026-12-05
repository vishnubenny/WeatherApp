import Combine
import CoreLocation
import Foundation
import shared

final class LocationProvider: NSObject, ObservableObject, CLLocationManagerDelegate {
    @Published var errorMessage: String?
    @Published var placeName: String?

    var onLocationContext: ((LocationContext) -> Void)?

    private let locationManager = CLLocationManager()
    private let geocoder = CLGeocoder()

    override init() {
        super.init()
        locationManager.delegate = self
        locationManager.desiredAccuracy = kCLLocationAccuracyKilometer
    }

    func requestLocation() {
        errorMessage = nil
        placeName = nil

        switch locationManager.authorizationStatus {
        case .notDetermined:
            locationManager.requestWhenInUseAuthorization()
        case .authorizedAlways, .authorizedWhenInUse:
            locationManager.requestLocation()
        case .denied, .restricted:
            errorMessage = "Location permission is required to show weather for your area."
        @unknown default:
            errorMessage = "Unable to check location permission."
        }
    }

    func locationManagerDidChangeAuthorization(_ manager: CLLocationManager) {
        switch manager.authorizationStatus {
        case .authorizedAlways, .authorizedWhenInUse:
            manager.requestLocation()
        case .denied, .restricted:
            errorMessage = "Location permission is required to show weather for your area."
        case .notDetermined:
            break
        @unknown default:
            errorMessage = "Unable to check location permission."
        }
    }

    func locationManager(_ manager: CLLocationManager, didUpdateLocations locations: [CLLocation]) {
        guard let location = locations.last else {
            errorMessage = "Unable to get your current location."
            return
        }

        errorMessage = nil
        updateLocationContext(for: location)
    }

    func locationManager(_ manager: CLLocationManager, didFailWithError error: Error) {
        errorMessage = error.localizedDescription
    }

    private func updateLocationContext(for location: CLLocation) {
        geocoder.reverseGeocodeLocation(location) { [weak self] placemarks, _ in
            guard let self else { return }
            guard let placemark = placemarks?.first else {
                let locationContext = LocationContext(
                    latitude: location.coordinate.latitude,
                    longitude: location.coordinate.longitude,
                    district: nil,
                    state: nil,
                    country: nil,
                    displayName: nil
                )
                DispatchQueue.main.async {
                    self.onLocationContext?(locationContext)
                }
                return
            }

            let parts = [
                placemark.subLocality,
                placemark.locality,
                placemark.administrativeArea,
                placemark.country
            ]
                .compactMap { $0 }
                .reduce(into: [String]()) { result, part in
                    if !result.contains(part) {
                        result.append(part)
                    }
                }

            let displayName = parts.joined(separator: ", ")
            let locationContext = LocationContext(
                latitude: location.coordinate.latitude,
                longitude: location.coordinate.longitude,
                district: placemark.subAdministrativeArea ?? placemark.locality,
                state: placemark.administrativeArea,
                country: placemark.country,
                displayName: displayName
            )

            DispatchQueue.main.async {
                self.placeName = displayName.isEmpty ? nil : displayName
                self.onLocationContext?(locationContext)
            }
        }
    }
}
