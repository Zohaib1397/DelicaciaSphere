//
//  PlaceSharing.swift
//  Delicacia Partner
//
//  Sends the driver's place while an order is on its way, also when the phone shows another app or is locked.
//

import CoreLocation
import Observation

/// It starts only from the open job, so "While using the app" is enough. iPhone shows that the location is in use.
@MainActor @Observable
final class PlaceSharing: NSObject, CLLocationManagerDelegate {
    static let shared = PlaceSharing()

    private(set) var isAllowed = true
    /// The order being shared. Looking at an older job must not stop it.
    @ObservationIgnored private var number: String?
    @ObservationIgnored private var last: CLLocationCoordinate2D?
    @ObservationIgnored private var work: Task<Void, Never>?
    @ObservationIgnored private let manager = CLLocationManager()

    func start(_ number: String, api: API) {
        guard self.number != number else { return }
        end()
        self.number = number
        manager.delegate = self
        manager.desiredAccuracy = kCLLocationAccuracyNearestTenMeters
        manager.activityType = .otherNavigation
        manager.pausesLocationUpdatesAutomatically = false
        // Setting this without the background mode ends the app; only the Partner app has it.
        if (Bundle.main.object(forInfoDictionaryKey: "UIBackgroundModes") as? [String])?.contains("location") == true {
            manager.allowsBackgroundLocationUpdates = true
            manager.showsBackgroundLocationIndicator = true
        }
        if manager.authorizationStatus == .notDetermined { manager.requestWhenInUseAuthorization() }
        manager.startUpdatingLocation()
        work = Task { [weak self] in
            while !Task.isCancelled {
                if let here = self?.last {
                    do { try await api.call("POST", "driver/jobs/\(number)/location", ["latitude": here.latitude, "longitude": here.longitude]) }
                    catch { if !Task.isCancelled, let status = (error as? APIError)?.status, Self.isOver(status) { self?.stop(number); return } }
                }
                try? await Task.sleep(for: .seconds(self?.last == nil ? 2 : 10))
            }
        }
    }
    func stop(_ number: String) { if self.number == number { end() } }

    /// The order is no longer this driver's or on its way, or the driver signed out. Anything else may pass.
    nonisolated static func isOver(_ status: Int) -> Bool { [401, 403, 404, 422].contains(status) }

    private func end() {
        work?.cancel()
        manager.stopUpdatingLocation()
        work = nil
        number = nil
        last = nil
    }

    nonisolated func locationManagerDidChangeAuthorization(_ manager: CLLocationManager) {
        let status = manager.authorizationStatus
        Task { @MainActor in
            isAllowed = status != .denied && status != .restricted
            if number != nil, status == .authorizedWhenInUse || status == .authorizedAlways { self.manager.startUpdatingLocation() }
        }
    }
    nonisolated func locationManager(_ manager: CLLocationManager, didUpdateLocations locations: [CLLocation]) {
        let point = locations.last?.coordinate
        Task { @MainActor in if number != nil { last = point } }
    }
    nonisolated func locationManager(_ manager: CLLocationManager, didFailWithError error: Error) {}
}
