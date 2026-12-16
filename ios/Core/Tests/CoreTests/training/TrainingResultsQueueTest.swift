import Core
import XCTest

final class TrainingResultsQueueTest: XCTestCase {
    func testStoresOneResultAtATimeInTheOrderTheyCame() {
        var started: [TrainingResults] = []
        var waiting: [() -> Void] = []
        let queue = TrainingResults.Queue { result, onStored in
            started.append(result)
            waiting.append(onStored)
        }
        let first = TrainingResults.ended(passageIds: ["a"])
        let second = TrainingResults.ended(passageIds: ["b"])
        let third = TrainingResults.ended(passageIds: ["c"])
        queue.add(first)
        queue.add(second)
        queue.add(third)
        XCTAssertEqual([first], started)
        waiting.removeFirst()()
        XCTAssertEqual([first, second], started)
        waiting.removeFirst()()
        waiting.removeFirst()()
        XCTAssertEqual([first, second, third], started)
        queue.add(first)
        XCTAssertEqual([first, second, third, first], started)
    }

    func testWhatWaitsForTheResultsRunsOnlyOnceTheResultsBeforeItAreStored() {
        var waiting: [() -> Void] = []
        let queue = TrainingResults.Queue { _, onStored in waiting.append(onStored) }
        var ran: [String] = []
        queue.add(.ended(passageIds: ["a"]))
        queue.whenStored { ran.append("summary") }
        XCTAssertEqual([], ran)
        waiting.removeFirst()()
        XCTAssertEqual(["summary"], ran)
        queue.whenStored { ran.append("at once") }
        XCTAssertEqual(["summary", "at once"], ran)
    }
}
