import SwiftUI

enum AppThemePalette: String, CaseIterable, Identifiable, Codable {
    case contemporary
    case editorial
    case midnight
    case calm

    var id: String { rawValue }

    var label: String {
        switch self {
        case .contemporary: "Contemporary"
        case .editorial: "Editorial"
        case .midnight: "Midnight"
        case .calm: "Calm"
        }
    }

    var darkOnly: Bool { self == .midnight }
}

enum AppThemeMode: String, CaseIterable, Identifiable, Codable {
    case system
    case light
    case dark

    var id: String { rawValue }

    var label: String {
        switch self {
        case .system: "System"
        case .light: "Light"
        case .dark: "Dark"
        }
    }
}

struct ThemeColors: Sendable {
    let name: String
    let isDark: Bool
    let bgCanvas: Color
    let surfaceCard: Color
    let surfaceElevated: Color
    let surfaceSelected: Color
    let borderSubtle: Color
    let primary: Color
    let onPrimary: Color
    let accent: Color
    let accentWarm: Color
    let textPrimary: Color
    let textSecondary: Color
    let textMuted: Color
    let statusSuccess: Color
    let statusDanger: Color
    let statusDangerBg: Color
}

enum DesignTokens {
    static let contemporaryLight = ThemeColors(
        name: "Contemporary Light",
        isDark: false,
        bgCanvas: Color(hex: 0xF4F6F1),
        surfaceCard: Color(hex: 0xFFFFFF),
        surfaceElevated: Color(hex: 0xEAF0EA),
        surfaceSelected: Color(hex: 0xE0EFE7),
        borderSubtle: Color(hex: 0xCED8D0),
        primary: Color(hex: 0x123D35),
        onPrimary: Color(hex: 0xFFFFFF),
        accent: Color(hex: 0x2A6B5A),
        accentWarm: Color(hex: 0x8A5A2B),
        textPrimary: Color(hex: 0x17231F),
        textSecondary: Color(hex: 0x4A5750),
        textMuted: Color(hex: 0x5B685F),
        statusSuccess: Color(hex: 0x1F6D4A),
        statusDanger: Color(hex: 0xB42318),
        statusDangerBg: Color(hex: 0xFDECEC)
    )

    static let contemporaryDark = ThemeColors(
        name: "Contemporary Dark",
        isDark: true,
        bgCanvas: Color(hex: 0x101715),
        surfaceCard: Color(hex: 0x18211E),
        surfaceElevated: Color(hex: 0x202B27),
        surfaceSelected: Color(hex: 0x243A32),
        borderSubtle: Color(hex: 0x35433D),
        primary: Color(hex: 0x286C50),
        onPrimary: Color(hex: 0xFFFFFF),
        accent: Color(hex: 0x89D5B5),
        accentWarm: Color(hex: 0xE2B26B),
        textPrimary: Color(hex: 0xEAF0EC),
        textSecondary: Color(hex: 0xB6C2BB),
        textMuted: Color(hex: 0x93A29A),
        statusSuccess: Color(hex: 0x7AD0A6),
        statusDanger: Color(hex: 0xF59B94),
        statusDangerBg: Color(hex: 0x381C1B)
    )

    static let editorialLight = ThemeColors(
        name: "Editorial Light",
        isDark: false,
        bgCanvas: Color(hex: 0xF7F1E3),
        surfaceCard: Color(hex: 0xFFFBF2),
        surfaceElevated: Color(hex: 0xEDE3CE),
        surfaceSelected: Color(hex: 0xE6ECDF),
        borderSubtle: Color(hex: 0xD6C8AE),
        primary: Color(hex: 0x1B4338),
        onPrimary: Color(hex: 0xFFFBF2),
        accent: Color(hex: 0x2A6B5A),
        accentWarm: Color(hex: 0x7E4F22),
        textPrimary: Color(hex: 0x231D15),
        textSecondary: Color(hex: 0x594E40),
        textMuted: Color(hex: 0x665A4B),
        statusSuccess: Color(hex: 0x216645),
        statusDanger: Color(hex: 0x9E2A2B),
        statusDangerBg: Color(hex: 0xFBE9E7)
    )

    static let editorialDark = ThemeColors(
        name: "Editorial Dark",
        isDark: true,
        bgCanvas: Color(hex: 0x191612),
        surfaceCard: Color(hex: 0x221E18),
        surfaceElevated: Color(hex: 0x2C271F),
        surfaceSelected: Color(hex: 0x2A332B),
        borderSubtle: Color(hex: 0x423A2F),
        primary: Color(hex: 0x2A6B5A),
        onPrimary: Color(hex: 0xFFFBF2),
        accent: Color(hex: 0xE5BE75),
        accentWarm: Color(hex: 0xD9A86C),
        textPrimary: Color(hex: 0xF3ECE0),
        textSecondary: Color(hex: 0xC7BAA4),
        textMuted: Color(hex: 0xA69984),
        statusSuccess: Color(hex: 0x84CFA6),
        statusDanger: Color(hex: 0xF29E96),
        statusDangerBg: Color(hex: 0x3B1E1B)
    )

    static let midnightDark = ThemeColors(
        name: "Midnight Dark",
        isDark: true,
        bgCanvas: Color(hex: 0x0A1714),
        surfaceCard: Color(hex: 0x102420),
        surfaceElevated: Color(hex: 0x16312B),
        surfaceSelected: Color(hex: 0x1D4239),
        borderSubtle: Color(hex: 0x284A42),
        primary: Color(hex: 0x246352),
        onPrimary: Color(hex: 0xFFFFFF),
        accent: Color(hex: 0xF6CD72),
        accentWarm: Color(hex: 0xE8B968),
        textPrimary: Color(hex: 0xEDF4F0),
        textSecondary: Color(hex: 0xB5C9C1),
        textMuted: Color(hex: 0x8FA89E),
        statusSuccess: Color(hex: 0x7ED8B2),
        statusDanger: Color(hex: 0xF7A199),
        statusDangerBg: Color(hex: 0x381A1A)
    )

    static let calmLight = ThemeColors(
        name: "Calm Light",
        isDark: false,
        bgCanvas: Color(hex: 0xF3F4F2),
        surfaceCard: Color(hex: 0xFAFBFA),
        surfaceElevated: Color(hex: 0xE8ECE9),
        surfaceSelected: Color(hex: 0xDFE8E4),
        borderSubtle: Color(hex: 0xD5DCD7),
        primary: Color(hex: 0x234840),
        onPrimary: Color(hex: 0xFFFFFF),
        accent: Color(hex: 0x346256),
        accentWarm: Color(hex: 0x7C5630),
        textPrimary: Color(hex: 0x1E2523),
        textSecondary: Color(hex: 0x525C58),
        textMuted: Color(hex: 0x606A66),
        statusSuccess: Color(hex: 0x2B6A4F),
        statusDanger: Color(hex: 0xA63232),
        statusDangerBg: Color(hex: 0xF9ECEC)
    )

    static let calmDark = ThemeColors(
        name: "Calm Dark",
        isDark: true,
        bgCanvas: Color(hex: 0x151817),
        surfaceCard: Color(hex: 0x1E2221),
        surfaceElevated: Color(hex: 0x272C2A),
        surfaceSelected: Color(hex: 0x263530),
        borderSubtle: Color(hex: 0x363E3B),
        primary: Color(hex: 0x2F6254),
        onPrimary: Color(hex: 0xFFFFFF),
        accent: Color(hex: 0x98CEB8),
        accentWarm: Color(hex: 0xCFA66E),
        textPrimary: Color(hex: 0xE6EAE8),
        textSecondary: Color(hex: 0xB2BBB7),
        textMuted: Color(hex: 0x909B96),
        statusSuccess: Color(hex: 0x87C9AB),
        statusDanger: Color(hex: 0xEFA29C),
        statusDangerBg: Color(hex: 0x331E1D)
    )

    static func resolve(palette: AppThemePalette, mode: AppThemeMode, systemIsDark: Bool) -> ThemeColors {
        let isDark: Bool = switch mode {
        case .system: systemIsDark
        case .light: false
        case .dark: true
        }
        return switch palette {
        case .contemporary: isDark ? contemporaryDark : contemporaryLight
        case .editorial: isDark ? editorialDark : editorialLight
        case .midnight: isDark ? midnightDark : contemporaryLight
        case .calm: isDark ? calmDark : calmLight
        }
    }

    static let malayalamFontName = "NotoSansMalayalam-Regular"
}

enum TranslationLanguage: String, CaseIterable, Identifiable, Codable {
    case english = "en"
    case malayalam = "ml"

    var id: String { rawValue }
    var label: String {
        switch self {
        case .english: "English"
        case .malayalam: "Malayalam"
        }
    }
}

enum ReadingMode: String, CaseIterable, Identifiable, Codable {
    case comfortable
    case mushaf
    case focus

    var id: String { rawValue }
    var label: String {
        switch self {
        case .comfortable: "Comfortable"
        case .mushaf: "Mushaf"
        case .focus: "Focus"
        }
    }
}

enum WallpaperPreset: String, CaseIterable, Identifiable, Codable {
    case forest, black, white, navy, plum, sand, slate

    var id: String { rawValue }
    var label: String { rawValue.capitalized }

    var backgroundHex: UInt32 {
        switch self {
        case .forest: 0x123D35
        case .black: 0x0B0D0C
        case .white: 0xF7F8F5
        case .navy: 0x122238
        case .plum: 0x3A1E35
        case .sand: 0xF2E5C6
        case .slate: 0x263238
        }
    }

    var isLight: Bool { self == .white || self == .sand }
    var backgroundColor: Color { Color(hex: backgroundHex) }
    var foregroundColor: Color { isLight ? Color(hex: 0x17231F) : Color(hex: 0xF4F6F1) }
    var mutedColor: Color { isLight ? Color(hex: 0x4A5750) : Color(hex: 0xB8C7C0) }
}

extension Color {
    init(hex: UInt32, alpha: Double = 1.0) {
        let r = Double((hex >> 16) & 0xFF) / 255.0
        let g = Double((hex >> 8) & 0xFF) / 255.0
        let b = Double(hex & 0xFF) / 255.0
        self.init(.sRGB, red: r, green: g, blue: b, opacity: alpha)
    }
}

@Observable
@MainActor
final class ThemeManager {
    var palette: AppThemePalette {
        didSet { UserDefaults.standard.set(palette.rawValue, forKey: "app_theme_palette") }
    }
    var mode: AppThemeMode {
        didSet { UserDefaults.standard.set(mode.rawValue, forKey: "theme_mode") }
    }

    init() {
        let savedPalette = UserDefaults.standard.string(forKey: "app_theme_palette")
        self.palette = AppThemePalette(rawValue: savedPalette ?? "") ?? .midnight
        let savedMode = UserDefaults.standard.string(forKey: "theme_mode")
        self.mode = AppThemeMode(rawValue: savedMode ?? "") ?? .dark
    }

    func colors(systemColorScheme: ColorScheme) -> ThemeColors {
        DesignTokens.resolve(palette: palette, mode: mode, systemIsDark: systemColorScheme == .dark)
    }

    var preferredColorScheme: ColorScheme? {
        switch mode {
        case .system: nil
        case .light: .light
        case .dark: .dark
        }
    }
}

struct EditorialCardStyle: ViewModifier {
    let colors: ThemeColors
    var radius: CGFloat = 18

    func body(content: Content) -> some View {
        content
            .background(
                RoundedRectangle(cornerRadius: radius, style: .continuous)
                    .fill(colors.surfaceCard)
            )
            .overlay(
                RoundedRectangle(cornerRadius: radius, style: .continuous)
                    .strokeBorder(colors.borderSubtle, lineWidth: 1)
            )
    }
}

extension View {
    func editorialCard(colors: ThemeColors, radius: CGFloat = 18) -> some View {
        modifier(EditorialCardStyle(colors: colors, radius: radius))
    }
}
