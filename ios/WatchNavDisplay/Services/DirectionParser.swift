import Foundation
import MapKit

enum DirectionParser {
    static func parse(step: MKRoute.Step, isIndonesian: Bool) -> (direction: DirectionType, instructionText: String, streetName: String?) {
        let raw = step.instructions.trimmingCharacters(in: .whitespacesAndNewlines)
        let lower = raw.lowercased()

        let direction = detectDirection(from: lower)
        let streetName = extractStreetName(from: raw)
        let shortTitle = direction.defaultTitle(isIndonesian: isIndonesian)

        return (direction, shortTitle, streetName ?? (raw.isEmpty ? nil : raw))
    }

    static func detectDirection(from lower: String) -> DirectionType {
        if lower.isEmpty {
            return .straight
        }

        if lower.contains("arrive") || lower.contains("destination") || lower.contains("tiba") || lower.contains("tujuan") {
            return .arrival
        }
        if lower.contains("u-turn") || lower.contains("u turn") || lower.contains("putar balik") {
            return .uTurn
        }
        if lower.contains("roundabout") || lower.contains("traffic circle") || lower.contains("bundaran") {
            return .roundabout
        }
        if lower.contains("slight left") || lower.contains("keep left") || lower.contains("bear left") || lower.contains("serong kiri") || lower.contains("ambil kiri") {
            return .slightLeft
        }
        if lower.contains("slight right") || lower.contains("keep right") || lower.contains("bear right") || lower.contains("serong kanan") || lower.contains("ambil kanan") {
            return .slightRight
        }
        if lower.contains("left") || lower.contains("kiri") {
            return .left
        }
        if lower.contains("right") || lower.contains("kanan") {
            return .right
        }
        if lower.contains("continue") || lower.contains("straight") || lower.contains("head") || lower.contains("proceed") || lower.contains("lurus") || lower.contains("terus") {
            return .straight
        }

        return .straight
    }

    static func extractStreetName(from instruction: String) -> String? {
        let patterns = [
            #"(?:onto|on|toward|to)\s+(.+)$"#,
            #"(?:ke|menuju|di)\s+(.+)$"#
        ]
        for pattern in patterns {
            if let regex = try? NSRegularExpression(pattern: pattern, options: [.caseInsensitive]) {
                let nsString = instruction as NSString
                let range = NSRange(location: 0, length: nsString.length)
                if let match = regex.firstMatch(in: instruction, options: [], range: range),
                   match.numberOfRanges > 1 {
                    let captured = nsString.substring(with: match.range(at: 1))
                        .trimmingCharacters(in: .whitespacesAndNewlines)
                    if !captured.isEmpty {
                        return captured
                    }
                }
            }
        }
        return nil
    }
}
