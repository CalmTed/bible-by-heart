import Core
import Foundation
import XCTest

final class PaletteTest: XCTestCase {
    private let palettes: [(String, Palette)] = [
        ("dark", .dark), ("light", .light), ("dark red", .darkRed), ("light red", .lightRed),
    ]

    /// The WCAG contrast ratio of two opaque colors, from 1 (same) to 21 (black on white).
    private func contrast(_ a: UInt32, _ b: UInt32) -> Double {
        let la = luminance(a)
        let lb = luminance(b)
        return (max(la, lb) + 0.05) / (min(la, lb) + 0.05)
    }

    private func luminance(_ color: UInt32) -> Double {
        func channel(_ shift: UInt32) -> Double {
            let c = Double((color >> shift) & 0xFF) / 255
            return c <= 0.03928 ? c / 12.92 : pow((c + 0.055) / 1.055, 2.4)
        }
        return 0.2126 * channel(16) + 0.7152 * channel(8) + 0.0722 * channel(0)
    }

    private func assertContrast(_ name: String, _ minimum: Double, _ pick: (Palette) -> UInt32) {
        for (appearance, palette) in palettes {
            for ground in [palette.background, palette.surface] {
                let ratio = contrast(pick(palette), ground)
                XCTAssertGreaterThanOrEqual(ratio, minimum, "\(name) in \(appearance)")
            }
        }
    }

    /// The hue in degrees; reds just below 360 come out negative, so every red sits near 0.
    private func hue(_ color: UInt32) -> Double {
        let r = Int((color >> 16) & 0xFF)
        let g = Int((color >> 8) & 0xFF)
        let b = Int(color & 0xFF)
        let high = max(r, g, b)
        let span = Double(high - min(r, g, b))
        let h: Double
        if high == r {
            h = 60 * Double(g - b) / span
        } else if high == g {
            h = 60 * (2 + Double(b - r) / span)
        } else {
            h = 60 * (4 + Double(r - g) / span)
        }
        return h > 300 ? h - 360 : h
    }

    func testTextReadsOnBackgroundAndSurfaces() { assertContrast("text", 4.5) { $0.text } }

    func testSecondTextReadsOnBackgroundAndSurfaces() { assertContrast("textSecond", 3) { $0.textSecond } }

    func testAccentReadsOnBackgroundAndSurfaces() { assertContrast("accent", 3) { $0.accent } }

    func testAttentionReadsOnBackgroundAndSurfaces() { assertContrast("attention", 3) { $0.attention } }

    func testTextReadsOnBothEndsOfTheFilledGradient() {
        for (appearance, palette) in palettes {
            for stop in [palette.gradientTop, palette.gradientBottom] {
                XCTAssertGreaterThanOrEqual(contrast(palette.onAccent, stop), 3, "text on gradient in \(appearance)")
            }
        }
    }

    /// A calendar's day is the gradient at a share of its strength over the background.
    func testACalendarsDayReadsAtEveryShade() {
        for (appearance, palette) in palettes {
            for stop in [palette.gradientTop, palette.gradientBottom] {
                for percent in 0...100 {
                    let share = Float(percent) / 100
                    let ratio = contrast(palette.onAccent(share), blend(palette.background, stop, share))
                    XCTAssertGreaterThanOrEqual(ratio, 3, "\(appearance) at \(share)")
                }
            }
        }
    }

    /// A day of more verses is always further from the empty mark: darker on white, brighter on dark.
    func testTheRedsHeatmapGrowsWithEveryTone() {
        let light = (0...Heatmap.tones).map { luminance(Heatmap.color(.lightRed, $0)) }
        XCTAssertEqual(light.sorted(by: >), light)
        let dark = (1...Heatmap.tones).map { luminance(Heatmap.color(.darkRed, $0)) }
        XCTAssertEqual(dark.sorted(), dark)
    }

    func testTextReadsOnBothEndsOfTheDangerGradient() {
        for (appearance, palette) in palettes {
            for stop in [palette.dangerTop, palette.dangerBottom] {
                XCTAssertGreaterThanOrEqual(contrast(palette.text, stop), 3, "text on danger in \(appearance)")
            }
        }
    }

    /// Empty marks are light, yet still show as shapes on the white background and on cards.
    func testEmptyMarksShowOnBackgroundAndSurfaces() { assertContrast("emptyMark", 1.3) { $0.emptyMark } }

    /// The milestone cup is a plain yellow that still shows as a shape on the background and on cards.
    func testTheTrophyIsAYellowThatShows() {
        assertContrast("trophy", 1.5) { $0.trophy }
        for (appearance, palette) in palettes {
            XCTAssertTrue((40.0...60.0).contains(hue(palette.trophy)), "trophy hue in \(appearance)")
        }
    }

    /// Disabled buttons and tag chips put the second text on the empty-mark gray.
    func testSecondTextReadsOnEmptyMarks() {
        for (appearance, palette) in palettes {
            XCTAssertGreaterThanOrEqual(contrast(palette.textSecond, palette.emptyMark), 3, "in \(appearance)")
        }
    }

    func testAttentionAndDangerAreToldApartFromTheAccentByRedAndAmber() {
        for (appearance, palette) in palettes {
            let warning = [palette.attention, palette.dangerTop, palette.dangerBottom]
            let accent = [palette.accent, palette.gradientTop, palette.gradientBottom]
            let (reds, ambers) = appearance.hasSuffix("red") ? (accent, warning) : (warning, accent)
            for red in reds {
                XCTAssertTrue((-15.0...16.0).contains(hue(red)), "red in \(appearance): \(hue(red))")
            }
            for amber in ambers {
                XCTAssertTrue((22.0...50.0).contains(hue(amber)), "amber in \(appearance): \(hue(amber))")
            }
        }
    }

    func testRedTakesTheAmbersPlaceFromGoodFridayToEasterSundayOnly() throws {
        for day in ["2027-03-26", "2027-03-27", "2027-03-28"] {
            XCTAssertEqual(.lightRed, Palette.of(isDark: false, try LocalTimes.date(day)), day)
            XCTAssertEqual(.darkRed, Palette.of(isDark: true, try LocalTimes.date(day)), day)
        }
        for day in ["2027-03-25", "2027-03-29"] {
            XCTAssertEqual(.light, Palette.of(isDark: false, try LocalTimes.date(day)), day)
            XCTAssertEqual(.dark, Palette.of(isDark: true, try LocalTimes.date(day)), day)
        }
    }

    func testLightBackgroundIsWhite() {
        XCTAssertEqual(0xFFFF_FFFF, Palette.light.background)
    }

    func testEveryColorButTheBackdropIsOpaque() {
        for (appearance, palette) in palettes {
            let opaque = [
                palette.background, palette.surface, palette.text, palette.textSecond,
                palette.accent, palette.attention, palette.gradientTop, palette.gradientBottom,
                palette.dangerTop, palette.dangerBottom, palette.emptyMark,
            ]
            for color in opaque {
                XCTAssertEqual(0xFF, color >> 24, "\(appearance) has a translucent color")
            }
            XCTAssertLessThan(palette.backdrop >> 24, 0xFF, "\(appearance) backdrop is opaque")
        }
    }

    func testSelectionIsTheAccentAtAThird() {
        XCTAssertEqual(0x559A_5A00, Palette.light.selection)
    }

    func testBlendRunsChannelByChannel() {
        XCTAssertEqual(0x8040_2010, blend(0x0000_0000, 0xFF80_4020, 0.505))
        XCTAssertEqual(Palette.dark.text, blend(Palette.dark.text, Palette.light.text, 0))
    }
}
