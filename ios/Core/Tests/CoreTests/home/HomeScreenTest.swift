import Core
import XCTest

final class HomeScreenTest: XCTestCase {
    func testOnAPhoneThePictureIsAFifthOfTheHeight() {
        // 1080 by 2400 pixels at 2.625 pixels per point: a fifth of the height fits the width easily.
        XCTAssertEqual(480, HomeScreen.logoHeight(1080, 2400, density: 2.625))
    }

    func testOnANarrowTallScreenThePictureStaysNarrowerThanTheColumn() {
        // A fifth of 2400 pixels would be wider than the 720 pixels of the screen less its sides.
        let density: Float = 2
        let height = HomeScreen.logoHeight(720, 2400, density: density)
        let width = Float(height) * Manger.width / Manger.height
        XCTAssertLessThanOrEqual(width, 720 - 40 * density)
        XCTAssertLessThan(height, 2400 / 5)
    }

    func testOnATinyScreenThePictureKeepsItsSmallestSize() {
        XCTAssertEqual(96, HomeScreen.logoHeight(320, 300, density: 1))
    }

    func testBarsWithRoomEnoughLeaveThePictureAsItIs() {
        XCTAssertEqual(240, HomeScreen.shrunkLogo(logo: 240, chart: 200, least: 120, gone: 96))
    }

    func testBarsShortOfRoomTakeItFromThePicture() {
        // The bars lack 70 pixels: the picture gives them up.
        XCTAssertEqual(170, HomeScreen.shrunkLogo(logo: 240, chart: 50, least: 120, gone: 96))
    }

    func testAPictureThatWouldBeAStampIsLeftOut() {
        XCTAssertEqual(0, HomeScreen.shrunkLogo(logo: 140, chart: 50, least: 120, gone: 96))
    }

    func testAPictureLeftOutStaysOut() {
        XCTAssertEqual(0, HomeScreen.shrunkLogo(logo: 0, chart: 10, least: 120, gone: 96))
    }
}
