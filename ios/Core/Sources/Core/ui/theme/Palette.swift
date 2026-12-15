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
    /// Amber for text and small marks on the background and surfaces.
    public let accent: UInt32
    /// A red for guidance that something needs attention, such as repeating.
    public let attention: UInt32
    /// The accent gradient on filled buttons and marks, running top to bottom.
    public let gradientTop: UInt32
    public let gradientBottom: UInt32
    /// The red gradient on filled buttons for destructive actions.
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
        dangerTop: 0xFFE7_7D7B,
        dangerBottom: 0xFFE4_9278,
        emptyMark: 0xFFDD_D2C1,
        trophy: 0xFFF0_B400
    )

    /// Selected text is marked by the accent at about a third of its strength.
    public var selection: UInt32 { accent & 0x00FF_FFFF | 0x5500_0000 }
}
