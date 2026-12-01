import Foundation
import MapKit

enum NotificationLanguage: String, CaseIterable {
    case en
    case id

    var displayName: String {
        switch self {
        case .en: return "English"
        case .id: return "Bahasa Indonesia"
        }
    }
}

enum TransportMode: String, CaseIterable {
    case driving
    case walking

    var mkTransportType: MKDirectionsTransportType {
        switch self {
        case .driving: return .automobile
        case .walking: return .walking
        }
    }

    func label(isIndonesian: Bool) -> String {
        switch self {
        case .driving: return isIndonesian ? "Kendaraan" : "Driving"
        case .walking: return isIndonesian ? "Jalan kaki" : "Walking"
        }
    }
}

final class AppSettings: ObservableObject {
    static let shared = AppSettings()

    private enum Keys {
        static let distanceThreshold = "distance_threshold"
        static let autoClearSeconds = "auto_clear_seconds"
        static let notificationLanguage = "notification_language"
        static let showStreetName = "show_street_name"
        static let showEta = "show_eta"
        static let showTripDistance = "show_trip_distance"
        static let phoneSound = "phone_sound"
        static let phoneBanner = "phone_banner"
        static let transportMode = "transport_mode"
    }

    private let defaults = UserDefaults.standard

    @Published var distanceThresholdMeters: Int {
        didSet { defaults.set(distanceThresholdMeters, forKey: Keys.distanceThreshold) }
    }

    @Published var autoClearSeconds: Int {
        didSet { defaults.set(autoClearSeconds, forKey: Keys.autoClearSeconds) }
    }

    @Published var notificationLanguage: NotificationLanguage {
        didSet { defaults.set(notificationLanguage.rawValue, forKey: Keys.notificationLanguage) }
    }

    @Published var showStreetName: Bool {
        didSet { defaults.set(showStreetName, forKey: Keys.showStreetName) }
    }

    @Published var showEta: Bool {
        didSet { defaults.set(showEta, forKey: Keys.showEta) }
    }

    @Published var showTripDistance: Bool {
        didSet { defaults.set(showTripDistance, forKey: Keys.showTripDistance) }
    }

    @Published var phoneSound: Bool {
        didSet { defaults.set(phoneSound, forKey: Keys.phoneSound) }
    }

    @Published var phoneBanner: Bool {
        didSet { defaults.set(phoneBanner, forKey: Keys.phoneBanner) }
    }

    @Published var transportMode: TransportMode {
        didSet { defaults.set(transportMode.rawValue, forKey: Keys.transportMode) }
    }

    var isIndonesian: Bool {
        notificationLanguage == .id
    }

    private init() {
        let savedThreshold = defaults.object(forKey: Keys.distanceThreshold) as? Int
        self.distanceThresholdMeters = savedThreshold ?? 50

        let savedAutoClear = defaults.object(forKey: Keys.autoClearSeconds) as? Int
        self.autoClearSeconds = savedAutoClear ?? 10

        let savedLang = defaults.string(forKey: Keys.notificationLanguage) ?? NotificationLanguage.en.rawValue
        self.notificationLanguage = NotificationLanguage(rawValue: savedLang) ?? .en

        self.showStreetName = (defaults.object(forKey: Keys.showStreetName) as? Bool) ?? true
        self.showEta = (defaults.object(forKey: Keys.showEta) as? Bool) ?? true
        self.showTripDistance = (defaults.object(forKey: Keys.showTripDistance) as? Bool) ?? true
        self.phoneSound = (defaults.object(forKey: Keys.phoneSound) as? Bool) ?? false
        self.phoneBanner = (defaults.object(forKey: Keys.phoneBanner) as? Bool) ?? true

        let savedTransport = defaults.string(forKey: Keys.transportMode) ?? TransportMode.driving.rawValue
        self.transportMode = TransportMode(rawValue: savedTransport) ?? .driving
    }
}
