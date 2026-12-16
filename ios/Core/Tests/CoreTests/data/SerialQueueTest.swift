import Core
import XCTest

final class SerialQueueTest: XCTestCase {
    func testAPieceStartsOnlyAfterTheEarlierPieceCallsBack() {
        let queue = SerialQueue()
        var done: [() -> Void] = []
        var started: [String] = []
        queue.add { onDone in
            started.append("first")
            done.append(onDone)
        }
        queue.add { onDone in
            started.append("second")
            done.append(onDone)
        }
        XCTAssertEqual(["first"], started)
        done.removeFirst()()
        XCTAssertEqual(["first", "second"], started)
    }

    func testPiecesRunInTheOrderTheyWereAddedEvenWhenTheyCallBackAtOnce() {
        let queue = SerialQueue()
        var started: [Int] = []
        for i in 1...4 {
            queue.add { onDone in
                started.append(i)
                onDone()
            }
        }
        XCTAssertEqual([1, 2, 3, 4], started)
    }
}
