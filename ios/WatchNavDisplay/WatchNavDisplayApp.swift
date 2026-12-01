import SwiftUI

@main
struct WatchNavDisplayApp: App {
    @StateObject private var settings = AppSettings.shared
    @StateObject private var processor = NavigationProcessor.shared
    @StateObject private var notifications = NotificationService.shared
    @StateObject private var mapService = MapNavigationService.shared

    var body: some Scene {
        WindowGroup {
            MainView()
                .environmentObject(settings)
                .environmentObject(processor)
                .environmentObject(notifications)
                .environmentObject(mapService)
        }
    }
}
