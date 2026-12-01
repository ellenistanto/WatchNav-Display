import Foundation
import UserNotifications

@MainActor
final class NotificationService: NSObject, ObservableObject, UNUserNotificationCenterDelegate {
    static let shared = NotificationService()

    private static let notificationIdentifier = "watchnav_active_turn"

    @Published private(set) var isAuthorized: Bool = false
    @Published private(set) var authorizationStatus: UNAuthorizationStatus = .notDetermined

    private let center = UNUserNotificationCenter.current()
    private var pendingPostTask: Task<Void, Never>?
    private var pendingClearTask: Task<Void, Never>?

    private override init() {
        super.init()
        center.delegate = self
        Task {
            await refreshAuthorizationStatus()
        }
    }

    func refreshAuthorizationStatus() async {
        let settings = await center.notificationSettings()
        authorizationStatus = settings.authorizationStatus
        isAuthorized = settings.authorizationStatus == .authorized || settings.authorizationStatus == .provisional
    }

    func requestAuthorization() async -> Bool {
        do {
            let granted = try await center.requestAuthorization(options: [.alert, .sound, .badge])
            await refreshAuthorizationStatus()
            return granted
        } catch {
            await refreshAuthorizationStatus()
            return false
        }
    }

    func postOrUpdate(instruction: NavigationInstruction, settings: AppSettings = .shared) {
        guard isAuthorized else { return }

        let title = instruction.formatTitle()
        let body = instruction.formatBody(
            showStreetName: settings.showStreetName,
            showEta: settings.showEta,
            showTripDistance: settings.showTripDistance,
            isIndonesian: settings.isIndonesian
        )

        let content = UNMutableNotificationContent()
        content.title = title
        content.body = body
        if settings.phoneSound {
            content.sound = .default
        }
        if #available(iOS 15.0, *) {
            content.interruptionLevel = settings.phoneBanner ? .timeSensitive : .active
        }

        pendingPostTask?.cancel()
        pendingClearTask?.cancel()

        // Remove previous notification first so wearable companion apps / ANCS cleanly replace the prompt.
        center.removeDeliveredNotifications(withIdentifiers: [Self.notificationIdentifier])
        center.removePendingNotificationRequests(withIdentifiers: [Self.notificationIdentifier])

        let autoClearSeconds = settings.autoClearSeconds
        pendingPostTask = Task { [weak self] in
            try? await Task.sleep(nanoseconds: 100_000_000)
            guard !Task.isCancelled, let self else { return }

            let request = UNNotificationRequest(
                identifier: Self.notificationIdentifier,
                content: content,
                trigger: nil
            )
            try? await self.center.add(request)
            self.scheduleAutoClear(seconds: autoClearSeconds)
        }
    }

    private func scheduleAutoClear(seconds: Int) {
        pendingClearTask?.cancel()
        guard seconds > 0 else { return }

        pendingClearTask = Task { [weak self] in
            try? await Task.sleep(nanoseconds: UInt64(seconds) * 1_000_000_000)
            guard !Task.isCancelled, let self else { return }
            self.cancelNavigationNotification()
        }
    }

    func cancelNavigationNotification() {
        pendingPostTask?.cancel()
        pendingPostTask = nil
        pendingClearTask?.cancel()
        pendingClearTask = nil
        center.removeDeliveredNotifications(withIdentifiers: [Self.notificationIdentifier])
        center.removePendingNotificationRequests(withIdentifiers: [Self.notificationIdentifier])
    }

    nonisolated func userNotificationCenter(
        _ center: UNUserNotificationCenter,
        willPresent notification: UNNotification
    ) async -> UNNotificationPresentationOptions {
        let (showBanner, playSound) = await MainActor.run {
            (AppSettings.shared.phoneBanner, AppSettings.shared.phoneSound)
        }
        var options: UNNotificationPresentationOptions = []
        if showBanner {
            options.insert(.banner)
            options.insert(.list)
        }
        if playSound {
            options.insert(.sound)
        }
        return options
    }
}
