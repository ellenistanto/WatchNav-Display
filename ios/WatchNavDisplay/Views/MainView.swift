import MapKit
import SwiftUI

struct MainView: View {
    @ObservedObject var settings = AppSettings.shared
    @ObservedObject var processor = NavigationProcessor.shared
    @ObservedObject var notifications = NotificationService.shared
    @ObservedObject var mapService = MapNavigationService.shared

    @State private var showSettings = false
    @State private var showTestScreen = false

    private var isId: Bool { settings.isIndonesian }

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(spacing: 14) {
                    headerBar
                    permissionsCard
                    navigationSearchCard
                    livePreviewCard
                }
                .padding(.horizontal, 16)
                .padding(.vertical, 12)
            }
            .background(AppTheme.bgDark.ignoresSafeArea())
            .navigationBarHidden(true)
            .navigationDestination(isPresented: $showSettings) {
                SettingsView()
            }
            .navigationDestination(isPresented: $showTestScreen) {
                TestNavigationView()
            }
            .onAppear {
                mapService.startLocationUpdates()
                Task {
                    await notifications.refreshAuthorizationStatus()
                }
            }
        }
        .preferredColorScheme(.dark)
    }

    private var headerBar: some View {
        HStack(spacing: 10) {
            VStack(alignment: .leading, spacing: 2) {
                Text("WatchNav Display")
                    .font(.title3.weight(.semibold))
                    .foregroundColor(AppTheme.textPrimary)
                Text(mapService.isNavigating
                     ? (isId ? "Navigasi aktif" : "Navigation active")
                     : (isId ? "Siap memandu ke smartwatch" : "Ready for smartwatch prompts"))
                    .font(.caption)
                    .foregroundColor(mapService.isNavigating ? AppTheme.statusPositive : AppTheme.textSecondary)
            }

            Spacer()

            Button {
                sendQuickLeftTest()
            } label: {
                Text(isId ? "Kiri" : "Left")
                    .font(.caption.weight(.medium))
                    .foregroundColor(AppTheme.textPrimary)
                    .padding(.horizontal, 10)
                    .padding(.vertical, 7)
                    .background(AppTheme.surfaceElevated)
                    .cornerRadius(8)
                    .overlay(
                        RoundedRectangle(cornerRadius: 8)
                            .stroke(AppTheme.borderSubtle, lineWidth: 1)
                    )
            }

            Button {
                showTestScreen = true
            } label: {
                Image(systemName: "play.fill")
                    .font(.subheadline)
                    .foregroundColor(AppTheme.textPrimary)
                    .frame(width: 34, height: 34)
                    .background(AppTheme.surfaceElevated)
                    .cornerRadius(8)
                    .overlay(
                        RoundedRectangle(cornerRadius: 8)
                            .stroke(AppTheme.borderSubtle, lineWidth: 1)
                    )
            }
            .accessibilityLabel(isId ? "Simulasi navigasi" : "Test navigation")

            Button {
                showSettings = true
            } label: {
                Image(systemName: "gearshape.fill")
                    .font(.subheadline)
                    .foregroundColor(AppTheme.textPrimary)
                    .frame(width: 34, height: 34)
                    .background(AppTheme.surfaceElevated)
                    .cornerRadius(8)
                    .overlay(
                        RoundedRectangle(cornerRadius: 8)
                            .stroke(AppTheme.borderSubtle, lineWidth: 1)
                    )
            }
            .accessibilityLabel(isId ? "Pengaturan" : "Settings")
        }
    }

    private var permissionsCard: some View {
        VStack(alignment: .leading, spacing: 10) {
            Text(isId ? "Status Sistem" : "System Status")
                .font(.subheadline.weight(.semibold))
                .foregroundColor(AppTheme.textPrimary)

            permissionRow(
                title: isId ? "Izin Notifikasi" : "Notifications",
                isGranted: notifications.isAuthorized,
                actionLabel: isId ? "Izinkan" : "Allow"
            ) {
                Task {
                    await notifications.requestAuthorization()
                }
            }

            Divider().background(AppTheme.borderSubtle)

            permissionRow(
                title: isId ? "Izin Lokasi (GPS)" : "Location Access",
                isGranted: mapService.isLocationAuthorized,
                actionLabel: mapService.authorizationStatus == .authorizedWhenInUse
                    ? (isId ? "Selalu Izinkan" : "Allow Always")
                    : (isId ? "Izinkan" : "Allow")
            ) {
                mapService.requestLocationPermission()
            }

            Text(isId
                 ? "Aktifkan \"Bagikan Notifikasi Sistem\" di Pengaturan Bluetooth iPhone untuk smartwatch Anda agar notifikasi diteruskan ke jam."
                 : "Enable \"Share System Notifications\" in iPhone Bluetooth settings for your smartwatch so prompts forward to the watch.")
                .font(.caption)
                .foregroundColor(AppTheme.textMuted)
                .fixedSize(horizontal: false, vertical: true)
        }
        .darkCard()
    }

    private func permissionRow(
        title: String,
        isGranted: Bool,
        actionLabel: String,
        action: @escaping () -> Void
    ) -> some View {
        HStack {
            Circle()
                .fill(isGranted ? AppTheme.statusPositive : AppTheme.statusWarning)
                .frame(width: 8, height: 8)

            Text(title)
                .font(.subheadline)
                .foregroundColor(AppTheme.textPrimary)

            Spacer()

            if isGranted {
                Text(isId ? "Aktif" : "Active")
                    .font(.caption.weight(.medium))
                    .foregroundColor(AppTheme.statusPositive)
            } else {
                Button(actionLabel, action: action)
                    .font(.caption.weight(.medium))
                    .foregroundColor(AppTheme.navBlueLight)
            }
        }
    }

    private var navigationSearchCard: some View {
        VStack(alignment: .leading, spacing: 12) {
            Text(isId ? "Navigasi Rute (Apple Maps)" : "Route Navigation (Apple Maps)")
                .font(.subheadline.weight(.semibold))
                .foregroundColor(AppTheme.textPrimary)

            HStack(spacing: 8) {
                TextField(
                    isId ? "Cari tujuan..." : "Search destination...",
                    text: $mapService.searchQuery
                )
                .textFieldStyle(.plain)
                .padding(.horizontal, 12)
                .padding(.vertical, 10)
                .background(AppTheme.surfaceElevated)
                .cornerRadius(10)
                .foregroundColor(AppTheme.textPrimary)
                .submitLabel(.search)
                .onSubmit {
                    Task { await mapService.searchDestinations() }
                }

                Button {
                    Task { await mapService.searchDestinations() }
                } label: {
                    if mapService.isSearching {
                        ProgressView()
                            .tint(AppTheme.textPrimary)
                            .frame(width: 40, height: 40)
                    } else {
                        Image(systemName: "magnifyingglass")
                            .foregroundColor(AppTheme.textPrimary)
                            .frame(width: 40, height: 40)
                    }
                }
                .background(AppTheme.navBlue)
                .cornerRadius(10)
            }

            if let errorMessage = mapService.errorMessage {
                Text(errorMessage)
                    .font(.caption)
                    .foregroundColor(AppTheme.statusError)
            }

            if !mapService.searchResults.isEmpty {
                VStack(spacing: 6) {
                    ForEach(Array(mapService.searchResults.prefix(5).enumerated()), id: \.offset) { _, item in
                        Button {
                            Task { await mapService.startNavigation(to: item) }
                        } label: {
                            HStack {
                                VStack(alignment: .leading, spacing: 2) {
                                    Text(item.name ?? (isId ? "Lokasi" : "Location"))
                                        .font(.subheadline.weight(.medium))
                                        .foregroundColor(AppTheme.textPrimary)
                                        .lineLimit(1)
                                    if let subtitle = item.placemark.title {
                                        Text(subtitle)
                                            .font(.caption)
                                            .foregroundColor(AppTheme.textSecondary)
                                            .lineLimit(1)
                                    }
                                }
                                Spacer()
                                Image(systemName: "arrow.triangle.turn.up.right.diamond.fill")
                                    .foregroundColor(AppTheme.navBlueLight)
                            }
                            .padding(10)
                            .background(AppTheme.surfaceElevated)
                            .cornerRadius(8)
                        }
                    }
                }
            }

            RouteMapView(route: mapService.activeRoute, userLocation: mapService.userLocation)
                .frame(height: 180)
                .cornerRadius(10)
                .overlay(
                    RoundedRectangle(cornerRadius: 10)
                        .stroke(AppTheme.borderSubtle, lineWidth: 1)
                )

            if mapService.isNavigating {
                Button {
                    mapService.stopNavigation()
                } label: {
                    Text(isId ? "Hentikan Navigasi" : "Stop Navigation")
                        .font(.subheadline.weight(.medium))
                        .foregroundColor(AppTheme.statusError)
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 10)
                        .background(AppTheme.surfaceElevated)
                        .cornerRadius(10)
                        .overlay(
                            RoundedRectangle(cornerRadius: 10)
                                .stroke(AppTheme.statusError.opacity(0.4), lineWidth: 1)
                        )
                }
            }
        }
        .darkCard()
    }

    private var livePreviewCard: some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack {
                Text(isId ? "Pratinjau Notifikasi Watch" : "Watch Notification Preview")
                    .font(.subheadline.weight(.semibold))
                    .foregroundColor(AppTheme.textPrimary)
                Spacer()
                Text(processor.lastParserStatus)
                    .font(.caption2)
                    .foregroundColor(AppTheme.textMuted)
                    .lineLimit(1)
            }

            if let instruction = processor.lastInstruction {
                HStack(alignment: .top, spacing: 14) {
                    Image(systemName: instruction.direction.sfSymbolName)
                        .font(.title2.weight(.bold))
                        .foregroundColor(AppTheme.navBlueLight)
                        .frame(width: 44, height: 44)
                        .background(AppTheme.surfaceElevated)
                        .cornerRadius(10)

                    VStack(alignment: .leading, spacing: 4) {
                        Text(instruction.formatTitle())
                            .font(.headline)
                            .foregroundColor(AppTheme.textPrimary)

                        Text(instruction.formatBody(
                            showStreetName: settings.showStreetName,
                            showEta: settings.showEta,
                            showTripDistance: settings.showTripDistance,
                            isIndonesian: isId
                        ))
                        .font(.subheadline)
                        .foregroundColor(AppTheme.textSecondary)
                    }

                    Spacer()
                }
            } else {
                Text(isId
                     ? "Belum ada instruksi aktif. Cari tujuan atau buka menu Simulasi untuk menguji tampilan di smartwatch."
                     : "No active instruction yet. Search a destination or open Test Navigation to preview prompts on your watch.")
                    .font(.caption)
                    .foregroundColor(AppTheme.textSecondary)
            }
        }
        .darkCard(elevated: true)
    }

    private func sendQuickLeftTest() {
        let sample = NavigationInstruction(
            direction: .left,
            distanceMeters: 50,
            streetName: "Jl. Sudirman",
            instructionText: DirectionType.left.defaultTitle(isIndonesian: isId),
            rawText: "Quick test left turn",
            eta: "14:25",
            tripDistance: "2.4 km"
        )
        processor.process(sample, forcePublish: true)
    }
}
