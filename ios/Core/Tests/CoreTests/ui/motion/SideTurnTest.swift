import Core
import XCTest

final class SideTurnTest: XCTestCase {
    private let width: Float = 1000
    private let frames = TestFrames()
    private var places: [Float] = []
    private var turns: [Bool] = []

    private func turn(before: Bool = true, after: Bool = true, besideShown: Bool = false) -> SideTurn {
        SideTurn(
            clock: frames.clock, width: { [width] in width }, besideShown: besideShown,
            can: { $0 ? after : before }, place: { [unowned self] in places.append($0) }, turn: { [unowned self] in turns.append($0) }
        )
    }

    /// Drags slowly by `dx` and lets go with no speed left.
    private func drag(_ turn: SideTurn, _ dx: Float) {
        turn.began()
        for i in 1...10 { turn.dragged(dx * Float(i) / 10) }
        turn.released(0)
    }

    func testTheItemFollowsTheFingerThenSettlesBackWhenNotPastHalfway() {
        let turn = turn()
        turn.began()
        turn.dragged(-100)
        XCTAssertEqual(-100, turn.shown, accuracy: 0.01)
        turn.released(0)
        frames.runToRest()
        XCTAssertEqual([], turns)
        XCTAssertEqual(0, turn.shown, accuracy: 0.01)
    }

    func testADragPastHalfwayTurnsAndTheNeighbourSettlesIn() throws {
        let turn = turn()
        drag(turn, -width * 0.6)
        frames.runToRest()
        XCTAssertEqual([true], turns)
        XCTAssertEqual(0, turn.shown, accuracy: 0.01)
        // Without the neighbour beside, the new item comes in from the right, across the screen.
        let swap = try XCTUnwrap(zip(places, places.dropFirst()).first { $1 - $0 > width / 2 })
        XCTAssertLessThan(swap.0, -width * 0.9)
        XCTAssertGreaterThan(swap.1, width * 0.9)
    }

    func testAShownNeighbourTakesOverWhereItIsSeen() {
        let turn = turn(besideShown: true)
        drag(turn, width * 0.6)
        frames.runToRest()
        XCTAssertEqual([false], turns)
        XCTAssertEqual(0, turn.shown, accuracy: 0.01)
        // The one jump is the swap, where the new item stands where its neighbour was seen, a width to the left.
        let jumps = zip(places, places.dropFirst()).filter { abs($1 - $0) > width / 2 }
        XCTAssertEqual(1, jumps.count)
        if let (before, after) = jumps.first { XCTAssertEqual(before - width, after, accuracy: width / 20) }
    }

    func testAFlickTurnsEvenWhenShort() {
        let turn = turn()
        turn.began()
        turn.dragged(-80)
        turn.released(-5000)
        frames.runToRest()
        XCTAssertEqual([true], turns)
    }

    func testWithNoItemThatWayTheDragResistsAndBouncesBack() {
        let turn = turn(after: false)
        turn.began()
        turn.dragged(-300)
        XCTAssertEqual(-100, turn.shown, accuracy: 0.01)
        turn.released(0)
        frames.runToRest()
        XCTAssertEqual([], turns)
        XCTAssertEqual(0, turn.shown, accuracy: 0.01)
        // The bounce starts where the item was seen, not where the finger was.
        XCTAssertTrue(places.allSatisfy { $0 >= -100.5 })
    }

    func testTheOtherWayStillTurnsWhenOnlyOneSideIsMissing() {
        let turn = turn(after: false)
        drag(turn, width * 0.7)
        frames.runToRest()
        XCTAssertEqual([false], turns)
    }

    func testGoTurnsLikeARelease() {
        let turn = turn()
        turn.go(forward: true)
        frames.runToRest()
        XCTAssertEqual([true], turns)
        XCTAssertEqual(0, turn.shown, accuracy: 0.01)
    }

    func testGoDoesNothingWithNoItemThatWay() {
        let turn = turn(before: false)
        turn.go(forward: false)
        frames.runToRest()
        XCTAssertEqual([], turns)
        XCTAssertEqual([], places)
    }

    func testGoWithItsOwnTurnRunsItEvenWithNoNeighbour() {
        let turn = turn(after: false)
        var picked = 0
        turn.go(forward: true) { picked += 1 }
        frames.runToRest()
        XCTAssertEqual(1, picked)
        XCTAssertEqual([], turns)
    }

    func testAFingerCatchingAPickedTurnDropsIt() {
        let turn = turn()
        var picked = 0
        turn.go(forward: true) { picked += 1 }
        frames.frame()
        // Caught mid-slide and let go at once: it settles back, the picked turn is forgotten.
        turn.began()
        turn.released(0)
        frames.runToRest()
        XCTAssertEqual(0, picked)
        drag(turn, -width * 0.7)
        frames.runToRest()
        XCTAssertEqual(0, picked)
        XCTAssertEqual([true], turns)
    }

    func testANewDragAfterABounceResistsAgain() {
        let turn = turn(after: false)
        drag(turn, -300)
        frames.runToRest()
        turn.began()
        turn.dragged(-300)
        XCTAssertEqual(-100, turn.shown, accuracy: 0.01)
    }
}
