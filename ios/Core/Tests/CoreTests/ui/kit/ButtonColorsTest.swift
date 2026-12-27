import Core
import XCTest

final class ButtonColorsTest: XCTestCase {
    private let palettes: [Palette] = [.dark, .light, .darkRed, .lightRed]

    func testPrimaryIsFilledWithTheAccentGradient() {
        for p in palettes {
            XCTAssertEqual(
                ButtonColors(top: p.gradientTop, bottom: p.gradientBottom, outlined: false, text: p.onAccent),
                .of(.primary, enabled: true, palette: p))
        }
    }

    func testSecondaryHasTheGradientOutline() {
        for p in palettes {
            XCTAssertEqual(
                ButtonColors(top: p.gradientTop, bottom: p.gradientBottom, outlined: true, text: p.text),
                .of(.secondary, enabled: true, palette: p))
        }
    }

    func testDangerIsFilledRed() {
        for p in palettes {
            XCTAssertEqual(
                ButtonColors(top: p.dangerTop, bottom: p.dangerBottom, outlined: false, text: p.text),
                .of(.danger, enabled: true, palette: p))
        }
    }

    /// A disabled button never shows the accent or the red, so it never looks like an invitation.
    func testADisabledButtonOfAnyKindIsAQuietFlatPlate() {
        for p in palettes {
            let loud: Set<UInt32> = [p.gradientTop, p.gradientBottom, p.dangerTop, p.dangerBottom]
            for kind in ButtonKind.allCases {
                let colors = ButtonColors.of(kind, enabled: false, palette: p)
                XCTAssertFalse(colors.outlined, "\(kind) outlined")
                XCTAssertTrue(!loud.contains(colors.top) && !loud.contains(colors.bottom), "\(kind) fill")
                // The plate is the empty-mark gray, which shows on the background and on cards.
                XCTAssertEqual(p.emptyMark, colors.top, "\(kind) plate")
                XCTAssertEqual(p.emptyMark, colors.bottom, "\(kind) plate")
                XCTAssertEqual(p.textSecond, colors.text, "\(kind) label")
            }
        }
    }
}
