import Foundation

enum DirectionType: String, CaseIterable, Codable {
    case left = "LEFT"
    case right = "RIGHT"
    case straight = "STRAIGHT"
    case slightLeft = "SLIGHT_LEFT"
    case slightRight = "SLIGHT_RIGHT"
    case uTurn = "U_TURN"
    case roundabout = "ROUNDABOUT"
    case arrival = "ARRIVAL"
    case rerouting = "REROUTING"
    case unknown = "UNKNOWN"

    var symbol: String {
        switch self {
        case .left: return "←"
        case .right: return "→"
        case .straight: return "↑"
        case .slightLeft: return "↖"
        case .slightRight: return "↗"
        case .uTurn: return "↶"
        case .roundabout: return "⟳"
        case .arrival: return "✓"
        case .rerouting: return "🔄"
        case .unknown: return "•"
        }
    }

    var sfSymbolName: String {
        switch self {
        case .left: return "arrow.turn.up.left"
        case .right: return "arrow.turn.up.right"
        case .straight: return "arrow.up"
        case .slightLeft: return "arrow.up.left"
        case .slightRight: return "arrow.up.right"
        case .uTurn: return "arrow.uturn.down"
        case .roundabout: return "arrow.triangle.2.circlepath"
        case .arrival: return "checkmark.circle.fill"
        case .rerouting: return "arrow.clockwise"
        case .unknown: return "location.north.fill"
        }
    }

    func fallbackBody(isIndonesian: Bool) -> String {
        switch self {
        case .arrival:
            return isIndonesian ? "Telah sampai di tujuan" : "Destination reached"
        case .rerouting:
            return isIndonesian ? "Mencari jalur alternatif" : "Finding alternative route"
        case .straight:
            return isIndonesian ? "Ikuti petunjuk rute" : "Follow the route"
        case .left, .slightLeft:
            return isIndonesian ? "Belok kiri di depan" : "Turn left ahead"
        case .right, .slightRight:
            return isIndonesian ? "Belok kanan di depan" : "Turn right ahead"
        case .uTurn:
            return isIndonesian ? "Putar balik di depan" : "Make a U-turn ahead"
        case .roundabout:
            return isIndonesian ? "Masuk ke bundaran" : "Enter roundabout"
        case .unknown:
            return isIndonesian ? "Ikuti petunjuk rute" : "Follow the route"
        }
    }

    func defaultTitle(isIndonesian: Bool) -> String {
        switch self {
        case .left: return isIndonesian ? "Belok kiri" : "Turn left"
        case .right: return isIndonesian ? "Belok kanan" : "Turn right"
        case .straight: return isIndonesian ? "Lurus terus" : "Continue straight"
        case .slightLeft: return isIndonesian ? "Serong kiri" : "Keep left"
        case .slightRight: return isIndonesian ? "Serong kanan" : "Keep right"
        case .uTurn: return isIndonesian ? "Putar balik" : "Make a U-turn"
        case .roundabout: return isIndonesian ? "Bundaran" : "Roundabout"
        case .arrival: return isIndonesian ? "Tiba di tujuan" : "Arrived"
        case .rerouting: return isIndonesian ? "Menghitung ulang rute" : "Rerouting"
        case .unknown: return isIndonesian ? "Ikuti rute" : "Follow route"
        }
    }
}
