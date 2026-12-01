import SwiftUI

enum AppTheme {
    static let bgDark = Color(hex: 0x0B0C0F)
    static let surfaceDark = Color(hex: 0x14161A)
    static let surfaceElevated = Color(hex: 0x1B1E23)
    static let textPrimary = Color(hex: 0xF5F7FA)
    static let textSecondary = Color(hex: 0xA7ADB7)
    static let textMuted = Color(hex: 0x727985)
    static let borderSubtle = Color(hex: 0x252A31)
    static let statusPositive = Color(hex: 0x76D69A)
    static let statusWarning = Color(hex: 0xF0C674)
    static let statusError = Color(hex: 0xF17878)
    static let navBlue = Color(hex: 0x1A73E8)
    static let navBlueLight = Color(hex: 0x4285F4)
}

extension Color {
    init(hex: UInt, alpha: Double = 1.0) {
        let red = Double((hex >> 16) & 0xFF) / 255.0
        let green = Double((hex >> 8) & 0xFF) / 255.0
        let blue = Double(hex & 0xFF) / 255.0
        self.init(.sRGB, red: red, green: green, blue: blue, opacity: alpha)
    }
}

struct DarkCardModifier: ViewModifier {
    var elevated: Bool = false

    func body(content: Content) -> some View {
        content
            .padding(16)
            .background(elevated ? AppTheme.surfaceElevated : AppTheme.surfaceDark)
            .cornerRadius(14)
            .overlay(
                RoundedRectangle(cornerRadius: 14)
                    .stroke(AppTheme.borderSubtle, lineWidth: 1)
            )
    }
}

extension View {
    func darkCard(elevated: Bool = false) -> some View {
        modifier(DarkCardModifier(elevated: elevated))
    }
}
