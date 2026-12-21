import Core
import XCTest

/// When the phone syncs by itself, one run at a time, and what the settings row says of it.
final class SyncDriverTest: XCTestCase {
    private final class Rig: @unchecked Sendable {
        var now: Int64 = 1_000
        var runs: [(left: @Sendable (Int64) -> Void, ended: SyncDriver.Ended)] = []
        var delayed: [(Int64, @Sendable () -> Void)] = []
        var kept: [Int64] = []
        lazy var driver = SyncDriver(
            run: { [unowned self] left, ended in runs.append((left, ended)) },
            later: { [unowned self] ms, work in delayed.append((ms, work)) },
            clock: { [unowned self] in now },
            keepSyncedAt: { [unowned self] in kept.append($0) }
        )

        func end(_ outcome: AccountResult<Bool>) { runs.last?.ended(outcome) }
    }

    func testNothingRunsByItselfBeforeThePersonAgreed() {
        let rig = Rig()
        rig.driver.ask()
        rig.driver.load(nil, syncedAt: nil)
        rig.driver.choose(.notNow)
        rig.driver.soon()
        rig.delayed.forEach { $0.1() }
        XCTAssertTrue(rig.runs.isEmpty)
        XCTAssertEqual(rig.driver.state.line, .off)
    }

    func testAgreeingSyncsAtOnceAndAStoredAgreementSyncsWhenRead() {
        let agreed = Rig()
        agreed.driver.choose(.on)
        XCTAssertEqual(agreed.runs.count, 1)

        let started = Rig()
        started.driver.load(.on, syncedAt: 500)
        XCTAssertEqual(started.runs.count, 1)
        started.driver.load(.on, syncedAt: 500)
        XCTAssertEqual(started.runs.count, 1)
    }

    func testOneSyncAtATimeAndAnAskMeanwhileRunsOnceMoreAfterIt() {
        let rig = Rig()
        rig.driver.choose(.on)
        rig.driver.ask()
        rig.driver.ask()
        XCTAssertEqual(rig.runs.count, 1)
        rig.end(.done(false))
        XCTAssertEqual(rig.runs.count, 2)
        rig.end(.done(false))
        XCTAssertEqual(rig.runs.count, 2)
    }

    func testADeveloperSyncRunsWithoutTheAgreementAndHearsItsOwnEnd() {
        let rig = Rig()
        final class Heard: @unchecked Sendable { var outcomes: [AccountResult<Bool>] = [] }
        let heard = Heard()
        rig.driver.now { heard.outcomes.append($0) }
        XCTAssertEqual(rig.runs.count, 1)
        rig.end(.unavailable(reason: "offline"))
        XCTAssertEqual(heard.outcomes, [.unavailable(reason: "offline")])
    }

    func testChangesOneAfterAnotherSyncOnceAFewSecondsAfterTheLast() {
        let rig = Rig()
        rig.driver.load(.on, syncedAt: nil)
        rig.end(.done(false))
        rig.driver.soon()
        rig.driver.soon()
        XCTAssertEqual(rig.delayed.map(\.0), [SyncDriver.soonMs, SyncDriver.soonMs])
        rig.delayed.forEach { $0.1() }
        XCTAssertEqual(rig.runs.count, 2)
    }

    func testTheRowShowsTheHistoryLeftThenTheTimeOfASyncThatWentToTheEnd() {
        let rig = Rig()
        rig.driver.choose(.on)
        XCTAssertEqual(rig.driver.state.line, .running)
        rig.runs.last?.left(1200)
        XCTAssertEqual(rig.driver.state.line, .historyLeft)
        XCTAssertEqual(rig.driver.state.historyLeft, 1200)
        rig.now = 9_000
        rig.end(.done(true))
        XCTAssertEqual(rig.driver.state.line, .last)
        XCTAssertEqual(rig.driver.state.lastAt, 9_000)
        XCTAssertEqual(rig.kept, [9_000])
        XCTAssertNil(rig.driver.state.historyLeft)
    }

    func testASyncThatStoppedSaysWhyAndKeepsTheTimeOfTheLastGoodOne() {
        let rig = Rig()
        rig.driver.load(.on, syncedAt: 700)
        rig.end(.unavailable(reason: "timeout"))
        XCTAssertEqual(rig.driver.state.line, .offline)
        XCTAssertEqual(rig.driver.state.lastAt, 700)
        rig.driver.ask()
        rig.end(.refused(status: 400, message: "bad"))
        XCTAssertEqual(rig.driver.state.line, .refused)
        XCTAssertTrue(rig.kept.isEmpty)
        rig.driver.ask()
        rig.end(.done(false))
        XCTAssertEqual(rig.driver.state.line, .last)
    }

    func testAReadThatBeganBeforeASyncEndedNeverTakesItsTimeBack() {
        let rig = Rig()
        rig.driver.choose(.on)
        rig.now = 9_000
        rig.end(.done(false))
        rig.driver.load(.on, syncedAt: nil)
        XCTAssertEqual(rig.driver.state.lastAt, 9_000)
        rig.driver.load(nil, syncedAt: nil)
        XCTAssertNil(rig.driver.state.lastAt)
    }

    func testTheHistoryIsComingUntilASyncWentToTheEndOnce() {
        let rig = Rig()
        XCTAssertFalse(rig.driver.state.historyComing)
        rig.driver.choose(.on)
        XCTAssertTrue(rig.driver.state.historyComing)
        rig.end(.unavailable(reason: "timeout"))
        XCTAssertTrue(rig.driver.state.historyComing)
        rig.driver.ask()
        rig.end(.done(true))
        XCTAssertFalse(rig.driver.state.historyComing)
        rig.driver.load(nil, syncedAt: nil)
        XCTAssertFalse(rig.driver.state.historyComing)
    }

    func testSignedOutIsNoProblemToShowAndASignOutForgetsTheAgreement() {
        XCTAssertNil(SyncProblem.of(AccountResult<Bool>.unavailable(reason: AccountFlows.notSignedIn)))
        let rig = Rig()
        rig.driver.load(.on, syncedAt: 700)
        rig.end(.unavailable(reason: "timeout"))
        rig.driver.load(nil, syncedAt: nil)
        XCTAssertFalse(rig.driver.state.agreed)
        XCTAssertNil(rig.driver.state.problem)
        rig.driver.ask()
        XCTAssertEqual(rig.runs.count, 1)
    }
}
