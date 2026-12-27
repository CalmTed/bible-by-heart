import Foundation
import XCTest

@testable import Core

/// The samples are the ones the old app's own reducer produced, as the old-data notes list them.
final class OldStateConverterTest: XCTestCase {
    private let now: Int64 = 1_800_000_000_000

    private func convert(_ state: String = sampleState) throws -> OldAppData {
        try convertOld(state, now: now)
    }

    private func refused(_ state: String) -> OldStateException? {
        do {
            _ = try convert(state)
            XCTFail("the state was converted")
            return nil
        } catch let refusal as OldStateException {
            return refusal
        } catch {
            XCTFail("another error: \(error)")
            return nil
        }
    }

    func testAPassageKeepsEverythingTheOldAppHeld() throws {
        let data = try convert()
        let john = data.passages[0]
        XCTAssertEqual(try addr(42, 3, 16, 3, 17), john.address)
        XCTAssertEqual("esv", john.translationId)
        XCTAssertEqual("", john.text)
        XCTAssertEqual(
            [
                john.id:
                    "For God so loved the world, that he gave his only Son. Whoever believes in him should not perish but have eternal life."
            ],
            data.esvTexts
        )
        XCTAssertEqual(1_796_029_200_000, john.createdAt)
        XCTAssertEqual(1_796_029_300_000, john.updatedAt)
        XCTAssertEqual(.two, john.level)
        XCTAssertEqual(.three, john.maxLevel)
        XCTAssertTrue(john.levelUpAvailable)
        XCTAssertEqual([.one: 1_796_029_200_000, .two: 1_796_100_000_000, .three: 1_796_200_000_000], john.levelReachedAt)
        XCTAssertEqual(3, john.repeatEveryDays)
        XCTAssertTrue(john.repeatReminderOn)
        XCTAssertTrue(john.collapsed)
        XCTAssertEqual([tagId(data, "Favourites")], john.tagIds)
    }

    func testAOneVersePassageWithNoTranslationNamedHasNoEndAndNoTranslation() throws {
        let psalm = try convert().passages[1]
        XCTAssertEqual(try addr(18, 23, 1), psalm.address)
        XCTAssertNil(psalm.translationId)
        XCTAssertEqual([], psalm.tagIds)
        XCTAssertEqual(.one, psalm.level)
        XCTAssertEqual([:], psalm.levelReachedAt)
        XCTAssertNil(psalm.repeatEveryDays)
    }

    func testAPassageInAnotherTranslationKeepsItsOwnText() throws {
        XCTAssertEqual("Господь мій пастир, тож не матиму нестатку.", try convert().passages[1].text)
    }

    func testAOneVerseRangeStoredAsStartEqualsEndBecomesOneVerse() throws {
        let state = Self.sampleState.with(#""endChapterNum": null, "endVerseNum": null"#, #""endChapterNum": 22, "endVerseNum": 0"#)
        XCTAssertEqual(try addr(18, 23, 1), try convert(state).passages[1].address)
    }

    func testAnAddressWithHalfAnEndIsRefused() {
        let state = Self.sampleState.with(#""endChapterNum": null, "endVerseNum": null"#, #""endChapterNum": 22, "endVerseNum": null"#)
        XCTAssertTrue(refused(state)?.message.hasPrefix("passages[1].address") == true)
    }

    func testARangeEndingBeforeItStartsIsRefused() {
        let state = Self.sampleState.with(#""endChapterNum": 2, "endVerseNum": 16"#, #""endChapterNum": 1, "endVerseNum": 16"#)
        XCTAssertTrue(refused(state)?.message.hasPrefix("passages[0].address") == true)
    }

    func testEveryPassageGetsItsOwnNewId() throws {
        let ids = try convert().passages.map(\.id)
        XCTAssertEqual(ids.count, Set(ids).count)
        for id in ids { XCTAssertTrue(id.hasPrefix("id")) }
    }

    func testAPassageIdTwiceIsRefused() {
        XCTAssertNotNil(refused(Self.sampleState.with("629046234", "898389436")))
    }

    func testEachTagNameBecomesOneTagWhereverItAppears() throws {
        let data = try convert()
        XCTAssertEqual(["Favourites", "Archived"], data.tags.map(\.name))
        for tag in data.tags { XCTAssertEqual(now, tag.updatedAt) }
        let archived = tagId(data, "Archived")
        XCTAssertEqual(archived, data.settings.swipeTagId)
        XCTAssertEqual([archived], data.trainModes[0].excludeTagIds)
    }

    func testTheTrainModesKeepTheirSettings() throws {
        let modes = try convert().trainModes
        let builtIn = modes[0]
        XCTAssertEqual("Default training mode", builtIn.name)
        XCTAssertTrue(builtIn.builtIn)
        XCTAssertEqual(10, builtIn.sessionLength)
        XCTAssertNil(builtIn.translationId)
        XCTAssertEqual(.oldestTrained, builtIn.order)
        XCTAssertNil(builtIn.testAsLevel)

        let own = modes[1]
        XCTAssertEqual("Ukrainian", own.name)
        XCTAssertFalse(own.builtIn)
        XCTAssertFalse(own.enabled)
        XCTAssertEqual(7, own.sessionLength)
        XCTAssertEqual("ukr-turk", own.translationId)
        XCTAssertEqual(.four, own.testAsLevel)
        XCTAssertEqual(.recentlyCreated, own.order)
        XCTAssertEqual(now, own.updatedAt)
    }

    func testATrainModeIdTwiceIsRefused() {
        XCTAssertTrue(refused(Self.sampleState.with(#""id": 41,"#, #""id": 3,"#))?.message.contains("id 3 appears twice") == true)
    }

    func testALengthOfInfinityOrNothingMeansEveryPassage() throws {
        func lengthOf(_ json: String) throws -> Int? {
            try convert(Self.sampleState.with(#""length": "7""#, #""length": \#(json)"#)).trainModes[1].sessionLength
        }
        XCTAssertNil(try lengthOf(#""Infinity""#))
        XCTAssertNil(try lengthOf("null"))
        XCTAssertNil(try lengthOf("0"))
        XCTAssertNil(try lengthOf(#""""#))
        XCTAssertEqual(19, try lengthOf(#""19""#))
        XCTAssertEqual(12, try lengthOf("12"))
        XCTAssertNotNil(refused(Self.sampleState.with(#""length": "7""#, #""length": "many""#)))
    }

    func testEveryOldOrderHasItsCounterpart() throws {
        let orders: [(String, PassageOrder)] = [
            ("address", .address),
            ("resentlyCreated", .recentlyCreated),
            ("oldestToTrain", .oldestTrained),
            ("selectedLevel", .level),
            ("maxLevel", .maxLevel),
        ]
        for (old, order) in orders {
            XCTAssertEqual(order, try convert(Self.sampleState.with(#""resentlyCreated""#, "\"\(old)\"")).trainModes[1].order)
        }
        XCTAssertNotNil(refused(Self.sampleState.with(#""resentlyCreated""#, #""byColour""#)))
    }

    func testTheSettingsCarryOver() throws {
        let data = try convert()
        XCTAssertEqual(
            Settings(
                language: .ukrainian,
                appearance: .dark,
                haptics: false,
                autoLevelUp: false,
                levelTarget: .words,
                swipeTagId: tagId(data, "Archived"),
                reminders: true,
                smartReminderTime: false,
                weeklyMetric: .minutes,
                activeTrainModeId: data.trainModes[1].id,
                developerMode: true
            ),
            data.settings
        )
    }

    func testLevelsEarnedInTheOldAppKeepRisingAsFarAsTheyHad() throws {
        func targetAt(_ highest: Int) throws -> LevelTarget? {
            try convert(Self.sampleState.with(#""maxLevel": 3"#, "\"maxLevel\": \(highest)")).settings.levelTarget
        }
        XCTAssertNil(try targetAt(2))
        XCTAssertEqual(.words, try targetAt(3))
        XCTAssertEqual(.whole, try targetAt(5))
    }

    func testEnglishAndTheSystemThemeCarryOver() throws {
        let settings = try convert(Self.sampleState.with(#""ua","#, #""en","#).with(#""dark""#, #""auto""#)).settings
        XCTAssertEqual(.english, settings.language)
        XCTAssertEqual(.system, settings.appearance)
    }

    func testAPassageOfATranslationWithNoTextSourceBecomesOwnTextAndKeepsItsText() throws {
        let data = try convert()
        XCTAssertNil(data.passages[2].translationId)
        XCTAssertFalse(data.passages[2].text.isEmpty)
    }

    func testATranslationWithNoTextSourceInAnyLanguageStillConverts() throws {
        let data = try convert(
            Self.sampleState.with(
                #""sourceId": null, "addressLanguage": "ua""#, #""sourceId": null, "addressLanguage": "de""#
            ))
        XCTAssertNil(data.passages[2].translationId)
    }

    func testATranslationNoLongerListedBecomesNone() throws {
        XCTAssertNil(try convert(Self.sampleState.with(#""verseTranslation": 1,"#, #""verseTranslation": 99,"#)).passages[0].translationId)
    }

    func testATestKeepsItsTriesErrorsAndQuestion() throws {
        let data = try convert()
        let test = data.history[0]
        XCTAssertEqual(data.passages[0].id, test.passageId)
        XCTAssertEqual(.l10, test.level)
        XCTAssertEqual(
            [
                TestTry(startedAt: 1_796_029_200_000, finishedAt: 1_796_029_204_000),
                TestTry(startedAt: 1_796_029_208_000, finishedAt: 1_796_029_212_000),
            ],
            test.tries
        )
        XCTAssertEqual(1_796_029_212_000, test.createdAt)
        XCTAssertEqual(1, test.errorCount)
        XCTAssertEqual([.wrongWord], test.errorKinds)
        XCTAssertEqual([WrongWord(index: 1, given: "lovd")], test.wrongWords)
        XCTAssertEqual(TestQuestion(), test.question)
    }

    func testTestsOfOneSessionShareTheirNewSessionId() throws {
        let history = try convert().history
        XCTAssertEqual(history[0].sessionId, history[1].sessionId)
        XCTAssertNotEqual(history[0].sessionId, history[2].sessionId)
        XCTAssertEqual(3, Set(history.map(\.id)).count)
    }

    func testOneOldHistoryMovedTwiceHasTheSameTestIdsSoTwoPhonesNeverCountItTwice() throws {
        guard case .object(let state) = try Json.decode(Self.sampleState) else { throw FixtureError("the sample is not an object") }
        let once = try OldStateConverter.convert(state, now: now) { "a\(UUID().uuidString)" }
        let twice = try OldStateConverter.convert(state, now: now + 1000) { "b\(UUID().uuidString)" }
        XCTAssertNotEqual(once.passages.map(\.id), twice.passages.map(\.id))
        XCTAssertEqual(once.history.map(\.id), twice.history.map(\.id))
        for test in once.history { XCTAssertTrue(test.id.hasPrefix("old-\(test.createdAt)-\(test.level.code)"), test.id) }
    }

    func testAQuestionPointsToTheNewIds() throws {
        let data = try convert()
        let test = data.history[1]
        XCTAssertEqual(0, test.errorCount)
        XCTAssertEqual(
            TestQuestion(
                addressOptions: [try addr(42, 3, 16, 3, 17), try addr(18, 23, 1)],
                passageOptionIds: [data.passages[0].id, data.passages[1].id],
                missingWords: [2, 5],
                showsAddress: true,
                sentences: 1...2
            ),
            test.question
        )
        XCTAssertEqual([try addr(0, 1, 1)], test.wrongAddresses)
        XCTAssertEqual([data.passages[1].id], test.wrongPassageIds)
        XCTAssertEqual([.wrongAddressForText, .levelDown], test.errorKinds)
    }

    func testTheTestsOfADeletedPassageShareOneIdOfTheirOwn() throws {
        let data = try convert()
        let third = data.history[2]
        XCTAssertFalse(data.passages.map(\.id).contains(third.passageId))
        XCTAssertEqual([third.passageId], third.wrongPassageIds)
    }

    func testAnEmptySentenceRangeMeansTheWholePassage() throws {
        XCTAssertNil(try convert(Self.sampleState.with("[1, 3]", "[]")).history[1].question.sentences)
    }

    func testARangeHoldingNoSentenceMeansTheWholePassage() throws {
        XCTAssertNil(try convert(Self.sampleState.with("[1, 3]", "[2, 2]")).history[1].question.sentences)
    }

    func testEveryOldErrorTypeHasItsCounterpart() throws {
        let kinds: [(String, TestErrorKind)] = [
            ("wrongAddressToVerse", .wrongAddressForText),
            ("wrongVerseToAddress", .wrongTextForAddress),
            ("wrongWord", .wrongWord),
            ("wrongFirstWord", .wrongFirstWord),
            ("moreThenOneCharacter", .moreThanOneCharacter),
            ("downgrading", .levelDown),
            ("other", .other),
        ]
        for (old, kind) in kinds {
            XCTAssertEqual([kind], try convert(Self.sampleState.with(#"["wrongWord"]"#, "[\"\(old)\"]")).history[0].errorKinds)
        }
        XCTAssertTrue(refused(Self.sampleState.with(#"["wrongWord"]"#, #"["typo"]"#))?.message.hasPrefix("testsHistory[0].et[0]") == true)
    }

    func testATestWithNoTriesIsRefused() {
        XCTAssertNotNil(refused(Self.sampleState.with("[[1796029200000, 1796029204000], [1796029208000, 1796029212000]]", "[]")))
    }

    func testAnUnknownTestLevelIsRefused() {
        XCTAssertNotNil(refused(Self.sampleState.with(#""l": 10,"#, #""l": 60,"#)))
    }

    func testAStateVersionTheOldAppNeverWroteIsRefused() {
        XCTAssertTrue(refused(Self.sampleState.with(#""0.1.1""#, #""0.0.3""#))?.message.contains("0.0.3") == true)
    }

    func testAnEmptyStateGivesOnlyTheTrainModesTagsAndSettings() throws {
        let data = try convert(Self.sampleState.emptyingList("passages").emptyingList("testsHistory"))
        XCTAssertEqual([], data.passages)
        XCTAssertEqual([], data.history)
        XCTAssertEqual(2, data.trainModes.count)
        XCTAssertEqual(["Archived"], data.tags.map(\.name))
        XCTAssertEqual(TrainMode.defaultSessionLength, data.trainModes[0].sessionLength)
    }

    private func tagId(_ data: OldAppData, _ name: String) -> String {
        data.tags.first { $0.name == name }?.id ?? "no tag \(name)"
    }

    static let sampleState = """
        {
          "version": "0.1.1",
          "passages": [
            {
              "id": 898389436,
              "ownerId": null,
              "address": { "bookIndex": 42, "startChapterNum": 2, "startVerseNum": 15, "endChapterNum": 2, "endVerseNum": 16 },
              "versesNumber": 2,
              "verseText": "For God so loved the world, that he gave his only Son. Whoever believes in him should not perish but have eternal life.",
              "verseTranslation": 1,
              "dateCreated": 1796029200000,
              "dateEdited": 1796029300000,
              "dateTested": 1796029212000,
              "minIntervalDaysNum": 3,
              "selectedLevel": 2,
              "maxLevel": 3,
              "upgradeDates": { "1": 1796029200000, "2": 1796100000000, "3": 1796200000000, "4": 0, "5": 0 },
              "isNewLevelAwalible": true,
              "tags": ["Favourites", "Favourites"],
              "isReminderOn": true,
              "isCollapsed": true
            },
            {
              "id": 629046234,
              "ownerId": null,
              "address": { "bookIndex": 18, "startChapterNum": 22, "startVerseNum": 0, "endChapterNum": null, "endVerseNum": null },
              "versesNumber": 1,
              "verseText": "Господь мій пастир, тож не матиму нестатку.",
              "verseTranslation": null,
              "dateCreated": 1796029200000,
              "dateEdited": 1796029200000,
              "dateTested": 0,
              "minIntervalDaysNum": null,
              "selectedLevel": 1,
              "maxLevel": 1,
              "upgradeDates": { "1": 0, "2": 0, "3": 0, "4": 0, "5": 0 },
              "isNewLevelAwalible": false,
              "tags": [],
              "isReminderOn": false,
              "isCollapsed": false
            },
            {
              "id": 5551,
              "ownerId": null,
              "address": { "bookIndex": 0, "startChapterNum": 0, "startVerseNum": 0, "endChapterNum": null, "endVerseNum": null },
              "versesNumber": 1,
              "verseText": "На початку",
              "verseTranslation": 912345678,
              "dateCreated": 1796029200000,
              "dateEdited": 1796029200000,
              "dateTested": 0,
              "minIntervalDaysNum": null,
              "selectedLevel": 1,
              "maxLevel": 1,
              "upgradeDates": { "1": 0, "2": 0, "3": 0, "4": 0, "5": 0 },
              "isNewLevelAwalible": false,
              "tags": [],
              "isReminderOn": false,
              "isCollapsed": false
            }
          ],
          "testsHistory": [
            {
              "i": 249182176, "si": 9285709, "pi": 898389436, "ui": null,
              "td": [[1796029200000, 1796029204000], [1796029208000, 1796029212000]],
              "f": true, "l": 10, "d": {}, "en": 1, "et": ["wrongWord"], "wa": [], "wp": [], "ww": [[1, "lovd"]],
              "errorNumber": null, "errorType": null
            },
            {
              "i": 249182177, "si": 9285709, "pi": 629046234, "ui": null,
              "td": [[1796029213000, 1796029220000]],
              "f": true, "l": 21,
              "d": {
                "addressOptions": [
                  { "bookIndex": 42, "startChapterNum": 2, "startVerseNum": 15, "endChapterNum": 2, "endVerseNum": 16 },
                  { "bookIndex": 18, "startChapterNum": 22, "startVerseNum": 0, "endChapterNum": null, "endVerseNum": null }
                ],
                "passagesOptions": [ { "id": 898389436 }, { "id": 629046234 } ],
                "missingWords": [2, 5],
                "showAddressOrFirstWords": true,
                "sentenceRange": [1, 3]
              },
              "en": null, "et": ["wrongAddressToVerse", "downgrading"],
              "wa": [ { "bookIndex": 0, "startChapterNum": 0, "startVerseNum": 0, "endChapterNum": null, "endVerseNum": null } ],
              "wp": [629046234], "ww": [],
              "errorNumber": null, "errorType": null
            },
            {
              "i": 249182178, "si": 777, "pi": 123, "ui": null,
              "td": [[1796000000000, 1796000005000]],
              "f": true, "l": 50, "d": {}, "en": 0, "et": [], "wa": [], "wp": [123], "ww": [],
              "errorNumber": null, "errorType": null
            }
          ],
          "testsActive": [],
          "settings": {
            "langCode": "ua",
            "theme": "dark",
            "devModeEnabled": true,
            "devModeActivationTime": null,
            "chapterNumbering": "vestern",
            "hapticsEnabled": false,
            "soundsEnabled": true,
            "compressOldTestsData": true,
            "autoIncreaseLevel": false,
            "leftSwipeTag": "Archived",
            "remindersEnabled": true,
            "remindersSmartTime": false,
            "remindersList": [],
            "translations": [
              { "id": 6, "editable": false, "name": "Переклад Турконяка", "sourceId": "ukr-turk", "addressLanguage": "ua", "isDefault": false },
              { "id": 1, "editable": false, "name": "ESV®", "sourceId": "esv", "addressLanguage": "en", "isDefault": true },
              { "id": 912345678, "editable": true, "name": "Моя", "sourceId": null, "addressLanguage": "ua", "isDefault": false }
            ],
            "homeScreenStatsType": "auto",
            "homeScreenWeeklyMetric": "minutes",
            "trainModesList": [
              { "id": 3, "editable": false, "name": "Default training mode", "enabled": true,
                "length": 10, "translation": 0, "includeTags": [], "excludeTags": ["Archived"],
                "testAsLevel": null, "sort": "oldestToTrain" },
              { "id": 41, "editable": true, "name": "Ukrainian", "enabled": false,
                "length": "7", "translation": 6, "includeTags": [], "excludeTags": [],
                "testAsLevel": 4, "sort": "resentlyCreated" }
            ],
            "activeTrainModeId": 41
          },
          "filters": { "tags": ["Archived"], "selectedLevels": [], "maxLevels": [], "translations": [] },
          "sort": "address",
          "statsDateRange": { "from": 0, "to": -1 },
          "lastBackup": 0,
          "lastChange": 1796029300000
        }
        """
}

/// Converts the old state in `text` at `now`, with ids made in order (`id1`, `id2`, …), so a
/// second conversion gives the same ones.
func convertOld(_ text: String, now: Int64) throws -> OldAppData {
    guard case .object(let state) = try Json.decode(text) else { throw FixtureError("the sample is not an object") }
    return try OldStateConverter.convert(state, now: now, newId: counter())
}

/// Ids made in order: `id1`, `id2`, …
func counter() -> () -> String {
    var next = 0
    return {
        next += 1
        return "id\(next)"
    }
}

extension String {
    /// The text with every `old` replaced by `new`, as Kotlin's `replace`.
    func with(_ old: String, _ new: String) -> String { replacingOccurrences(of: old, with: new) }

    /// The text with the top-level list `"<key>": [ … ]` of a sample emptied: from the key to the
    /// first line that closes a list at two spaces in.
    func emptyingList(_ key: String) -> String {
        guard let start = range(of: "\"\(key)\": ["), let end = range(of: "\n  ],", range: start.upperBound..<endIndex) else {
            return self
        }
        return replacingCharacters(in: start.lowerBound..<end.upperBound, with: "\"\(key)\": [],")
    }
}
