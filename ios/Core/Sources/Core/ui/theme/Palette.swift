/// The colors of one appearance, as ARGB numbers (`0xAARRGGBB`), equal to Android's. Plain
/// numbers, so the palettes are checked in tests without UIKit.
public struct Palette: Equatable, Sendable {
    /// Behind everything.
    public let background: UInt32
    /// Cards, inputs and other raised parts.
    public let surface: UInt32
    /// A translucent layer that dims the screen behind a sheet or dialog.
    public let backdrop: UInt32
    public let text: UInt32
    public let textSecond: UInt32
    /// Amber, red at Easter, for text and small marks on the background and surfaces.
    public let accent: UInt32
    /// A red, amber at Easter, for guidance that something needs attention, such as repeating.
    public let attention: UInt32
    /// The accent gradient on filled buttons and marks, running top to bottom.
    public let gradientTop: UInt32
    public let gradientBottom: UInt32
    /// Text and icons on the accent gradient.
    public let onAccent: UInt32
    /// The red gradient, amber at Easter, on filled buttons for destructive actions.
    public let dangerTop: UInt32
    public let dangerBottom: UInt32
    /// A mark that is not filled yet, such as an untrained day or an unreached level.
    public let emptyMark: UInt32
    /// The yellow of the milestone cup.
    public let trophy: UInt32

    /// The gradient is deep enough for the light text on filled buttons.
    public static let dark = Palette(
        background: 0xFF2A_2622,
        surface: 0xFF33_2E28,
        backdrop: 0x992A_2622,
        text: 0xFFF2_ECE4,
        textSecond: 0xFFA8_9F94,
        accent: 0xFFE8_A23A,
        attention: 0xFFE5_534B,
        gradientTop: 0xFFB0_7318,
        gradientBottom: 0xFFB3_5A1C,
        onAccent: 0xFFF2_ECE4,
        dangerTop: 0xFFE5_3B3B,
        dangerBottom: 0xFFC8_383F,
        emptyMark: 0xFF4A_433B,
        trophy: 0xFFFF_C814
    )

    /// Text colors are darker than the gradient, so they read on the white background.
    public static let light = Palette(
        background: 0xFFFF_FFFF,
        surface: 0xFFF8_F3EA,
        backdrop: 0x99E8_DFD2,
        text: 0xFF3A_322A,
        textSecond: 0xFF7A_6E62,
        accent: 0xFF9A_5A00,
        attention: 0xFFC0_392B,
        gradientTop: 0xFFFF_D66E,
        gradientBottom: 0xFFFF_A94D,
        onAccent: 0xFF3A_322A,
        dangerTop: 0xFFE7_7D7B,
        dangerBottom: 0xFFE4_9278,
        emptyMark: 0xFFDD_D2C1,
        trophy: 0xFFF0_B400
    )

    /// The colors on Good Friday and the Saturday after it: a deep red, as of blood.
    public static let darkRed = dark.red(accent: 0xFFDE_4249, gradientTop: 0xFF8E_1019, gradientBottom: 0xFFB5_1820)
    public static let lightRed = light.red(accent: 0xFF75_0A12, gradientTop: 0xFFB5_121C, gradientBottom: 0xFF8E_0D17)

    /// The light text on the deep red.
    private static let onRed: UInt32 = 0xFFFF_F6EE

    /// The share of the gradient's strength from which its own text reads better than the usual one.
    private static let deepFill: Float = 0.6

    /// Text on the accent gradient drawn at `share` of its strength, as a calendar's day is: pale
    /// fills take the usual text, deep ones `onAccent`.
    public func onAccent(_ share: Float) -> UInt32 { share >= Self.deepFill ? onAccent : text }

    /// The colors of the appearance on `day`; every theme takes its palette here.
    public static func of(isDark: Bool, _ day: LocalDate) -> Palette {
        Easter.isRed(day) ? (isDark ? .darkRed : .lightRed) : (isDark ? .dark : .light)
    }

    /// This palette with red in the amber's place. What asks for attention and what removes
    /// something take the amber instead, so they are still told apart from everything else.
    private func red(accent: UInt32, gradientTop: UInt32, gradientBottom: UInt32) -> Palette {
        Palette(
            background: background,
            surface: surface,
            backdrop: backdrop,
            text: text,
            textSecond: textSecond,
            accent: accent,
            attention: self.accent,
            gradientTop: gradientTop,
            gradientBottom: gradientBottom,
            onAccent: Self.onRed,
            dangerTop: self.gradientTop,
            dangerBottom: self.gradientBottom,
            emptyMark: emptyMark,
            trophy: trophy
        )
    }

    /// Selected text is marked by the accent at about a third of its strength.
    public var selection: UInt32 { accent & 0x00FF_FFFF | 0x5500_0000 }
}
