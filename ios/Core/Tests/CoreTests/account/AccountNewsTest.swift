import Core
import XCTest

final class AccountNewsTest: XCTestCase {
    private final class Heard: @unchecked Sendable { var by: [String] = [] }

    func testEveryPlaceThatFollowsHearsOfAChangeUntilItIsGone() {
        let news = AccountNews()
        let heard = Heard()
        var settings: AccountNews.Following? = news.follow { heard.by.append("settings") }
        let report = news.follow { heard.by.append("report") }
        news.tell()
        XCTAssertEqual(["settings", "report"], heard.by)

        _ = settings
        settings = nil
        news.tell()
        XCTAssertEqual(["settings", "report", "report"], heard.by)
        withExtendedLifetime(report) {}
    }
}
