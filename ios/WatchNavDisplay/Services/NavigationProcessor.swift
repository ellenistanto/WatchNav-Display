import Foundation

@MainActor
final class NavigationProcessor: ObservableObject {
    static let shared = NavigationProcessor()

    @Published private(set) var lastInstruction: NavigationInstruction?
    @Published private(set) var lastEventTimestamp: Date?
    @Published private(set) var lastParserStatus: String = "Idle"

    private let notificationService: NotificationService
    private let settings: AppSettings

    init(
        notificationService: NotificationService = .shared,
        settings: AppSettings = .shared
    ) {
        self.notificationService = notificationService
        self.settings = settings
    }

    @discardableResult
    func process(_ newInstruction: NavigationInstruction, forcePublish: Bool = false) -> Bool {
        lastEventTimestamp = Date()

        if newInstruction.direction == .unknown && newInstruction.distanceMeters == nil {
            let trimmedText = newInstruction.instructionText.trimmingCharacters(in: .whitespacesAndNewlines)
            let trimmedStreet = newInstruction.streetName?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
            if trimmedText.isEmpty && trimmedStreet.isEmpty {
                lastParserStatus = "Unrecognized instruction"
                return false
            }
        }

        let previous = lastInstruction
        let shouldPublish = forcePublish || isMateriallyDifferent(previous: previous, current: newInstruction)

        if shouldPublish {
            lastInstruction = newInstruction
            lastParserStatus = "Updated: \(newInstruction.direction.rawValue) \(newInstruction.distanceMeters ?? 0)m"
            notificationService.postOrUpdate(instruction: newInstruction, settings: settings)
            return true
        } else {
            let threshold = settings.distanceThresholdMeters
            if let dist = newInstruction.distanceMeters, dist > threshold {
                lastParserStatus = "Suppressed: \(dist)m > \(threshold)m alert threshold"
            } else {
                lastParserStatus = "Suppressed: within deduplication threshold"
            }
            return false
        }
    }

    func isMateriallyDifferent(
        previous: NavigationInstruction?,
        current: NavigationInstruction
    ) -> Bool {
        guard let previous else { return true }

        if current.direction != previous.direction { return true }
        if current.streetName != previous.streetName { return true }
        if current.instructionText != previous.instructionText { return true }
        if current.direction == .arrival { return true }

        let prevDist = previous.distanceMeters
        let currDist = current.distanceMeters

        if prevDist == nil && currDist != nil { return true }
        if prevDist != nil && currDist == nil { return true }

        if let prevDist, let currDist {
            let threshold = settings.distanceThresholdMeters
            let delta = abs(currDist - prevDist)

            // Outside the alert threshold, suppress distance countdown updates to avoid vibration spam.
            if currDist > threshold {
                return false
            }

            // Just crossed into the alert threshold.
            if prevDist > threshold && currDist <= threshold {
                return true
            }

            // Inside the alert threshold: update in meaningful steps.
            let insideStep = threshold <= 50 ? 10 : 20
            return delta >= insideStep
        }

        return false
    }

    func clearNotification() {
        notificationService.cancelNavigationNotification()
        lastInstruction = nil
        lastParserStatus = "Cleared"
    }
}
