import Core
import XCTest

final class OnlineEdgeTest: XCTestCase {
    func testAnAppThatStartsOnlineComesOnlineOnce() {
        var edge = OnlineEdge()
        XCTAssertTrue(edge.update(reachable: true))
        XCTAssertFalse(edge.update(reachable: true))
    }

    func testAnAppThatStartsOfflineComesOnlineWhenANetworkIsReachable() {
        var edge = OnlineEdge()
        XCTAssertFalse(edge.update(reachable: false))
        XCTAssertFalse(edge.update(reachable: false))
        XCTAssertTrue(edge.update(reachable: true))
    }

    func testEveryReturnAfterALostNetworkComesOnlineAgain() {
        var edge = OnlineEdge()
        let comings = [true, false, true, true, false, true].map { edge.update(reachable: $0) }
        XCTAssertEqual(comings, [true, false, true, false, false, true])
    }
}
