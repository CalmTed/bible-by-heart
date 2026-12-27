import Core
import XCTest

final class SyncFormTest: XCTestCase {
    /// Each record Android sent comes back the same through this app's models.
    func testEveryRecordComesBackAsAndroidSentIt() throws {
        for testCase in try SyncJoinFixture.cases("form") {
            let record = try SyncJoinFixture.record(testCase["record"])
            let again: SyncRecord?
            switch record.part {
            case .tags: again = SyncForm.tag(try SyncForm.tag(record), copy: nil)
            case .passages:
                let passage = try SyncForm.passage(record, mine: nil)
                again = SyncForm.passage(passage, copy: nil)
            case .trainModes: again = SyncForm.trainMode(try SyncForm.trainMode(record), copy: nil)
            case .settings:
                again = SyncForm.setting(
                    record.id, value: try XCTUnwrap(SyncForm.settingValue(record)), updatedAt: record.updatedAt, copy: nil)
            case .history: again = SyncForm.test(try SyncForm.test(record))
            }
            XCTAssertTrue(try XCTUnwrap(again).same(record), "\(record.json)")
        }
    }

    func testAPassageKeepsWhatStaysOnThePhone() throws {
        let typed = try Passage(
            id: "p", updatedAt: 1, createdAt: 1, translationId: TranslationText.esv,
            address: try Address(book: 43, startChapter: 3, startVerse: 16),
            text: "For God", collapsed: true, ownText: true
        )
        let sent = SyncForm.passage(typed, copy: nil)
        XCTAssertNil(sent.json["collapsed"])
        guard case .object(let words) = sent.json["words"] else { return XCTFail("no words") }
        XCTAssertNil(words["text"])
        XCTAssertEqual(typed, try SyncForm.passage(sent, mine: typed))
    }

    func testAnAddressGoesInTheNamesOfTheContractWithNullEndsForOneVerse() throws {
        let range = try Passage(
            id: "p", updatedAt: 1, createdAt: 1, translationId: "kjv",
            address: try Address(book: 42, startChapter: 3, startVerse: 16, endChapter: 3, endVerse: 17), text: "For God"
        )
        guard case .object(let words) = SyncForm.passage(range, copy: nil).json["words"] else { return XCTFail("no words") }
        XCTAssertEqual(
            #"{"bookIndex":42,"startChapterNum":3,"startVerseNum":16,"endChapterNum":3,"endVerseNum":17}"#,
            try Json.encode(try XCTUnwrap(words["address"])))
        XCTAssertEqual(range, try SyncForm.passage(SyncForm.passage(range, copy: nil), mine: nil))
        let one = SyncForm.address(try Address(book: 18, startChapter: 23, startVerse: 1))
        XCTAssertEqual(
            #"{"bookIndex":18,"startChapterNum":23,"startVerseNum":1,"endChapterNum":null,"endVerseNum":null}"#,
            try Json.encode(one))
    }

    func testSettingsOfThePhoneStayOnIt() {
        XCTAssertNil(SyncForm.setting("haptics", value: .boolean(false), updatedAt: 1, copy: nil))
        XCTAssertNil(SyncForm.setting("developer-mode", value: .boolean(true), updatedAt: 1, copy: nil))
        XCTAssertNotNil(SyncForm.setting("appearance", value: .string("dark"), updatedAt: 1, copy: nil))
    }

    func testAMemberANewerAppAddedIsPassedOn() throws {
        let copy = SyncForm.tag(Tag(id: "t", updatedAt: 1, name: "Church"), copy: nil).with("color", .string("red"))
        let sent = SyncForm.tag(Tag(id: "t", updatedAt: 2, name: "Home"), copy: copy)
        XCTAssertEqual(.string("red"), sent.json["color"])
        XCTAssertEqual(.string("Home"), sent.json["name"])
    }

    func testAValueOnlyANewerAppKnowsIsNotReadableAndANewMemberIs() throws {
        let mode = SyncForm.trainMode(TrainMode(id: "m", updatedAt: 100, name: "Default"), copy: nil)
        XCTAssertTrue(SyncForm.readable(mode.with("mood", .string("calm"))))
        XCTAssertFalse(SyncForm.readable(mode.with("order", .string("by-mood"))))
        func setting(_ code: String, _ value: String) throws -> SyncRecord {
            try XCTUnwrap(SyncForm.setting(code, value: .string(value), updatedAt: 100, copy: nil))
        }
        XCTAssertTrue(SyncForm.readable(try setting("appearance", "dark")))
        XCTAssertFalse(SyncForm.readable(try setting("appearance", "sepia")))
        XCTAssertTrue(SyncForm.readable(try setting("a-newer-setting", "sepia")))
        let test = SyncForm.test(
            HistoryEntry(
                id: "h", createdAt: 1, sessionId: "s", passageId: "p", level: .l10, tries: [TestTry(startedAt: 0, finishedAt: 1)],
                question: TestQuestion(), errorCount: 0))
        XCTAssertTrue(SyncForm.readable(test))
        XCTAssertFalse(SyncForm.readable(test.with("level", .integer(99))))
    }
}
