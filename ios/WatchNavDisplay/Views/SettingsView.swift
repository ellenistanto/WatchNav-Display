import SwiftUI

struct SettingsView: View {
    @ObservedObject var settings = AppSettings.shared
    @State private var customThresholdText: String = ""

    private var isId: Bool { settings.isIndonesian }

    var body: some View {
        ScrollView {
            VStack(spacing: 14) {
                thresholdCard
                autoClearCard
                languageAndTransportCard
                displayOptionsCard
                phoneNotificationCard
            }
            .padding(16)
        }
        .background(AppTheme.bgDark.ignoresSafeArea())
        .navigationTitle(isId ? "Pengaturan" : "Settings")
        .navigationBarTitleDisplayMode(.inline)
        .onAppear {
            customThresholdText = "\(settings.distanceThresholdMeters)"
        }
    }

    private var thresholdCard: some View {
        VStack(alignment: .leading, spacing: 10) {
            Text(isId ? "Jarak Peringatan Belok" : "Turn Alert Distance")
                .font(.subheadline.weight(.semibold))
                .foregroundColor(AppTheme.textPrimary)

            Text(isId
                 ? "Kirim notifikasi saat jarak ke belokan kurang dari atau sama dengan batas ini."
                 : "Send prompts when distance to the next turn is within this threshold.")
                .font(.caption)
                .foregroundColor(AppTheme.textSecondary)

            HStack(spacing: 8) {
                ForEach([30, 50, 100, 200], id: \.self) { value in
                    presetButton(
                        label: "\(value) m",
                        isSelected: settings.distanceThresholdMeters == value
                    ) {
                        settings.distanceThresholdMeters = value
                        customThresholdText = "\(value)"
                    }
                }
            }

            HStack {
                Text(isId ? "Kustom (meter):" : "Custom (meters):")
                    .font(.caption)
                    .foregroundColor(AppTheme.textSecondary)
                TextField("50", text: $customThresholdText)
                    .keyboardType(.numberPad)
                    .padding(.horizontal, 10)
                    .padding(.vertical, 6)
                    .background(AppTheme.surfaceElevated)
                    .cornerRadius(8)
                    .foregroundColor(AppTheme.textPrimary)
                    .frame(width: 80)
                    .onChange(of: customThresholdText) { newValue in
                        if let parsed = Int(newValue), parsed >= 10, parsed <= 2000 {
                            settings.distanceThresholdMeters = parsed
                        }
                    }
            }
        }
        .darkCard()
    }

    private var autoClearCard: some View {
        VStack(alignment: .leading, spacing: 10) {
            Text(isId ? "Hapus Otomatis Notifikasi" : "Auto-Clear Notification")
                .font(.subheadline.weight(.semibold))
                .foregroundColor(AppTheme.textPrimary)

            HStack(spacing: 8) {
                ForEach([0, 5, 10, 15, 30], id: \.self) { sec in
                    presetButton(
                        label: sec == 0 ? (isId ? "Mati" : "Off") : "\(sec)s",
                        isSelected: settings.autoClearSeconds == sec
                    ) {
                        settings.autoClearSeconds = sec
                    }
                }
            }
        }
        .darkCard()
    }

    private var languageAndTransportCard: some View {
        VStack(alignment: .leading, spacing: 12) {
            Text(isId ? "Bahasa & Mode Rute" : "Language & Route Mode")
                .font(.subheadline.weight(.semibold))
                .foregroundColor(AppTheme.textPrimary)

            Picker(isId ? "Bahasa" : "Language", selection: $settings.notificationLanguage) {
                ForEach(NotificationLanguage.allCases, id: \.self) { lang in
                    Text(lang.displayName).tag(lang)
                }
            }
            .pickerStyle(.segmented)

            Picker(isId ? "Transportasi" : "Transport", selection: $settings.transportMode) {
                ForEach(TransportMode.allCases, id: \.self) { mode in
                    Text(mode.label(isIndonesian: isId)).tag(mode)
                }
            }
            .pickerStyle(.segmented)
        }
        .darkCard()
    }

    private var displayOptionsCard: some View {
        VStack(alignment: .leading, spacing: 10) {
            Text(isId ? "Isi Notifikasi Watch" : "Watch Notification Content")
                .font(.subheadline.weight(.semibold))
                .foregroundColor(AppTheme.textPrimary)

            Toggle(isId ? "Tampilkan nama jalan" : "Show street name", isOn: $settings.showStreetName)
                .tint(AppTheme.navBlueLight)
            Toggle(isId ? "Tampilkan ETA" : "Show ETA", isOn: $settings.showEta)
                .tint(AppTheme.navBlueLight)
            Toggle(isId ? "Tampilkan sisa jarak rute" : "Show remaining trip distance", isOn: $settings.showTripDistance)
                .tint(AppTheme.navBlueLight)
        }
        .foregroundColor(AppTheme.textPrimary)
        .darkCard()
    }

    private var phoneNotificationCard: some View {
        VStack(alignment: .leading, spacing: 10) {
            Text(isId ? "Perilaku di iPhone" : "iPhone Notification Behavior")
                .font(.subheadline.weight(.semibold))
                .foregroundColor(AppTheme.textPrimary)

            Toggle(isId ? "Banner saat aplikasi terbuka" : "Foreground banner", isOn: $settings.phoneBanner)
                .tint(AppTheme.navBlueLight)
            Toggle(isId ? "Suara / getar iPhone" : "Phone sound / haptic", isOn: $settings.phoneSound)
                .tint(AppTheme.navBlueLight)
        }
        .foregroundColor(AppTheme.textPrimary)
        .darkCard()
    }

    private func presetButton(label: String, isSelected: Bool, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Text(label)
                .font(.caption.weight(.medium))
                .foregroundColor(isSelected ? .white : AppTheme.textSecondary)
                .frame(maxWidth: .infinity)
                .padding(.vertical, 8)
                .background(isSelected ? AppTheme.navBlue : AppTheme.surfaceElevated)
                .cornerRadius(8)
        }
    }
}
