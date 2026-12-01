import Foundation

struct NavigationInstruction: Equatable {
    let direction: DirectionType
    let distanceMeters: Int?
    let streetName: String?
    let instructionText: String
    let rawText: String
    let eta: String?
    let tripDistance: String?
    let timestamp: Date

    init(
        direction: DirectionType,
        distanceMeters: Int?,
        streetName: String?,
        instructionText: String,
        rawText: String,
        eta: String? = nil,
        tripDistance: String? = nil,
        timestamp: Date = Date()
    ) {
        self.direction = direction
        self.distanceMeters = distanceMeters
        self.streetName = streetName
        self.instructionText = instructionText
        self.rawText = rawText
        self.eta = eta
        self.tripDistance = tripDistance
        self.timestamp = timestamp
    }

    func formatDistance() -> String? {
        guard let meters = distanceMeters else { return nil }
        if meters >= 1000 {
            let km = Double(meters) / 1000.0
            if km.truncatingRemainder(dividingBy: 1.0) == 0 {
                return "\(Int(km)) km"
            }
            return String(format: "%.1f km", locale: Locale(identifier: "en_US"), km)
        }
        return "\(meters) m"
    }

    func formatTitle() -> String {
        let symbol = direction.symbol
        let distance = formatDistance()
        let text = instructionText.trimmingCharacters(in: .whitespacesAndNewlines)

        if let distance, !text.isEmpty {
            return "\(symbol) \(distance) • \(text)"
        } else if let distance {
            return "\(symbol) \(distance)"
        } else if !text.isEmpty {
            return "\(symbol) \(text)"
        } else {
            return symbol
        }
    }

    func formatBody(
        showStreetName: Bool,
        showEta: Bool,
        showTripDistance: Bool,
        isIndonesian: Bool
    ) -> String {
        let trimmedStreet = streetName?.trimmingCharacters(in: .whitespacesAndNewlines)
        let baseText: String
        if showStreetName, let trimmedStreet, !trimmedStreet.isEmpty {
            baseText = trimmedStreet
        } else if direction == .unknown && !instructionText.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
            baseText = instructionText
        } else {
            baseText = direction.fallbackBody(isIndonesian: isIndonesian)
        }

        var lines: [String] = []
        if !baseText.isEmpty {
            lines.append(baseText)
        }
        if showEta, let eta, !eta.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
            lines.append("ETA \(eta)")
        }
        if showTripDistance, let tripDistance, !tripDistance.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
            lines.append(tripDistance.replacingOccurrences(of: " ", with: "\u{00A0}"))
        }
        return lines.joined(separator: "\n")
    }
}
