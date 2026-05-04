import Combine
import CoreLocation
import Foundation

final class LocationProvider: NSObject, ObservableObject, CLLocationManagerDelegate {
    @Published var errorMessage: String?
    @Published var placeName: String?

    var onLocation: ((CLLocationCoordinate2D) -> Void)?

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
        onLocation?(location.coordinate)
        updatePlaceName(for: location)
    }

    func locationManager(_ manager: CLLocationManager, didFailWithError error: Error) {
        errorMessage = error.localizedDescription
    }

    private func updatePlaceName(for location: CLLocation) {
        geocoder.reverseGeocodeLocation(location) { [weak self] placemarks, _ in
            guard let placemark = placemarks?.first else {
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

            DispatchQueue.main.async {
                self?.placeName = parts.joined(separator: ", ")
            }
        }
    }
}
