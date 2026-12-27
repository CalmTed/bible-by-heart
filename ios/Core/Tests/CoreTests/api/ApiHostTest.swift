import Core
import Foundation
import XCTest

final class ApiHostTest: XCTestCase {
    func testEachBuildSettingNamesItsServer() {
        XCTAssertEqual("https://staging.biblebyheart.app/", ApiHost.server("staging")?.url)
        XCTAssertEqual("https://biblebyheart.app/", ApiHost.server("production")?.url)
    }

    func testAnUnknownValueIsNoServer() {
        XCTAssertNil(ApiHost.server("prod"))
        XCTAssertNil(ApiHost.server(""))
    }

    func testTheBuildNameSaysItsNumberTypeAndServer() {
        XCTAssertEqual(
            "0.3.12+261221123.debug.staging",
            ApiHost.buildName("0.3.12", buildNumber: "261221123", buildType: "debug", server: .staging))
        XCTAssertEqual(
            "0.3.12+261221123.production",
            ApiHost.buildName("0.3.12", buildNumber: "261221123", buildType: "release", server: .production))
    }

    func testEveryBuildNameIsAVersionTheApiTakes() throws {
        // The API takes an appVersion of at most 32 letters, digits, dots, pluses and dashes.
        let takes = try NSRegularExpression(pattern: "^[0-9A-Za-z.+-]{1,32}$")
        // A debug build never talks to production.
        for (type, servers) in [("debug", [ApiHost.Server.staging]), ("release", ApiHost.Server.allCases)] {
            for server in servers {
                let name = ApiHost.buildName("10.10.10", buildNumber: "261221123", buildType: type, server: server)
                XCTAssertNotNil(takes.firstMatch(in: name, range: NSRange(name.startIndex..., in: name)), name)
            }
        }
    }

    /// The project file builds every configuration against staging; production comes only from the
    /// production workflow's command line.
    func testTheProjectBuildsAgainstStaging() throws {
        let app = Fixtures.folder.deletingLastPathComponent().appendingPathComponent("ios/App")
        let project = try String(contentsOf: app.appendingPathComponent("BibleByHeart.xcodeproj/project.pbxproj"), encoding: .utf8)
        let plist = try String(contentsOf: app.appendingPathComponent("Info.plist"), encoding: .utf8)
        XCTAssertEqual(2, project.components(separatedBy: "BBH_SERVER = staging;").count - 1)
        XCTAssertFalse(project.contains("BBH_SERVER = production"))
        XCTAssertTrue(plist.contains("<key>BBHServer</key>"))
        XCTAssertTrue(plist.contains("<string>$(BBH_SERVER)</string>"))
    }
}
