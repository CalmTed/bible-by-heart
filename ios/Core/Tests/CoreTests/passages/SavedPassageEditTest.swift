import Core
import XCTest

final class SavedPassageEditTest: XCTestCase {
    private let verse = "For God so loved the world"
    private func john316() throws -> Address { try addr(42, 3, 16) }

    /// The saved passage of these tests, with what a test changes in it.
    private func saved(
        translationId: String? = "kjv",
        text: String? = nil,
        maxLevel: PassageLevel = .four,
        levelUpAvailable: Bool = true,
        repeatReminderOn: Bool = false
    ) throws -> Passage {
        try Passage(
            id: "p", updatedAt: 5, createdAt: 1, translationId: translationId, address: try john316(), text: text ?? verse,
            tagIds: ["a", "b"], level: .three, maxLevel: maxLevel, levelUpAvailable: levelUpAvailable, repeatEveryDays: 7,
            repeatReminderOn: repeatReminderOn
        )
    }

    private func edit(_ change: (inout SavedPassageEdit) -> Void) throws -> SavedPassageEdit {
        var edit = SavedPassageEdit.of(try saved())
        change(&edit)
        return edit
    }

    func testASavedPassageOpensAsItIsUnchanged() throws {
        let edit = SavedPassageEdit.of(try saved())
        XCTAssertEqual("kjv", edit.translationId)
        XCTAssertEqual(try john316(), edit.address)
        XCTAssertEqual(verse, edit.edited.text)
        XCTAssertEqual(["a", "b"], edit.tags.chosenIds)
        XCTAssertFalse(edit.differs(from: try saved()))
    }

    func testTheTranslationsTextComingIsNoChange() throws {
        let edit = try self.edit { $0.edited = $0.edited.arrived(verse) }
        XCTAssertNil(edit.edited.own)
        XCTAssertFalse(edit.differs(from: try saved()))
    }

    func testASavedHandChangeStaysWhenTheTranslationsTextComes() throws {
        let own = try saved(text: "\(verse), that he gave")
        var edit = SavedPassageEdit.of(own)
        edit.edited = edit.edited.arrived(verse)
        XCTAssertEqual("\(verse), that he gave", edit.edited.text)
        XCTAssertTrue(edit.edited.canPutBack)
        XCTAssertFalse(edit.differs(from: own))
    }

    func testTheTextTheAddressTheTranslationAndTheTagsAreEachAChange() throws {
        let saved = try self.saved()
        XCTAssertTrue(try edit { $0.edited = $0.edited.open().typed("For God") }.differs(from: saved))
        let john317 = try addr(42, 3, 17)
        XCTAssertTrue(try edit { $0.address = john317 }.differs(from: saved))
        XCTAssertTrue(try edit { $0.translationId = "ubio" }.differs(from: saved))
        XCTAssertTrue(try edit { $0.tags = $0.tags.switched("b") }.differs(from: saved))
        XCTAssertTrue(try edit { $0.tags.newNames = ["Hope"] }.differs(from: saved))
        XCTAssertTrue(try edit { $0.level = .one }.differs(from: saved))
        XCTAssertTrue(try edit { $0.tags.archive = true }.differs(from: saved))
    }

    func testASavedPassageOpensAtItsLevel() throws {
        XCTAssertEqual(.three, SavedPassageEdit.of(try saved()).level)
    }

    func testOnlyTheLevelsTheHistoryEarnedArePickable() throws {
        XCTAssertEqual([.one, .two, .three, .four], SavedPassageEdit.pickable(try saved()))
        XCTAssertEqual([.one], SavedPassageEdit.pickable(try saved(maxLevel: .one)))
    }

    func testTheEarnedLevelIsReadyOnlyWhileItIsNotTaken() throws {
        XCTAssertEqual(.four, SavedPassageEdit.ready(try saved(), .three))
        XCTAssertEqual(.four, SavedPassageEdit.ready(try saved(), .one))
        XCTAssertNil(SavedPassageEdit.ready(try saved(), .four))
        XCTAssertNil(SavedPassageEdit.ready(try saved(levelUpAvailable: false), .three))
    }

    private func changed(
        _ saved: Passage, opened: Passage? = nil, _ translationId: String = "kjv", address: Address? = nil, text: String? = nil,
        tagIds: [String]? = nil, level: PassageLevel?, every: Int? = nil
    ) throws -> Passage {
        try SavedPassageEdit.changed(
            saved, opened: opened ?? saved, translationId: translationId, address: try address ?? john316(), text: text ?? verse,
            tagIds: tagIds ?? saved.tagIds, level: level, repeatEveryDays: every
        )
    }

    func testTakingTheReadyLevelSavesItAndOffersItNoMore() throws {
        let changed = try self.changed(try saved(), level: .four)
        XCTAssertEqual(.four, changed.level)
        XCTAssertEqual(.four, changed.maxLevel)
        XCTAssertFalse(changed.levelUpAvailable)
    }

    func testPickingALowerLevelPassesTheReadyOneBy() throws {
        let changed = try self.changed(try saved(), level: .two)
        XCTAssertEqual(.two, changed.level)
        XCTAssertFalse(changed.levelUpAvailable)
    }

    func testKeepingTheLevelKeepsTheReadyOneOffered() throws {
        XCTAssertTrue(try changed(try saved(), tagIds: ["c"], level: .three).levelUpAvailable)
        XCTAssertTrue(try changed(try saved(), tagIds: ["c"], level: nil).levelUpAvailable)
    }

    func testALevelAloneChangesNothingElse() throws {
        var expected = try saved()
        expected.level = .two
        expected.levelUpAvailable = false
        XCTAssertEqual(expected, SavedPassageEdit.leveled(try saved(), .two))
    }

    func testALevelAloneKeepsTheReadyOneOfferedWhileTheLevelStays() throws {
        XCTAssertTrue(SavedPassageEdit.leveled(try saved(), .three).levelUpAvailable)
        XCTAssertFalse(SavedPassageEdit.leveled(try saved(), .four).levelUpAvailable)
        XCTAssertEqual(.three, SavedPassageEdit.leveled(try saved(), .five).level)
    }

    func testALevelNotEarnedIsNotSaved() throws {
        let changed = try self.changed(try saved(), level: .five)
        XCTAssertEqual(.three, changed.level)
        XCTAssertTrue(changed.levelUpAvailable)
    }

    func testTagsInAnotherOrderAreNoChange() throws {
        XCTAssertFalse(try edit { $0.tags = $0.tags.switched("a").switched("a") }.differs(from: try saved()))
    }

    func testOwnTextOpensAsOwnTextAndIsSavedWithNoTranslation() throws {
        let own = try saved(translationId: nil)
        let edit = SavedPassageEdit.of(own)
        XCTAssertEqual(OwnText.id, edit.translationId)
        XCTAssertFalse(edit.differs(from: own))
        XCTAssertNil(try changed(own, OwnText.id, text: "Mine", tagIds: [], level: nil).translationId)
    }

    func testAnEsvPassageKeepsNoTextSoItsFetchedTextIsNoChange() throws {
        let esv = try saved(translationId: TranslationText.esv, text: "")
        var edit = SavedPassageEdit.of(esv)
        XCTAssertNil(edit.edited.text)
        edit.edited = edit.edited.arrived(verse)
        XCTAssertFalse(edit.differs(from: esv))
        XCTAssertEqual("", try changed(esv, TranslationText.esv, tagIds: [], level: nil).text)
    }

    func testAChangeKeepsTheLevelsAndTheRepeating() throws {
        let john317 = try addr(42, 3, 17)
        let changed = try self.changed(try self.saved(), "ubio", address: john317, text: "Бо так Бог", tagIds: ["c"], level: .three)
        let saved = try self.saved()
        XCTAssertEqual(
            try Passage(
                id: saved.id, updatedAt: saved.updatedAt, createdAt: saved.createdAt, translationId: "ubio", address: john317,
                text: "Бо так Бог", tagIds: ["c"], level: saved.level, maxLevel: saved.maxLevel,
                levelUpAvailable: saved.levelUpAvailable, repeatEveryDays: 7
            ),
            changed
        )
        XCTAssertEqual(.three, changed.level)
        XCTAssertEqual(7, changed.repeatEveryDays)
    }

    func testAPassageOpensWithItsRepeatAndARepeatWithItsReminderOffOpensAsNotRepeated() throws {
        XCTAssertEqual(7, SavedPassageEdit.of(try saved(repeatReminderOn: true)).repeatEveryDays)
        XCTAssertNil(SavedPassageEdit.of(try saved()).repeatEveryDays)
    }

    func testTheRepeatIsAChangeAndIsSavedTurnedOnOrOff() throws {
        let repeated = try saved(repeatReminderOn: true)
        var more = SavedPassageEdit.of(repeated)
        more.repeatEveryDays = 8
        XCTAssertTrue(more.differs(from: repeated))
        var none = SavedPassageEdit.of(repeated)
        none.repeatEveryDays = nil
        XCTAssertTrue(none.differs(from: repeated))
        let longer = try changed(repeated, level: nil, every: 8)
        XCTAssertEqual(8, longer.repeatEveryDays)
        XCTAssertTrue(longer.repeatReminderOn)
        let off = try changed(repeated, level: nil, every: nil)
        XCTAssertNil(off.repeatEveryDays)
        XCTAssertFalse(off.repeatReminderOn)
    }

    func testAnEditorOpenedBeforeASyncKeepsWhatTheSyncBroughtAndSavesOnlyItsOwnChange() throws {
        let opened = try saved()
        var synced = try saved(text: "For God so loved", repeatReminderOn: true)
        synced.updatedAt = 9
        synced.tagIds = ["a", "b", "s"]
        synced.level = .four
        synced.repeatEveryDays = 30
        let changed = try changed(synced, opened: opened, tagIds: ["b", "c"], level: .three, every: nil)

        XCTAssertEqual("For God so loved", changed.text)
        XCTAssertEqual(.four, changed.level)
        XCTAssertEqual(30, changed.repeatEveryDays)
        XCTAssertEqual(["b", "s", "c"], changed.tagIds)
    }

    func testWhatTheEditorChangedWinsOverWhatASyncBrought() throws {
        let opened = try saved()
        var synced = try saved(text: "For God so loved", repeatReminderOn: true)
        synced.repeatEveryDays = 30
        let changed = try changed(synced, opened: opened, text: "For God so loved the world, that", level: .two, every: 14)

        XCTAssertEqual("For God so loved the world, that", changed.text)
        XCTAssertEqual(.two, changed.level)
        XCTAssertEqual(14, changed.repeatEveryDays)
    }
}
