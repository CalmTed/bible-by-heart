#if canImport(SQLite3) || canImport(WinSQLite3)
    import Core
    import Foundation
    import XCTest

    /// A planned session carries developer mode as the settings have it, whichever way it is planned.
    final class TrainingPlanSqliteTest: XCTestCase {
        private func planned(developerMode: Bool, passageIds: [String]) throws -> Bool {
            let db = try newAppDatabase("plan-developer-\(developerMode)-\(passageIds.count)")
            defer { db.close() }
            let parts = Storage.Parts(db, clock: { 1 })
            try parts.settings.save(Settings(developerMode: developerMode))
            let zone = TimeZone(identifier: "UTC") ?? .current
            return try TrainingPlan.load(parts, interfaceLanguage: .english, now: 1, zone: zone, passageIds: passageIds).developerMode
        }

        func testASessionKnowsDeveloperModeFromTheSettings() throws {
            XCTAssertTrue(try planned(developerMode: true, passageIds: []))
            XCTAssertTrue(try planned(developerMode: true, passageIds: ["p"]))
            XCTAssertFalse(try planned(developerMode: false, passageIds: []))
        }
    }
#endif
