import Foundation
import XCTest

@testable import Core

/// The samples are the old app's own test fixtures for its oldest shapes (`0.0.6` and `0.0.7`),
/// written out as the JSON a device holds, and the results are what the old app's converters give.
final class OldStateUpgradeTest: XCTestCase {
    private let now: Int64 = 1_800_000_000_000

    /// 2024-01-01 09:00 UTC, the old fixtures' anchor.
    private static let t0: Int64 = 1_704_099_600_000
    private static let day: Int64 = 86_400_000
    private let t0 = OldStateUpgradeTest.t0
    private let day = OldStateUpgradeTest.day

    private func convert(_ state: String) throws -> OldAppData { try convertOld(state, now: now) }

    private func upgrade(_ state: String) throws -> JsonObject {
        guard case .object(let object) = try Json.decode(state) else { throw FixtureError("not an object") }
        return try OldStateUpgrade.toCurrent(object, now: now)
    }

    private func refusal(_ state: String) -> String {
        do {
            _ = try convert(state)
            return "converted"
        } catch {
            return (error as? OldStateException)?.message ?? "another error: \(error)"
        }
    }

    private func tagId(_ data: OldAppData, _ name: String) -> String {
        data.tags.first { $0.name == name }?.id ?? "no tag \(name)"
    }

    /// The passage whose old text starts with `text`; an ESV passage's old text is in `esvTexts`.
    private func passage(_ data: OldAppData, _ text: String) throws -> Passage {
        let found = data.passages.filter { (data.esvTexts[$0.id] ?? $0.text).hasPrefix(text) }
        guard found.count == 1, let passage = found.first else { throw FixtureError("\(found.count) passages start with \(text)") }
        return passage
    }

    private func test(_ data: OldAppData, _ level: TestLevel) throws -> HistoryEntry {
        let found = data.history.filter { $0.level == level }
        guard found.count == 1, let entry = found.first else { throw FixtureError("\(found.count) tests at \(level)") }
        return entry
    }

    // A state from before 0.0.7

    func testEveryShapeBefore007ReachesTheCurrentOne() throws {
        for version in ["0.0.4", "0.0.5", "0.0.6"] {
            XCTAssertEqual(.string("0.1.1"), try upgrade(state006(version))["version"])
            let data = try convert(state006(version))
            XCTAssertEqual(4, data.passages.count)
            XCTAssertEqual(5, data.history.count)
        }
    }

    func testAPassageFromBefore007KeepsItsContent() throws {
        let data = try convert(state006())
        let john = try passage(data, "For God")
        XCTAssertEqual("For God so loved the world...", data.esvTexts[john.id])
        XCTAssertEqual(try addr(42, 4, 17), john.address)
        XCTAssertEqual("esv", john.translationId)
        XCTAssertEqual(.two, john.level)
        XCTAssertTrue(john.repeatReminderOn)
        XCTAssertEqual([tagId(data, "Gospel")], john.tagIds)
        let psalm = try passage(data, "The Lord")
        XCTAssertEqual(14, psalm.repeatEveryDays)
        XCTAssertTrue(psalm.collapsed)
        XCTAssertTrue(psalm.levelUpAvailable)
        XCTAssertEqual([tagId(data, "Archived"), tagId(data, "Psalms")], psalm.tagIds)
    }

    func testAPassageFromBefore007InTheTranslationA007InstallShippedWithBecomesOwnText() throws {
        XCTAssertNil(try passage(try convert(state006()), "The Lord").translationId)
    }

    func testLevelDatesComeFromTheTestBeforeTheFirstTestAtThatLevel() throws {
        let data = try convert(state006())
        XCTAssertEqual([.one: t0, .two: t0 + 2 * day + 40_000], try passage(data, "For God").levelReachedAt)
        // It never trained at level 2, so that level has no date.
        XCTAssertEqual([.one: t0 + day / 2, .three: t0 + 4 * day + 40_000], try passage(data, "The Lord").levelReachedAt)
        XCTAssertEqual([.one: t0 + day], try passage(data, "And we know").levelReachedAt)
    }

    func testTheHighestLevelWithNoTestShowingItIsDatedNow() throws {
        let phil = try passage(try convert(state006()), "Do not be anxious")
        XCTAssertEqual([.one: t0 + 2 * day, .four: now], phil.levelReachedAt)
    }

    func testATestFromBefore007KeepsItsTimesAndMistakes() throws {
        let data = try convert(state006())
        let john = try passage(data, "For God")
        let psalm = try passage(data, "The Lord")
        let l11 = try test(data, .l11)
        XCTAssertEqual(john.id, l11.passageId)
        XCTAssertEqual([TestTry(startedAt: t0 + 2 * day, finishedAt: t0 + 2 * day + 40_000)], l11.tries)
        XCTAssertEqual(1, l11.errorCount)
        XCTAssertEqual([.wrongWord], l11.errorKinds)
        XCTAssertEqual([WrongWord(index: 3, given: "loveed")], l11.wrongWords)
        let l20 = try test(data, .l20)
        XCTAssertEqual([.wrongAddressForText], l20.errorKinds)
        XCTAssertEqual([try addr(18, 24, 2, 24, 7)], l20.wrongAddresses)
        XCTAssertEqual([psalm.id], l20.wrongPassageIds)
        let l30 = try test(data, .l30)
        XCTAssertEqual([TestTry(startedAt: t0 + 5 * day, finishedAt: t0 + 5 * day + 120_000)], l30.tries)
    }

    func testTestsOfADeletedPassageAndTheUnfinishedSessionAreNotCarried() throws {
        let data = try convert(state006())
        let passageIds = Set(data.passages.map(\.id))
        XCTAssertTrue(data.history.allSatisfy { passageIds.contains($0.passageId) })
        XCTAssertFalse(data.history.contains { $0.tries[0].startedAt == t0 + 6 * day || $0.tries[0].startedAt == t0 + 7 * day })
    }

    func testTheFlatSettingsBefore007AreKeptAndTheRestAre007Defaults() throws {
        let data = try convert(state006())
        let s = data.settings
        XCTAssertEqual(.ukrainian, s.language)
        XCTAssertEqual(.dark, s.appearance)
        XCTAssertTrue(s.haptics)
        XCTAssertFalse(s.autoLevelUp)
        XCTAssertEqual(tagId(data, "Archived"), s.swipeTagId)
        XCTAssertTrue(s.reminders)
        XCTAssertTrue(s.smartReminderTime)
        XCTAssertEqual(.verses, s.weeklyMetric)
        // 0.0.9 turned developer mode off for everyone.
        XCTAssertFalse(s.developerMode)
    }

    func testAStateWithNoLanguageFollowsThePhone() throws {
        XCTAssertNil(try convert(state006().with(#""langCode": "ua","#, "")).settings.language)
    }

    func testTheBuiltInTrainModeArrivesNamedInThePersonsLanguage() throws {
        let data = try convert(state006())
        XCTAssertEqual(1, data.trainModes.count)
        let mode = try XCTUnwrap(data.trainModes.first)
        XCTAssertEqual("Звичайний режим", mode.name)
        XCTAssertTrue(mode.builtIn)
        XCTAssertTrue(mode.enabled)
        XCTAssertEqual(10, mode.sessionLength)
        XCTAssertNil(mode.translationId)
        XCTAssertEqual([tagId(data, "Archived")], mode.excludeTagIds)
        XCTAssertEqual(.oldestTrained, mode.order)
        XCTAssertEqual(mode.id, data.settings.activeTrainModeId)
        let english = try convert(state006().with(#""langCode": "ua""#, #""langCode": "en""#))
        XCTAssertEqual(["Default training mode"], english.trainModes.map(\.name))
    }

    func testATestFromBefore007WithNoTimesIsRefusedWithItsPlace() {
        let state = state006().with("\"dateStarted\": \(t0 + day),", "")
        XCTAssertTrue(refusal(state).contains("testsHistory[0]"))
    }

    // A 0.0.7 state

    func testA007StateKeepsFinishedTestsWithAllTheirTriesAndNoQuestionData() throws {
        let data = try convert(state007())
        XCTAssertEqual(3, data.passages.count)
        XCTAssertEqual(3, data.history.count)
        let l50 = try test(data, .l50)
        XCTAssertEqual(try passage(data, "But seek").id, l50.passageId)
        XCTAssertEqual(
            [
                TestTry(startedAt: t0 + 15 * day, finishedAt: t0 + 15 * day + 90_000),
                TestTry(startedAt: t0 + 15 * day + 120_000, finishedAt: t0 + 15 * day + 210_000),
            ],
            l50.tries
        )
        XCTAssertEqual([WrongWord(index: 2, given: "sek"), WrongWord(index: 5, given: "kindom")], l50.wrongWords)
        XCTAssertEqual(TestQuestion(), l50.question)
        let l21 = try test(data, .l21)
        XCTAssertEqual([.wrongFirstWord], l21.errorKinds)
        XCTAssertEqual([try passage(data, "But seek").id], l21.wrongPassageIds)
    }

    func testA007StateKeepsTheSettingsThePersonChose() throws {
        let data = try convert(state007())
        let s = data.settings
        XCTAssertEqual(.ukrainian, s.language)
        XCTAssertEqual(.dark, s.appearance)
        XCTAssertFalse(s.haptics)
        XCTAssertEqual(tagId(data, "Boxed"), s.swipeTagId)
        XCTAssertFalse(s.smartReminderTime)
        XCTAssertEqual(.minutes, s.weeklyMetric)
    }

    func testTheAutoLevelUpChoiceUnderItsOldSpellingIsKept() throws {
        XCTAssertTrue(try convert(state007()).settings.autoLevelUp)
        XCTAssertFalse(try convert(state007().with(#""autoIncreeseLevel": true"#, #""autoIncreeseLevel": false"#)).settings.autoLevelUp)
    }

    func testA007StateKeepsItsTranslations() throws {
        let data = try convert(state007())
        XCTAssertEqual("esv", try passage(data, "Fear not").translationId)
        XCTAssertNil(try passage(data, "Count it all joy").translationId)
    }

    func testA007StateDatesItsLevels() throws {
        let data = try convert(state007())
        XCTAssertEqual([.one: t0 + 10 * day, .two: t0 + 13 * day + 45_000], try passage(data, "Fear not").levelReachedAt)
        // Its one test is at level 5, so level 5 is dated by that test itself.
        XCTAssertEqual([.one: t0 + 11 * day, .five: t0 + 15 * day + 90_000], try passage(data, "But seek").levelReachedAt)
    }

    func testA007TestWithNoTriesListGetsItsStartAndFinishAsOneTry() throws {
        let state = state007().with(
            "\"triesDuration\": [[\(t0 + 13 * day), \(t0 + 13 * day + 45_000)]],",
            "\"dateStarted\": \(t0 + 13 * day), \"dateFinished\": \(t0 + 13 * day + 45_000),"
        )
        XCTAssertEqual([TestTry(startedAt: t0 + 13 * day, finishedAt: t0 + 13 * day + 45_000)], try test(try convert(state), .l10).tries)
    }

    func testAnUnfinishedTestWithNoTriesIsDroppedWithoutStoppingTheRest() throws {
        let state = state007().with(#""0.0.7""#, #""0.0.8""#).with(
            "\"triesDuration\": [[\(t0 + 17 * day), \(t0 + 17 * day + 20_000)]]",
            "\"triesDuration\": []"
        )
        XCTAssertEqual(3, try convert(state).history.count)
    }

    // A 0.1.0 state

    func testOnly010TranslationOneBuiltInIsTheEsv() throws {
        func translations(_ state: String) throws -> String {
            let upgraded = try upgrade(state.with(#""0.0.7""#, #""0.1.0""#))
            guard case .object(let settings) = upgraded["settings"], let translations = settings["translations"] else {
                throw FixtureError("no translations")
            }
            return try Json.encode(translations)
        }
        let builtIn = try translations(state007())
        XCTAssertTrue(builtIn.contains(#""id":1,"editable":false,"isDefault":false,"name":"ESV®","addressLanguage":"en","sourceId":"esv""#))
        XCTAssertEqual(2, builtIn.components(separatedBy: #""sourceId":null"#).count - 1)
        let named = try translations(state007().with(#""id": 1, "editable": false"#, #""id": 1, "editable": true"#))
        XCTAssertEqual(3, named.components(separatedBy: #""sourceId":null"#).count - 1)
    }

    private func state006(_ version: String = "0.0.6") -> String {
        """
        {
          "version": "\(version)",
          "apiVersion": "0.0.1",
          "lastChange": \(t0 + 6 * day),
          "dateSyncTry": \(t0 + 5 * day),
          "dateSyncSuccess": \(t0 + 5 * day),
          "passages": [
            { "id": 1001, "ownerId": null,
              "address": { "bookIndex": 42, "startChapterNum": 3, "startVerseNum": 16, "endChapterNum": 3, "endVerseNum": 16 },
              "versesNumber": 1, "verseText": "For God so loved the world...", "verseTranslation": 1,
              "dateCreated": \(t0), "dateEdited": \(t0), "dateTested": \(t0 + 3 * day), "minIntervalDaysNum": null,
              "selectedLevel": 2, "maxLevel": 2, "isNewLevelAwalible": false, "tags": ["Gospel"], "isReminderOn": true, "isCollapsed": false },
            { "id": 1002, "ownerId": null,
              "address": { "bookIndex": 18, "startChapterNum": 23, "startVerseNum": 1, "endChapterNum": 23, "endVerseNum": 6 },
              "versesNumber": 6, "verseText": "The Lord is my shepherd; I shall not want...", "verseTranslation": 2,
              "dateCreated": \(t0 + day / 2), "dateEdited": \(t0 + day / 2 + day), "dateTested": \(t0 + 5 * day), "minIntervalDaysNum": 14,
              "selectedLevel": 3, "maxLevel": 3, "isNewLevelAwalible": true, "tags": ["Archived", "Psalms"], "isReminderOn": false, "isCollapsed": true },
            { "id": 1003, "ownerId": 42,
              "address": { "bookIndex": 44, "startChapterNum": 8, "startVerseNum": 28, "endChapterNum": null, "endVerseNum": null },
              "versesNumber": 1, "verseText": "And we know that for those who love God all things work together for good...", "verseTranslation": 1,
              "dateCreated": \(t0 + day), "dateEdited": \(t0 + day), "dateTested": 0, "minIntervalDaysNum": null,
              "selectedLevel": 1, "maxLevel": 1, "isNewLevelAwalible": false, "tags": [], "isReminderOn": false, "isCollapsed": false },
            { "id": 1004, "ownerId": null,
              "address": { "bookIndex": 49, "startChapterNum": 4, "startVerseNum": 6, "endChapterNum": 4, "endVerseNum": 7 },
              "versesNumber": 2, "verseText": "Do not be anxious about anything...", "verseTranslation": 1,
              "dateCreated": \(t0 + 2 * day), "dateEdited": \(t0 + 2 * day), "dateTested": 0, "minIntervalDaysNum": null,
              "selectedLevel": 4, "maxLevel": 4, "isNewLevelAwalible": false, "tags": ["Gospel"], "isReminderOn": false, "isCollapsed": false }
          ],
          "testsActive": [
            \(test006(2007, 1003, 10, t0 + 7 * day))
          ],
          "testsHistory": [
            \(test006(2001, 1001, 10, t0 + day)),
            \(test006(2002, 1001, 11, t0 + 2 * day, extra: #""errorNumber": 1, "errorType": "wrongWord", "wrongWords": [[3, "loveed"]],"#)),
            \(test006(2003, 1001, 20, t0 + 3 * day, extra: #""errorNumber": 2, "errorType": "wrongAddressToVerse", "wrongAddress": [{ "bookIndex": 18, "startChapterNum": 23, "startVerseNum": 1, "endChapterNum": 23, "endVerseNum": 6 }], "wrongPassagesId": [1002],"#)),
            \(test006(2004, 1002, 10, t0 + 4 * day)),
            \(test006(2005, 1002, 30, t0 + 5 * day, seconds: 120)),
            \(test006(2006, 1999, 10, t0 + 6 * day))
          ],
          "langCode": "ua",
          "theme": "dark",
          "chapterNumbering": "eastern",
          "devMode": true,
          "reminderTimes": [28800, 72000],
          "userId": 42,
          "filters": { "tags": ["Archived", "Gospel"], "selectedLevels": [1, 2], "maxLevels": [3] },
          "sort": "resentlyCreated"
        }
        """
    }

    /// A 0.0.6 test; fields in `extra` come first and win, as the old fixture's spread does.
    private func test006(_ id: Int, _ passageId: Int, _ level: Int, _ startedAt: Int64, seconds: Int64 = 40, extra: String = "") -> String {
        let fields: [(String, String)] = [
            ("id", "\(id)"),
            ("sessionId", "\((startedAt - t0) / day + 1)"),
            ("passageId", "\(passageId)"),
            ("userId", "null"),
            ("dateStarted", "\(startedAt)"),
            ("dateFinished", "\(startedAt + seconds * 1000)"),
            ("level", "\(level)"),
            ("testData", "{}"),
            ("errorNumber", "0"),
            ("errorType", "null"),
            ("wrongAddress", "[]"),
            ("wrongPassagesId", "[]"),
            ("wrongWords", "[]"),
        ]
        let kept = fields.filter { !extra.contains("\"\($0.0)\":") }
        return "{ \(extra) " + kept.map { "\"\($0.0)\": \($0.1)" }.joined(separator: ", ") + " }"
    }

    private func state007() -> String {
        """
        {
          "version": "0.0.7",
          "apiVersion": "0.0.1",
          "lastChange": \(t0 + 17 * day),
          "dateSyncTry": \(t0 + 16 * day),
          "dateSyncSuccess": \(t0 + 16 * day),
          "passages": [
            { "id": 3101, "ownerId": 7,
              "address": { "bookIndex": 22, "startChapterNum": 41, "startVerseNum": 10, "endChapterNum": 41, "endVerseNum": 10 },
              "versesNumber": 1, "verseText": "Fear not, for I am with you...", "verseTranslation": 1,
              "dateCreated": \(t0 + 10 * day), "dateEdited": \(t0 + 10 * day), "dateTested": \(t0 + 14 * day), "minIntervalDaysNum": 7,
              "selectedLevel": 2, "maxLevel": 2, "isNewLevelAwalible": false, "tags": ["Comfort"], "isReminderOn": true, "isCollapsed": false },
            { "id": 3102, "ownerId": null,
              "address": { "bookIndex": 39, "startChapterNum": 6, "startVerseNum": 33, "endChapterNum": 6, "endVerseNum": 34 },
              "versesNumber": 2, "verseText": "But seek first the kingdom of God...", "verseTranslation": 1,
              "dateCreated": \(t0 + 11 * day), "dateEdited": \(t0 + 12 * day), "dateTested": \(t0 + 15 * day), "minIntervalDaysNum": null,
              "selectedLevel": 5, "maxLevel": 5, "isNewLevelAwalible": false, "tags": ["Gospel", "Boxed"], "isReminderOn": false, "isCollapsed": false },
            { "id": 3103, "ownerId": null,
              "address": { "bookIndex": 58, "startChapterNum": 1, "startVerseNum": 2, "endChapterNum": 1, "endVerseNum": 4 },
              "versesNumber": 3, "verseText": "Count it all joy, my brothers...", "verseTranslation": 2,
              "dateCreated": \(t0 + 12 * day), "dateEdited": \(t0 + 12 * day), "dateTested": 0, "minIntervalDaysNum": null,
              "selectedLevel": 1, "maxLevel": 1, "isNewLevelAwalible": false, "tags": ["Archived"], "isReminderOn": false, "isCollapsed": true }
          ],
          "testsActive": [
            { "id": 4006, "sessionId": 19, "passageId": 3103, "userId": 7, "triesDuration": [[\(t0 + 18 * day), \(t0 + 18 * day + 15_000)]],
              "isFinished": false, "level": 10, "testData": {}, "errorNumber": 0, "errorType": null, "wrongAddress": [], "wrongPassagesId": [], "wrongWords": [] }
          ],
          "testsHistory": [
            { "id": 4001, "sessionId": 14, "passageId": 3101, "userId": 7, "triesDuration": [[\(t0 + 13 * day), \(t0 + 13 * day + 45_000)]],
              "isFinished": true, "level": 10,
              "testData": { "addressOptions": [{ "bookIndex": 22, "startChapterNum": 41, "startVerseNum": 10, "endChapterNum": 41, "endVerseNum": 10 }], "showAddressOrFirstWords": true },
              "errorNumber": 0, "errorType": null, "wrongAddress": [], "wrongPassagesId": [], "wrongWords": [] },
            { "id": 4002, "sessionId": 15, "passageId": 3101, "userId": 7, "triesDuration": [[\(t0 + 14 * day), \(t0 + 14 * day + 60_000)]],
              "isFinished": true, "level": 21, "testData": {},
              "errorNumber": 1, "errorType": "wrongFirstWord", "wrongAddress": [], "wrongPassagesId": [3102], "wrongWords": [] },
            { "id": 4003, "sessionId": 16, "passageId": 3102, "userId": 7,
              "triesDuration": [[\(t0 + 15 * day), \(t0 + 15 * day + 90_000)], [\(t0 + 15 * day + 120_000), \(t0 + 15 * day + 210_000)]],
              "isFinished": true, "level": 50, "testData": { "missingWords": [2, 5], "sentenceRange": [0, 1] },
              "errorNumber": 3, "errorType": "wrongWord", "wrongAddress": [], "wrongPassagesId": [], "wrongWords": [[2, "sek"], [5, "kindom"]] },
            { "id": 4004, "sessionId": 17, "passageId": 3999, "userId": 7, "triesDuration": [[\(t0 + 16 * day), \(t0 + 16 * day + 80_000)]],
              "isFinished": true, "level": 30, "testData": {},
              "errorNumber": 0, "errorType": null, "wrongAddress": [], "wrongPassagesId": [], "wrongWords": [] },
            { "id": 4005, "sessionId": 18, "passageId": 3103, "userId": 7, "triesDuration": [[\(t0 + 17 * day), \(t0 + 17 * day + 20_000)]],
              "isFinished": false, "level": 10, "testData": {},
              "errorNumber": null, "errorType": null, "wrongAddress": [], "wrongPassagesId": [], "wrongWords": [] }
          ],
          "userId": 7,
          "filters": { "tags": ["Archived"], "selectedLevels": [5], "maxLevels": [], "translations": [1, 3] },
          "sort": "oldestToTrain",
          "settings": {
            "langCode": "ua", "theme": "dark", "devMode": true, "chapterNumbering": "eastern",
            "hapticsEnabled": false, "soundsEnabled": false, "compressOldTestsData": false, "autoIncreeseLevel": true,
            "leftSwipeTag": "Boxed", "remindersEnabled": true, "remindersSmartTime": false,
            "remindersList": [{ "id": 5001, "enabled": true, "timeInSec": 25200,
              "days": { "dayMO": true, "dayTU": false, "dayWE": true, "dayTH": false, "dayFR": true, "daySA": false, "daySU": false } }],
            "translations": [
              { "id": 1, "editable": false, "isDefault": false, "name": "ESV®", "addressLanguage": "en" },
              { "id": 2, "editable": false, "isDefault": true, "name": "UCVNTR", "addressLanguage": "ua" },
              { "id": 3, "editable": true, "isDefault": false, "name": "Огієнко", "addressLanguage": "ua" }
            ],
            "homeScreenStatsType": "dayStreak", "homeScreenWeeklyMetric": "minutes", "trainModesList": []
          }
        }
        """
    }
}
