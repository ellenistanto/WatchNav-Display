import SwiftUI

struct TestNavigationView: View {
    @ObservedObject var settings = AppSettings.shared
    @ObservedObject var processor = NavigationProcessor.shared

    @State private var simulationTask: Task<Void, Never>?
    @State private var isSimulatingRoute = false

    private var isId: Bool { settings.isIndonesian }

    var body: some View {
        ScrollView {
            VStack(spacing: 14) {
                presetsCard
                routeSimulationCard
            }
            .padding(16)
        }
        .background(AppTheme.bgDark.ignoresSafeArea())
        .navigationTitle(isId ? "Simulasi Navigasi" : "Test Navigation")
        .navigationBarTitleDisplayMode(.inline)
        .onDisappear {
            stopRouteSimulation()
        }
    }

    private var presetsCard: some View {
        VStack(alignment: .leading, spacing: 12) {
            Text(isId ? "Uji Cepat Arah" : "Quick Direction Presets")
                .font(.subheadline.weight(.semibold))
                .foregroundColor(AppTheme.textPrimary)

            LazyVGrid(columns: [GridItem(.flexible()), GridItem(.flexible())], spacing: 10) {
                presetTile(.left, distance: 50, street: "Jl. Sudirman")
                presetTile(.right, distance: 40, street: "Jl. Thamrin")
                presetTile(.slightLeft, distance: 80, street: "Jl. Gatot Subroto")
                presetTile(.slightRight, distance: 60, street: "Jl. Rasuna Said")
                presetTile(.uTurn, distance: 30, street: "Jl. Asia Afrika")
                presetTile(.roundabout, distance: 100, street: "Bundaran HI")
                presetTile(.straight, distance: 150, street: "Jl. Merdeka")
                presetTile(.arrival, distance: 0, street: isId ? "Tujuan" : "Destination")
            }

            Button {
                processor.clearNotification()
            } label: {
                Text(isId ? "Hapus Notifikasi Aktif" : "Clear Active Notification")
                    .font(.subheadline.weight(.medium))
                    .foregroundColor(AppTheme.textSecondary)
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 10)
                    .background(AppTheme.surfaceElevated)
                    .cornerRadius(10)
            }
        }
        .darkCard()
    }

    private func presetTile(_ direction: DirectionType, distance: Int, street: String) -> some View {
        Button {
            let instruction = NavigationInstruction(
                direction: direction,
                distanceMeters: distance,
                streetName: street,
                instructionText: direction.defaultTitle(isIndonesian: isId),
                rawText: "Test \(direction.rawValue)",
                eta: "14:30",
                tripDistance: "1.8 km"
            )
            processor.process(instruction, forcePublish: true)
        } label: {
            HStack(spacing: 8) {
                Image(systemName: direction.sfSymbolName)
                    .foregroundColor(AppTheme.navBlueLight)
                Text(direction.defaultTitle(isIndonesian: isId))
                    .font(.caption.weight(.medium))
                    .foregroundColor(AppTheme.textPrimary)
                    .lineLimit(1)
                Spacer()
            }
            .padding(12)
            .background(AppTheme.surfaceElevated)
            .cornerRadius(10)
            .overlay(
                RoundedRectangle(cornerRadius: 10)
                    .stroke(AppTheme.borderSubtle, lineWidth: 1)
            )
        }
    }

    private var routeSimulationCard: some View {
        VStack(alignment: .leading, spacing: 10) {
            Text(isId ? "Simulasi Rute Otomatis" : "Simulated Route Playback")
                .font(.subheadline.weight(.semibold))
                .foregroundColor(AppTheme.textPrimary)

            Text(isId
                 ? "Mengirim urutan belokan otomatis setiap 3 detik untuk menguji penerusan notifikasi ke smartwatch tanpa perlu berkendara."
                 : "Sends a sequence of turn updates every 3 seconds to verify smartwatch forwarding without driving.")
                .font(.caption)
                .foregroundColor(AppTheme.textSecondary)

            Button {
                if isSimulatingRoute {
                    stopRouteSimulation()
                } else {
                    startRouteSimulation()
                }
            } label: {
                Text(isSimulatingRoute
                     ? (isId ? "Hentikan Simulasi" : "Stop Simulation")
                     : (isId ? "Mulai Simulasi Rute" : "Start Route Simulation"))
                    .font(.subheadline.weight(.medium))
                    .foregroundColor(.white)
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 12)
                    .background(isSimulatingRoute ? AppTheme.statusError : AppTheme.navBlue)
                    .cornerRadius(10)
            }
        }
        .darkCard()
    }

    private func startRouteSimulation() {
        stopRouteSimulation()
        isSimulatingRoute = true

        let steps: [(DirectionType, Int, String)] = [
            (.straight, 200, "Jl. Merdeka"),
            (.left, 50, "Jl. Sudirman"),
            (.left, 20, "Jl. Sudirman"),
            (.right, 40, "Jl. Thamrin"),
            (.roundabout, 50, "Bundaran HI"),
            (.arrival, 0, isId ? "Tujuan Tercapai" : "Destination")
        ]

        simulationTask = Task {
            for (index, step) in steps.enumerated() {
                if Task.isCancelled { break }
                let instruction = NavigationInstruction(
                    direction: step.0,
                    distanceMeters: step.1,
                    streetName: step.2,
                    instructionText: step.0.defaultTitle(isIndonesian: isId),
                    rawText: "Simulated step \(index + 1)",
                    eta: "14:35",
                    tripDistance: "\(max(0, (steps.count - 1 - index) * 200)) m"
                )
                processor.process(instruction, forcePublish: true)
                try? await Task.sleep(nanoseconds: 3_000_000_000)
            }
            isSimulatingRoute = false
        }
    }

    private func stopRouteSimulation() {
        simulationTask?.cancel()
        simulationTask = nil
        isSimulatingRoute = false
    }
}
