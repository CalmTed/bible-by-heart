#if canImport(SQLite3) || canImport(WinSQLite3)
    import Core
    import Foundation
    import XCTest

    /// The day totals and the newest tests the history store keeps beside its entries, and its narrow
    /// reads, on real sqlite: each gives what counting or picking from every entry gives.
    final class HistoryStoreTest: XCTestCase {
        private func zone(_ id: String) throws -> TimeZone { try XCTUnwrap(TimeZone(identifier: id), id) }

        private func start() throws -> Int64 {
            try LocalDate(year: 2026, month: 3, day: 20).start(in: try zone("Europe/Kyiv"))
        }

        private func open(_ name: String) throws -> Storage.Parts {
            Storage.Parts(try newAppDatabase(name), clock: { 0 })
        }

        /// Tests over `days` days from `start`, one session after another, some running past
        /// midnight, several passages and a daylight-saving change, each test with one or two tries;
        /// some with a slip, a wrong word or a wrong address.
        private func history(_ random: SeededRandom, days: Int, from: Int = 0) throws -> [HistoryEntry] {
            let start = try start()
            let wrong = try Address(book: 0, startChapter: 1, startVerse: 1)
            var entries: [HistoryEntry] = []
            for day in from..<(from + days) {
                for session in 0..<random.nextInt(until: 3) {
                    var at =
                        start + Int64(day) * 86_400_000 + 20 * 3_600_000 + Int64(session) * 100 * 60_000
                        + Int64(random.nextInt(until: 10 * 60_000))
                    let sessionId = "s\(day)-\(session)"
                    for test in 0..<random.nextInt(from: 1, until: 8) {
                        var tries: [TestTry] = []
                        for _ in 0..<random.nextInt(from: 1, until: 3) {
                            let begin = at
                            at += Int64(random.nextInt(from: 5_000, until: 400_000))
                            tries.append(TestTry(startedAt: begin, finishedAt: at))
                        }
                        let errors = random.nextInt(until: 2)
                        let slip = random.nextInt(until: 4)
                        entries.append(
                            HistoryEntry(
                                id: "h\(day)-\(session)-\(test)", createdAt: at, sessionId: sessionId,
                                passageId: "p\(random.nextInt(until: 5))", level: .l10, tries: tries, question: TestQuestion(),
                                errorCount: errors,
                                wrongAddresses: errors > 0 && slip == 0 ? [wrong] : [],
                                wrongWords: errors > 0 && slip == 1 ? [WrongWord(index: 2, given: "світло")] : []
                            ))
                    }
                }
            }
            return entries
        }

        private func append(_ entries: [HistoryEntry], to parts: Storage.Parts) throws {
            for entry in entries { try parts.history.append(entry) }
        }

        private func allDays(_ parts: Storage.Parts, _ zone: TimeZone) throws -> HistoryDays {
            try parts.history.days(zone, testsFrom: .min)
        }

        /// `entries` oldest first, those made at the same time in the order given.
        private func oldestFirst(_ entries: [HistoryEntry]) -> [HistoryEntry] {
            entries.enumerated().sorted { ($0.element.createdAt, $0.offset) < ($1.element.createdAt, $1.offset) }.map(\.element)
        }

        /// Each passage's tests of the session it was last trained in, from `entries` in the order added.
        private func latestSessionsOf(_ entries: [HistoryEntry]) -> [String: [HistoryEntry]] {
            var newest: [String: HistoryEntry] = [:]
            for entry in entries where (newest[entry.passageId]?.createdAt ?? .min) <= entry.createdAt { newest[entry.passageId] = entry }
            return Dictionary(grouping: oldestFirst(entries), by: \.passageId).mapValues { tests in
                tests.filter { $0.sessionId == newest[$0.passageId]?.sessionId }
            }
        }

        func testAPassageJoinedIntoItsTwinBringsItsTestsThereAndTheyStayAsStored() throws {
            let parts = try open("history-joined")
            let entries = try history(SeededRandom(seed: Int32(5)), days: 30)
            try append(entries, to: parts)
            for (id, into) in [("p2", "p3"), ("p3", "p4")] {
                try parts.passages.putSynced(
                    try Passage(
                        id: id, updatedAt: 1, deleted: true, joinedInto: into, createdAt: 1, translationId: "kjv",
                        address: try Address(book: 43, startChapter: 3, startVerse: 16), text: "For God so loved the world"))
            }
            let chain: Set<String> = ["p2", "p3", "p4"]
            let theirs = entries.filter { chain.contains($0.passageId) }
            let kyiv = try zone("Europe/Kyiv")

            XCTAssertEqual(Set(theirs.map(\.id)), Set(try parts.history.ofPassage("p4").map(\.id)))
            XCTAssertEqual(["p4"], Set(try parts.history.ofPassage("p4").map(\.passageId)))
            let trained = try parts.history.lastTrained(kyiv)
            XCTAssertNil(trained["p2"])
            XCTAssertNil(trained["p3"])
            XCTAssertEqual(theirs.map(\.createdAt).max(), trained["p4"]?.at)
            XCTAssertEqual(theirs.count, try parts.history.outcomes(["p4"], zone: kyiv)["p4"]?.count)
            XCTAssertEqual(chain, Set(try parts.history.except([]).map(\.passageId)).intersection(chain))
            XCTAssertEqual(
                theirs.suffix(DailyMix.recentTests).filter { $0.errorCount > 0 }.count,
                try parts.history.recentSlips(DailyMix.recentTests)["p4"] ?? 0)
        }

        func testTheStoredTotalsAreThoseCountedFromEveryEntry() throws {
            let parts = try open("days-counted")
            try append(try history(SeededRandom(seed: Int32(1)), days: 60), to: parts)
            let kyiv = try zone("Europe/Kyiv")
            XCTAssertEqual(HistoryDays.of(try parts.history.all(), zone: kyiv), try allDays(parts, kyiv))
        }

        func testTestsAddedAfterTheTotalsWereCountedAreCountedIn() throws {
            let parts = try open("days-appended")
            let random = SeededRandom(seed: Int32(2))
            let kyiv = try zone("Europe/Kyiv")
            try append(try history(random, days: 30), to: parts)
            _ = try allDays(parts, kyiv)
            try append(try history(random, days: 30, from: 30), to: parts)
            XCTAssertEqual(HistoryDays.of(try parts.history.all(), zone: kyiv), try allDays(parts, kyiv))
        }

        func testAnotherTimeZoneCountsTheDaysAnew() throws {
            let parts = try open("days-zone")
            let random = SeededRandom(seed: Int32(3))
            let kyiv = try zone("Europe/Kyiv")
            let newYork = try zone("America/New_York")
            try append(try history(random, days: 40), to: parts)
            _ = try allDays(parts, kyiv)
            XCTAssertEqual(HistoryDays.of(try parts.history.all(), zone: newYork), try allDays(parts, newYork))
            try append(try history(random, days: 10, from: 40), to: parts)
            XCTAssertEqual(HistoryDays.of(try parts.history.all(), zone: kyiv), try allDays(parts, kyiv))
        }

        func testOnlyTheTestsOfTheDaysAskedForAreRead() throws {
            let parts = try open("days-window")
            let kyiv = try zone("Europe/Kyiv")
            try append(try history(SeededRandom(seed: Int32(4)), days: 20), to: parts)
            let from = try LocalDate(year: 2026, month: 4, day: 1)
            let counted = HistoryDays.of(try parts.history.all(), zone: kyiv)
            var window = counted
            window.testsFrom = from
            window.tests = counted.tests.filter { $0.key >= from }
            XCTAssertEqual(window, try parts.history.days(kyiv, testsFrom: from))
            var none = counted
            none.testsFrom = nil
            none.tests = [:]
            XCTAssertEqual(none, try parts.history.days(kyiv, testsFrom: nil))
        }

        func testAnEntryRefusedAsATwiceAddedOneAddsNothingToTheTotals() throws {
            let parts = try open("days-twice")
            let kyiv = try zone("Europe/Kyiv")
            let entries = try history(SeededRandom(seed: Int32(5)), days: 5)
            try append(entries, to: parts)
            let before = try allDays(parts, kyiv)
            XCTAssertThrowsError(try parts.history.append(try XCTUnwrap(entries.first)))
            XCTAssertEqual(before, try allDays(parts, kyiv))
        }

        func testEachPassagesLatestSessionIsReadWhole() throws {
            let parts = try open("days-latest")
            let entries = try history(SeededRandom(seed: Int32(6)), days: 30)
            try append(entries, to: parts)
            XCTAssertEqual(latestSessionsOf(entries), try parts.history.latestSessions(["p0", "p1", "p2", "p3", "p4", "unknown"]))
        }

        func testALatestSessionWithManyTestsOfAPassageIsReadWhole() throws {
            let parts = try open("days-latest-long")
            let start = try start()
            func test(_ id: String, _ at: Int64, _ session: String) -> HistoryEntry {
                HistoryEntry(
                    id: id, createdAt: at, sessionId: session, passageId: "p", level: .l10,
                    tries: [TestTry(startedAt: at - 1_000, finishedAt: at)], question: TestQuestion(), errorCount: 0
                )
            }
            let earlier = (1...20).map { test("e\($0)", start + Int64($0) * 10_000, "s1") }
            let latest = (1...40).map { test("l\($0)", start + 1_000_000 + Int64($0) * 10_000, "s2") }
            try append(earlier + latest, to: parts)
            XCTAssertEqual(["p": latest], try parts.history.latestSessions(["p"]))
        }

        func testAnOlderEntryAddedLaterLeavesTheLatestSessionAndTheLastTrainedTime() throws {
            let parts = try open("days-latest-shuffled")
            let entries = try history(SeededRandom(seed: Int32(8)), days: 30).shuffled(by: SeededRandom(seed: Int32(9)))
            try append(entries, to: parts)
            XCTAssertEqual(latestSessionsOf(entries), try parts.history.latestSessions(["p0", "p1", "p2", "p3", "p4"]))
            let lastTrained = Dictionary(grouping: entries, by: \.passageId).mapValues { $0.map(\.createdAt).max() ?? 0 }
            XCTAssertEqual(lastTrained, try parts.history.lastTrained(try zone("Europe/Kyiv")).mapValues(\.at))
        }

        /// Trainings begun within minutes of midnight over a month; some first tests are missed and
        /// come back as the last ones, some trainings are left open till the morning.
        private func lateTrainings(_ random: SeededRandom) throws -> [HistoryEntry] {
            let first = try LocalDate(year: 2026, month: 3, day: 21)
            let kyiv = try zone("Europe/Kyiv")
            func entry(_ id: String, _ session: String, _ passage: String, _ tries: [TestTry]) -> HistoryEntry {
                HistoryEntry(
                    id: id, createdAt: tries.last?.finishedAt ?? 0, sessionId: session, passageId: passage, level: .l10, tries: tries,
                    question: TestQuestion(), errorCount: tries.count - 1
                )
            }
            var entries: [HistoryEntry] = []
            for day in 0..<30 {
                let begun = first.plusDays(Int64(day)).start(in: kyiv) - 10 * 60_000 + Int64(random.nextInt(until: 12 * 60_000))
                var at = begun + (random.nextBoolean() ? 10_000 : 5 * 60_000)
                for test in 0..<random.nextInt(from: 1, until: 6) {
                    let from = at
                    at += Int64(random.nextInt(from: 5_000, until: 200_000))
                    entries.append(
                        entry("l\(day)-\(test)", "late\(day)", "p\(random.nextInt(until: 3))", [TestTry(startedAt: from, finishedAt: at)]))
                }
                if random.nextBoolean() {
                    let tries = [TestTry(startedAt: begun, finishedAt: begun + 5_000), TestTry(startedAt: at, finishedAt: at + 9_000)]
                    entries.append(entry("l\(day)-missed", "late\(day)", "p3", tries))
                }
                if random.nextInt(until: 4) == 0 {
                    let tries = [TestTry(startedAt: at, finishedAt: at + 8 * 3_600_000)]
                    entries.append(entry("l\(day)-open", "late\(day)", "p4", tries))
                }
            }
            return entries
        }

        func testTrainingsBegunJustBeforeMidnightAreCountedTheSameOneByOneAndAnew() throws {
            let kyiv = try zone("Europe/Kyiv")
            let newYork = try zone("America/New_York")
            let entries = try lateTrainings(SeededRandom(seed: Int32(12)))
            let expected = HistoryDays.of(entries, zone: kyiv)
            XCTAssertGreaterThan(expected.lateUntil.count, 3, "some days ran past midnight")
            let oneByOne = try open("days-late-appended")
            _ = try allDays(oneByOne, kyiv)
            for entry in entries {
                try oneByOne.history.append(entry)
                if entry.id.hasSuffix("-0") { _ = try allDays(oneByOne, kyiv) }
            }
            XCTAssertEqual(expected, try allDays(oneByOne, kyiv))
            let anew = try open("days-late-counted")
            try append(entries, to: anew)
            XCTAssertEqual(expected, try allDays(anew, kyiv))
            XCTAssertEqual(HistoryDays.of(entries, zone: newYork), try allDays(anew, newYork))
        }

        func testATrainingBegunJustBeforeMidnightLeavesTheNextDayUntrained() throws {
            let parts = try open("days-late-one")
            let kyiv = try zone("Europe/Kyiv")
            let twentieth = try LocalDate(year: 2026, month: 3, day: 20)
            let midnight = twentieth.plusDays(1).start(in: kyiv)
            func test(_ id: String, _ from: Int64, _ to: Int64) -> HistoryEntry {
                HistoryEntry(
                    id: id, createdAt: to, sessionId: "s", passageId: "p", level: .l10, tries: [TestTry(startedAt: from, finishedAt: to)],
                    question: TestQuestion(), errorCount: 0
                )
            }
            _ = try allDays(parts, kyiv)
            try parts.history.append(test("a", midnight - 120_000, midnight - 60_000))
            try parts.history.append(test("b", midnight - 60_000, midnight + 60_000))
            XCTAssertEqual([twentieth], try allDays(parts, kyiv).days)
            XCTAssertEqual(["p": LastTrained(at: midnight + 60_000, day: twentieth)], try parts.history.lastTrained(kyiv))
            XCTAssertEqual([twentieth, twentieth], try parts.history.outcomes(["p"], zone: kyiv)["p"]?.map(\.day))
        }

        func testOfTestsMadeAtTheSameTimeTheOneAddedLastIsTheNewest() throws {
            let parts = try open("days-latest-same-time")
            let at = try start() + 60_000
            func test(_ id: String, _ session: String) -> HistoryEntry {
                HistoryEntry(
                    id: id, createdAt: at, sessionId: session, passageId: "p", level: .l10,
                    tries: [TestTry(startedAt: at - 1_000, finishedAt: at)], question: TestQuestion(), errorCount: 0
                )
            }
            try parts.history.append(test("a", "s1"))
            let later = test("b", "s2")
            try parts.history.append(later)
            XCTAssertEqual(["p": [later]], try parts.history.latestSessions(["p"]))
        }

        func testTheEntriesSinceATimeAreTheLatestOnes() throws {
            let parts = try open("days-since")
            let entries = try history(SeededRandom(seed: Int32(7)), days: 20)
            try append(entries, to: parts)
            let from = entries[entries.count / 2].createdAt
            XCTAssertEqual(oldestFirst(entries).filter { $0.createdAt >= from }, try parts.history.since(from))
        }

        func testEachNarrowReadGivesTheEntriesReadingEveryOneWouldPick() throws {
            let parts = try open("reads-narrow")
            try append(try history(SeededRandom(seed: Int32(11)), days: 40), to: parts)
            let all = try parts.history.all()
            let random = SeededRandom(seed: Int32(3))
            for _ in 0..<20 {
                let entry = all[random.nextInt(until: all.count)]
                XCTAssertEqual(all.filter { $0.sessionId == entry.sessionId }, try parts.history.session(entry.sessionId))
                XCTAssertEqual(all.filter { $0.passageId == entry.passageId }, try parts.history.ofPassage(entry.passageId))
                let until = entry.createdAt + Int64(random.nextInt(from: 1, until: 3 * 86_400_000))
                XCTAssertEqual(
                    all.filter { $0.createdAt >= entry.createdAt && $0.createdAt < until },
                    try parts.history.between(entry.createdAt, until)
                )
                let other = all[random.nextInt(until: all.count)]
                let from = min(entry.createdAt, other.createdAt)
                let to = max(entry.createdAt, other.createdAt)
                let elsewhere = all.contains {
                    $0.passageId == entry.passageId && $0.sessionId != entry.sessionId && (from...to).contains($0.createdAt)
                }
                XCTAssertEqual(elsewhere, try parts.history.testedInOtherSession(entry.passageId, entry.sessionId, from: from, until: to))
            }
            let ids = ["p0", "p1", "p2"]
            let wrong = all.filter { ids.contains($0.passageId) && (!$0.wrongWords.isEmpty || !$0.wrongAddresses.isEmpty) }
            XCTAssertFalse(wrong.isEmpty, "the sample has tests with wrong answers")
            XCTAssertEqual(wrong, try parts.history.withWrongAnswers(ids + ["p0"]))
        }

        func testRecentSlipsCountTheErrorsOfEachPassagesLatestTestsAsEveryEntryWould() throws {
            let parts = try open("reads-slips")
            try append(try history(SeededRandom(seed: Int32(12)), days: 40), to: parts)
            let recent = 5
            let expected = Dictionary(grouping: try parts.history.all(), by: \.passageId)
                .mapValues { tests in tests.suffix(recent).filter { $0.errorCount > 0 }.count }
                .filter { $0.value > 0 }
            XCTAssertFalse(expected.isEmpty, "the sample has passages that slipped lately")
            XCTAssertEqual(expected, try parts.history.recentSlips(recent))
        }

        func testOutcomesAreEachPassagesTestsAsEveryEntryGivesThem() throws {
            let parts = try open("reads-outcomes")
            try append(try history(SeededRandom(seed: Int32(13)), days: 40), to: parts)
            let ids = ["p0", "p1", "p3"]
            let utc = try zone("UTC")
            let expected = Dictionary(grouping: try parts.history.all().filter { ids.contains($0.passageId) }, by: \.passageId)
                .mapValues { tests in
                    // The sample's trainings begin hours before midnight in this zone, so each test counts for its own date.
                    tests.map { TestOutcome(at: $0.createdAt, day: LocalDate.of($0.createdAt, in: utc), slipped: $0.errorCount > 0) }
                }
            XCTAssertEqual(2, Set(expected.values.joined().map(\.slipped)).count, "the sample has slipped and clean tests")
            XCTAssertEqual(expected, try parts.history.outcomes(ids + ["gone"], zone: utc))
        }

        func testTheNewestEntriesAreReadDownToTheFirstThatEndsThem() throws {
            let parts = try open("reads-newest")
            try append(try history(SeededRandom(seed: Int32(14)), days: 120), to: parts)
            let newestFirst = Array(try parts.history.ofPassage("p2").reversed())
            XCTAssertGreaterThan(newestFirst.count, 40, "more than a few pages")
            let stop = newestFirst[35]
            XCTAssertEqual(Array(newestFirst[...35]), try parts.history.newestUntil("p2") { $0.id == stop.id })
            XCTAssertEqual(newestFirst, try parts.history.newestUntil("p2") { _ in false })
            XCTAssertEqual([], try parts.history.newestUntil("unknown") { _ in true })
        }
    }
#endif
