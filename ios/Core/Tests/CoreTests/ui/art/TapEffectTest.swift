import Core
import XCTest

final class TapEffectTest: XCTestCase {
    private let line: UInt32 = 0xFF12_3456

    func testATrackHoldsItsFirstValueBeforeAndItsLastValueAfterItsKeys() {
        let track = TapEffect.Track(TapEffect.Key(0.2, 5), TapEffect.Key(0.6, 9, .linear))
        XCTAssertEqual(5, track.at(0))
        XCTAssertEqual(9, track.at(1))
    }

    func testATrackBetweenKeysStartsAndEndsOnTheKeyValues() {
        let track = TapEffect.Track(TapEffect.Key(0, 0), TapEffect.Key(1, 10, .linear))
        XCTAssertEqual(0, track.at(0))
        XCTAssertEqual(5, track.at(0.5), accuracy: 1e-5)
        XCTAssertEqual(10, track.at(1))
    }

    func testEveryEasingStartsAtZeroAndEndsAtOne() {
        for ease in TapEffect.Ease.allCases {
            XCTAssertEqual(0, ease.of(0), accuracy: 1e-5, "\(ease) at 0")
            XCTAssertEqual(1, ease.of(1), accuracy: 1e-5, "\(ease) at 1")
        }
    }

    func testOutBackOvershootsBeforeItSettles() {
        XCTAssertGreaterThan(TapEffect.Ease.outBack.of(0.7), 1)
    }

    func testTheSwordEffectEndsWithItsMovingPiecesHidden() {
        assertLayersHiddenAtEnd(Sword.tapEffect(trainedToday: true, lineColor: line))
        assertLayersHiddenAtEnd(Sword.tapEffect(trainedToday: false, lineColor: line))
    }

    func testTheMangerEffectEndsWithItsMovingPiecesHidden() {
        assertLayersHiddenAtEnd(Manger.tapEffect(trainedToday: true, lineColor: line))
        assertLayersHiddenAtEnd(Manger.tapEffect(trainedToday: false, lineColor: line))
    }

    func testAnEffectUsesTheArtworkCanvasAndDuration() {
        let effect = Sword.tapEffect(trainedToday: true, lineColor: line)
        XCTAssertEqual(Sword.width, effect.width)
        XCTAssertEqual(Sword.height, effect.height)
        XCTAssertTrue((500...3000).contains(effect.durationMs))
        XCTAssertEqual(Sword.of(trainedToday: true, lineColor: line), effect.base)
    }

    func testEveryPathOfEveryMovingPieceIsRead() throws {
        for trained in [true, false] {
            for effect in [
                Sword.tapEffect(trainedToday: trained, lineColor: line), Manger.tapEffect(trainedToday: trained, lineColor: line),
            ] {
                for layer in effect.layers {
                    for shape in layer.art.shapes {
                        var count = Count()
                        try PathData.draw(shape.d, into: &count)
                        XCTAssertGreaterThan(count.points, 1)
                    }
                }
            }
        }
    }

    /// Counts the points a path passes through.
    private struct Count: PathData.Sink {
        var points = 0
        mutating func moveTo(_ x: Float, _ y: Float) { points += 1 }
        mutating func lineTo(_ x: Float, _ y: Float) { points += 1 }
        mutating func cubicTo(_ x1: Float, _ y1: Float, _ x2: Float, _ y2: Float, _ x: Float, _ y: Float) { points += 1 }
        mutating func close() {}
    }

    private func assertLayersHiddenAtEnd(_ effect: TapEffect, file: StaticString = #filePath, line: UInt = #line) {
        XCTAssertFalse(effect.layers.isEmpty, file: file, line: line)
        for layer in effect.layers {
            XCTAssertEqual(0, layer.alpha.at(1), accuracy: 1e-5, file: file, line: line)
        }
    }
}
