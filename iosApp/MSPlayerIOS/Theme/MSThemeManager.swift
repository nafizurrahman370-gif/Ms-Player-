import SwiftUI

/// Mirrors shared/src/commonMain/kotlin/com/msplayer/shared/SharedThemeModels.kt
public enum MSThemeMode: String, CaseIterable, Identifiable, Codable {
    case light = "LIGHT"
    case dark = "DARK"
    case system = "SYSTEM"

    public var id: String { rawValue }

    public var label: String {
        switch self {
        case .light: return "Light Mode"
        case .dark: return "Dark Mode"
        case .system: return "System Default"
        }
    }

    public var subtitle: String {
        switch self {
        case .light: return "Crisp Alabaster studio surfaces for bright environments"
        case .dark: return "Obsidian cinema glass optimized for OLED & night viewing"
        case .system: return "Automatically matches your iPhone or iPad appearance"
        }
    }

    public var preferredColorScheme: ColorScheme? {
        switch self {
        case .light: return .light
        case .dark: return .dark
        case .system: return nil
        }
    }
}

public enum MSAccentPalette: String, CaseIterable, Identifiable, Codable {
    case cyan = "CYAN"
    case violet = "VIOLET"
    case coral = "CORAL"
    case emerald = "EMERALD"
    case amber = "AMBER"

    public var id: String { rawValue }

    public var label: String {
        switch self {
        case .cyan: return "Electric Cyan"
        case .violet: return "Neon Violet"
        case .coral: return "Sunset Coral"
        case .emerald: return "Emerald Pulse"
        case .amber: return "Cinema Gold"
        }
    }

    public var primaryColor: Color {
        switch self {
        case .cyan: return Color(hex: 0x00E5FF)
        case .violet: return Color(hex: 0xA855F7)
        case .coral: return Color(hex: 0xFF5C77)
        case .emerald: return Color(hex: 0x10B981)
        case .amber: return Color(hex: 0xF59E0B)
        }
    }

    public var secondaryColor: Color {
        switch self {
        case .cyan: return Color(hex: 0xFF5C77)
        case .violet: return Color(hex: 0x38BDF8)
        case .coral: return Color(hex: 0xFFB300)
        case .emerald: return Color(hex: 0x00E5FF)
        case .amber: return Color(hex: 0xFB7185)
        }
    }
}

/// Central iOS ThemeManager persisted in UserDefaults so Light/Dark/System survives restarts.
public final class MSThemeManager: ObservableObject {
    @AppStorage("ms_player_theme_mode") public var themeModeRaw: String = MSThemeMode.system.rawValue {
        willSet { objectWillChange.send() }
    }
    @AppStorage("ms_player_accent_palette") public var accentRaw: String = MSAccentPalette.cyan.rawValue {
        willSet { objectWillChange.send() }
    }

    public init() {}

    public var themeMode: MSThemeMode {
        get { MSThemeMode(rawValue: themeModeRaw) ?? .system }
        set { themeModeRaw = newValue.rawValue }
    }

    public var accentPalette: MSAccentPalette {
        get { MSAccentPalette(rawValue: accentRaw) ?? .cyan }
        set { accentRaw = newValue.rawValue }
    }

    public func canvasColor(for colorScheme: ColorScheme) -> Color {
        colorScheme == .dark ? Color(hex: 0x090B10) : Color(hex: 0xF4F6FA)
    }

    public func surfaceColor(for colorScheme: ColorScheme) -> Color {
        colorScheme == .dark ? Color(hex: 0x161C2A) : Color.white
    }

    public func textPrimary(for colorScheme: ColorScheme) -> Color {
        colorScheme == .dark ? Color(hex: 0xF1F5F9) : Color(hex: 0x0F172A)
    }

    public func textSecondary(for colorScheme: ColorScheme) -> Color {
        colorScheme == .dark ? Color(hex: 0x94A3B8) : Color(hex: 0x475569)
    }
}

public extension Color {
    init(hex: UInt32, alpha: Double = 1.0) {
        let r = Double((hex >> 16) & 0xFF) / 255.0
        let g = Double((hex >> 8) & 0xFF) / 255.0
        let b = Double(hex & 0xFF) / 255.0
        self.init(.sRGB, red: r, green: g, blue: b, opacity: alpha)
    }
}
