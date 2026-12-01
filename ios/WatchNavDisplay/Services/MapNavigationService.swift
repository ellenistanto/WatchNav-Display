import CoreLocation
import Foundation
import MapKit

@MainActor
final class MapNavigationService: NSObject, ObservableObject {
    static let shared = MapNavigationService()

    @Published var searchQuery: String = ""
    @Published private(set) var searchResults: [MKMapItem] = []
    @Published private(set) var isSearching: Bool = false
    @Published private(set) var isCalculatingRoute: Bool = false
    @Published private(set) var isNavigating: Bool = false
    @Published private(set) var activeRoute: MKRoute?
    @Published private(set) var destinationItem: MKMapItem?
    @Published private(set) var currentStepIndex: Int = 0
    @Published private(set) var userLocation: CLLocation?
    @Published private(set) var authorizationStatus: CLAuthorizationStatus = .notDetermined
    @Published var errorMessage: String?

    private let locationManager = CLLocationManager()
    private let processor: NavigationProcessor
    private let settings: AppSettings
    private var lastRerouteTime: Date = .distantPast

    override init() {
        self.processor = .shared
        self.settings = .shared
        super.init()
        locationManager.delegate = self
        locationManager.desiredAccuracy = kCLLocationAccuracyBestForNavigation
        locationManager.distanceFilter = 5
        authorizationStatus = locationManager.authorizationStatus
    }

    var isLocationAuthorized: Bool {
        authorizationStatus == .authorizedAlways || authorizationStatus == .authorizedWhenInUse
    }

    func requestLocationPermission() {
        if authorizationStatus == .notDetermined {
            locationManager.requestWhenInUseAuthorization()
        } else if authorizationStatus == .authorizedWhenInUse {
            locationManager.requestAlwaysAuthorization()
        }
    }

    func startLocationUpdates() {
        guard isLocationAuthorized else { return }
        locationManager.startUpdatingLocation()
    }

    func searchDestinations() async {
        let query = searchQuery.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !query.isEmpty else {
            searchResults = []
            return
        }

        isSearching = true
        errorMessage = nil
        defer { isSearching = false }

        let request = MKLocalSearch.Request()
        request.naturalLanguageQuery = query
        if let location = userLocation {
            request.region = MKCoordinateRegion(
                center: location.coordinate,
                latitudinalMeters: 25_000,
                longitudinalMeters: 25_000
            )
        }

        do {
            let search = MKLocalSearch(request: request)
            let response = try await search.start()
            searchResults = response.mapItems
        } catch {
            errorMessage = settings.isIndonesian
                ? "Gagal mencari tujuan: \(error.localizedDescription)"
                : "Destination search failed: \(error.localizedDescription)"
        }
    }

    func startNavigation(to destination: MKMapItem) async {
        guard isLocationAuthorized else {
            requestLocationPermission()
            errorMessage = settings.isIndonesian
                ? "Izin lokasi diperlukan untuk memulai navigasi."
                : "Location permission is required to start navigation."
            return
        }

        isCalculatingRoute = true
        errorMessage = nil
        destinationItem = destination

        do {
            let route = try await calculateRoute(to: destination)
            activeRoute = route
            currentStepIndex = 0
            isNavigating = true
            searchResults = []

            locationManager.allowsBackgroundLocationUpdates = true
            locationManager.pausesLocationUpdatesAutomatically = false
            locationManager.startUpdatingLocation()

            if let currentLoc = userLocation {
                evaluateProgress(at: currentLoc, forcePublish: true)
            } else {
                publishStep(index: 0, distanceMeters: Int(route.steps.first?.distance ?? 0), forcePublish: true)
            }
        } catch {
            errorMessage = settings.isIndonesian
                ? "Gagal menghitung rute: \(error.localizedDescription)"
                : "Could not calculate route: \(error.localizedDescription)"
        }

        isCalculatingRoute = false
    }

    func stopNavigation() {
        isNavigating = false
        activeRoute = nil
        destinationItem = nil
        currentStepIndex = 0
        locationManager.allowsBackgroundLocationUpdates = false
        locationManager.pausesLocationUpdatesAutomatically = true
        processor.clearNotification()
    }

    private func calculateRoute(to destination: MKMapItem) async throws -> MKRoute {
        let request = MKDirections.Request()
        request.source = MKMapItem.forCurrentLocation()
        request.destination = destination
        request.transportType = settings.transportMode.mkTransportType
        request.requestsAlternateRoutes = false

        let directions = MKDirections(request: request)
        let response = try await directions.calculate()
        guard let route = response.routes.first else {
            throw NSError(
                domain: "WatchNav",
                code: 404,
                userInfo: [NSLocalizedDescriptionKey: "No route found"]
            )
        }
        return route
    }

    private func evaluateProgress(at location: CLLocation, forcePublish: Bool = false) {
        guard isNavigating, let route = activeRoute else { return }
        let steps = route.steps
        guard !steps.isEmpty else { return }

        // Check arrival at final destination.
        if let destCoord = destinationItem?.placemark.coordinate {
            let destLocation = CLLocation(latitude: destCoord.latitude, longitude: destCoord.longitude)
            if location.distance(from: destLocation) <= 25 {
                let arrivalInstruction = NavigationInstruction(
                    direction: .arrival,
                    distanceMeters: 0,
                    streetName: destinationItem?.name,
                    instructionText: DirectionType.arrival.defaultTitle(isIndonesian: settings.isIndonesian),
                    rawText: "Arrived",
                    eta: formattedEta(remainingSeconds: 0),
                    tripDistance: "0 m"
                )
                processor.process(arrivalInstruction, forcePublish: true)
                isNavigating = false
                locationManager.allowsBackgroundLocationUpdates = false
                return
            }
        }

        // Advance step if user has reached the end of the current step.
        while currentStepIndex < steps.count - 1 {
            let stepEnd = stepEndLocation(steps[currentStepIndex])
            let distToStepEnd = location.distance(from: stepEnd)
            if distToStepEnd <= 20 {
                currentStepIndex += 1
            } else {
                break
            }
        }

        // If user wandered far off-route, trigger a throttled reroute.
        let currentStep = steps[currentStepIndex]
        let minDistanceToStep = minimumDistance(from: location, to: currentStep.polyline)
        if minDistanceToStep > 75 && Date().timeIntervalSince(lastRerouteTime) > 15 {
            lastRerouteTime = Date()
            let rerouteInstruction = NavigationInstruction(
                direction: .rerouting,
                distanceMeters: nil,
                streetName: nil,
                instructionText: DirectionType.rerouting.defaultTitle(isIndonesian: settings.isIndonesian),
                rawText: "Rerouting"
            )
            processor.process(rerouteInstruction, forcePublish: true)
            if let dest = destinationItem {
                Task {
                    if let newRoute = try? await calculateRoute(to: dest) {
                        self.activeRoute = newRoute
                        self.currentStepIndex = 0
                        self.evaluateProgress(at: location, forcePublish: true)
                    }
                }
            }
            return
        }

        let targetStepIndex = min(currentStepIndex + 1, steps.count - 1)
        let distToManeuver = Int(location.distance(from: stepEndLocation(steps[currentStepIndex])).rounded())
        publishStep(index: targetStepIndex, distanceMeters: max(0, distToManeuver), forcePublish: forcePublish)
    }

    private func publishStep(index: Int, distanceMeters: Int, forcePublish: Bool) {
        guard let route = activeRoute, index < route.steps.count else { return }
        let step = route.steps[index]
        let parsed = DirectionParser.parse(step: step, isIndonesian: settings.isIndonesian)

        let remainingDistance = remainingTripDistance(fromStep: currentStepIndex, firstStepMeters: Double(distanceMeters), route: route)
        let remainingSeconds = route.distance > 0
            ? route.expectedTravelTime * (remainingDistance / route.distance)
            : route.expectedTravelTime

        let instruction = NavigationInstruction(
            direction: parsed.direction,
            distanceMeters: distanceMeters,
            streetName: parsed.streetName,
            instructionText: parsed.instructionText,
            rawText: step.instructions,
            eta: formattedEta(remainingSeconds: remainingSeconds),
            tripDistance: formatTripDistance(remainingDistance)
        )

        processor.process(instruction, forcePublish: forcePublish)
    }

    private func stepEndLocation(_ step: MKRoute.Step) -> CLLocation {
        let count = step.polyline.pointCount
        guard count > 0 else { return CLLocation(latitude: 0, longitude: 0) }
        let lastPoint = step.polyline.points()[count - 1]
        let coord = lastPoint.coordinate
        return CLLocation(latitude: coord.latitude, longitude: coord.longitude)
    }

    private func minimumDistance(from location: CLLocation, to polyline: MKPolyline) -> CLLocationDistance {
        let count = polyline.pointCount
        guard count > 0 else { return .greatestFiniteMagnitude }
        let points = polyline.points()
        var minDist = CLLocationDistance.greatestFiniteMagnitude
        for i in 0..<count {
            let coord = points[i].coordinate
            let ptLoc = CLLocation(latitude: coord.latitude, longitude: coord.longitude)
            minDist = min(minDist, location.distance(from: ptLoc))
        }
        return minDist
    }

    private func remainingTripDistance(fromStep index: Int, firstStepMeters: Double, route: MKRoute) -> Double {
        var total = firstStepMeters
        if index + 1 < route.steps.count {
            for i in (index + 1)..<route.steps.count {
                total += route.steps[i].distance
            }
        }
        return total
    }

    private func formattedEta(remainingSeconds: TimeInterval) -> String {
        let arrivalDate = Date().addingTimeInterval(max(0, remainingSeconds))
        let formatter = DateFormatter()
        formatter.dateFormat = "HH:mm"
        return formatter.string(from: arrivalDate)
    }

    private func formatTripDistance(_ meters: Double) -> String {
        if meters >= 1000 {
            return String(format: "%.1f km", locale: Locale(identifier: "en_US"), meters / 1000.0)
        }
        return "\(Int(meters.rounded())) m"
    }
}

extension MapNavigationService: CLLocationManagerDelegate {
    nonisolated func locationManagerDidChangeAuthorization(_ manager: CLLocationManager) {
        let status = manager.authorizationStatus
        Task { @MainActor in
            self.authorizationStatus = status
            if self.isLocationAuthorized {
                manager.startUpdatingLocation()
            }
        }
    }

    nonisolated func locationManager(_ manager: CLLocationManager, didUpdateLocations locations: [CLLocation]) {
        guard let latest = locations.last else { return }
        Task { @MainActor in
            self.userLocation = latest
            if self.isNavigating {
                self.evaluateProgress(at: latest)
            }
        }
    }
}
