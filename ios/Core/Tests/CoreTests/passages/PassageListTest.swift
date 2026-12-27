import Core
import XCTest

final class PassageListTest: XCTestCase {
    private func john316() throws -> Address { try addr(42, 3, 16) }
    private func genesis11() throws -> Address { try addr(0, 1, 1) }
    private func psalm23() throws -> Address { try addr(18, 23, 1, 23, 6) }
    private func romans828() throws -> Address { try addr(44, 8, 28) }

    private func passage(
        _ id: String,
        _ address: Address,
        _ translationId: String? = ShippedTranslations.kjv,
        text: String? = nil,
        tagIds: [String] = [],
        collapsed: Bool = false,
        level: PassageLevel = .one,
        maxLevel: PassageLevel? = nil,
        createdAt: Int64 = 1
    ) throws -> Passage {
        try Passage(
            id: id, updatedAt: 1, createdAt: createdAt, translationId: translationId, address: address,
            text: text ?? "text of \(id)", tagIds: tagIds, level: level, maxLevel: maxLevel ?? level, collapsed: collapsed
        )
    }

    private let gospel = Tag(id: "t1", updatedAt: 1, name: "Gospel")
    private let comfort = Tag(id: "t2", updatedAt: 1, name: "Comfort")
    private let archive = Tag(id: "a", updatedAt: 1, name: Tag.archivedName)

    private struct Kept: Hashable {
        let translationId: String
        let address: Address
    }

    private func items(
        _ passages: [Passage],
        tags: [Tag]? = nil,
        interfaceLanguage: BookNameLanguage = .english,
        kept: [Kept: String] = [:],
        trained: [String: Int64] = [:]
    ) -> [ListedPassage] {
        PassageList.items(
            passages, tags: tags ?? [gospel, comfort], interfaceLanguage: interfaceLanguage,
            keptText: { kept[Kept(translationId: $0, address: $1)] },
            trained: { id in trained[id].map { LastTrained(at: $0, day: LocalDate(epochDay: 0)) } }
        )
    }

    /// Four passages that differ in every order, listed in no particular one.
    private func mixed() throws -> [ListedPassage] {
        items(
            [
                try passage("r", try romans828(), level: .two, maxLevel: .four, createdAt: 30),
                try passage("g", try genesis11(), level: .five, createdAt: 10),
                try passage("j", try john316(), level: .three, createdAt: 40),
                try passage("p", try psalm23(), level: .one, maxLevel: .two, createdAt: 20),
            ],
            trained: ["r": 300, "g": 100, "j": 200]
        )
    }

    private func sortedIds(_ order: PassageOrder, _ listed: [ListedPassage]? = nil) throws -> [String] {
        PassageList.sorted(shuffled(try listed ?? mixed(), seed: Int64(order.code.count)), order).map(\.id)
    }

    /// `items` in an order picked by `seed`, as a Fisher-Yates shuffle.
    private func shuffled(_ items: [ListedPassage], seed: Int64) -> [ListedPassage] {
        let random = SeededRandom(seed: seed)
        var mixed = items
        for index in stride(from: mixed.count - 1, to: 0, by: -1) {
            mixed.swapAt(index, random.nextInt(until: index + 1))
        }
        return mixed
    }

    func testPassagesAreListedFromTheStartOfTheBibleToItsEnd() throws {
        let listed = items([try passage("g", try genesis11()), try passage("j", try john316()), try passage("p", try psalm23())])
        XCTAssertEqual(["g", "p", "j"], listed.map(\.id))
    }

    func testTheAddressOrderRunsFromGenesisToRevelation() throws {
        XCTAssertEqual(["g", "p", "j", "r"], try sortedIds(.address))
    }

    func testTheLevelOrdersPutTheHighestFirst() throws {
        XCTAssertEqual(["g", "j", "r", "p"], try sortedIds(.level))
        XCTAssertEqual(["g", "r", "j", "p"], try sortedIds(.maxLevel))
    }

    func testTheNewestOrderPutsTheLatestAddedFirst() throws {
        XCTAssertEqual(["j", "r", "p", "g"], try sortedIds(.recentlyCreated))
    }

    func testTheUntrainedOrderPutsNeverTrainedFirstThenTheLongestAgo() throws {
        XCTAssertEqual(["p", "g", "j", "r"], try sortedIds(.oldestTrained))
    }

    func testPassagesEqualInTheOrderKeepTheOrderOfTheirAddresses() throws {
        let listed = items([try passage("g", try genesis11()), try passage("r", try romans828()), try passage("j", try john316())])
        for order in PassageOrder.allCases {
            XCTAssertEqual(["g", "j", "r"], try sortedIds(order, listed), order.code)
        }
    }

    func testTheListCarriesTheLevelsTheCreationAndTheLastTraining() throws {
        let mixed = try self.mixed()
        let r = try XCTUnwrap(mixed.first { $0.id == "r" })
        XCTAssertEqual(.two, r.level)
        XCTAssertEqual(.four, r.maxLevel)
        XCTAssertEqual(30, r.createdAt)
        XCTAssertEqual(300, r.trained?.at)
        XCTAssertNil(try XCTUnwrap(mixed.first { $0.id == "p" }).trained)
    }

    func testTheBookIsNamedInTheLanguageOfThePassagesTranslation() throws {
        let john316 = try self.john316()
        let listed = Dictionary(
            uniqueKeysWithValues: items(
                [
                    try passage("uk", john316, ShippedTranslations.turkoniak),
                    try passage("en", john316, ShippedTranslations.kjv),
                    try passage("syn", john316, ShippedTranslations.synodal),
                    try passage("none", john316, nil, text: "typed"),
                ],
                interfaceLanguage: .ukrainian
            ).map { ($0.id, $0.title) }
        )
        XCTAssertEqual(john316.format(.ukrainian), listed["uk"])
        XCTAssertEqual(john316.format(.ukrainian), listed["none"])
        XCTAssertEqual(john316.format(.english), listed["en"])
        XCTAssertEqual(john316.format(.russian), listed["syn"])
    }

    func testAPassageWithoutTextOfItsOwnShowsTheTextKeptForItsAddress() throws {
        let listed = Dictionary(
            uniqueKeysWithValues: items(
                [try passage("esv", try john316(), TranslationText.esv, text: ""), try passage("bare", try genesis11(), text: "")],
                kept: [Kept(translationId: TranslationText.esv, address: try john316()): "For God so loved the world"]
            ).map { ($0.id, $0.text) }
        )
        XCTAssertEqual("For God so loved the world", listed["esv"])
        XCTAssertEqual("", listed["bare"])
    }

    func testTagsAreNamedAndOnesNoLongerKnownAreLeftOut() throws {
        let listed = items([try passage("j", try john316(), tagIds: ["t2", "gone", "t1"])])
        XCTAssertEqual(["Comfort", "Gospel"], listed.first?.tagNames)
    }

    func testTheWholeTextChoiceIsCarriedOver() throws {
        let listed = items([try passage("a", try john316(), collapsed: true), try passage("b", try genesis11())])
        XCTAssertEqual([false, true], listed.map(\.wholeText))
    }

    func testAnEmptySearchFindsEveryPassageInOrder() throws {
        let listed = items([try passage("g", try genesis11()), try passage("j", try john316())])
        XCTAssertEqual(listed, PassageList.search(listed, ""))
    }

    func testASearchFindsByAddressInEitherLanguageByTextAndByTagInAnyCase() throws {
        let listed = items(
            [
                try passage("j", try john316(), ShippedTranslations.turkoniak, text: "Бо так Бог полюбив світ"),
                try passage("g", try genesis11(), text: "In the beginning", tagIds: ["t1"]),
                try passage("p", try psalm23(), text: "The Lord is my shepherd"),
            ],
            interfaceLanguage: .english
        )
        func found(_ query: String) -> [String] { PassageList.search(listed, query).map(\.id) }
        XCTAssertEqual(["j"], found("John 3"))
        XCTAssertEqual(["j"], found(try john316().format(.ukrainian).uppercased()))
        XCTAssertEqual(["j"], found("бог"))
        XCTAssertEqual(["p"], found("SHEPHERD"))
        XCTAssertEqual(["g"], found("gosp"))
        XCTAssertEqual([], found("nowhere"))
    }

    func testASearchDoesNotFindATagAcrossTwoTagNames() throws {
        let listed = items([try passage("g", try genesis11(), text: "", tagIds: ["t1", "t2"])])
        XCTAssertEqual([], PassageList.search(listed, "gospelcomfort"))
    }

    /// One passage for each thing a filter hides by, and one it never hides.
    private func filterable() throws -> [ListedPassage] {
        items(
            [
                try passage("archived", try genesis11(), tagIds: ["a"]),
                try passage("gospel", try john316(), tagIds: ["t1"]),
                try passage("bare", try psalm23()),
                try passage("five", try romans828(), tagIds: ["t2"], level: .five),
                try passage("esv", try addr(39, 5, 3), TranslationText.esv, text: "", tagIds: ["t2"], maxLevel: .three),
            ],
            tags: [gospel, comfort, archive]
        )
    }

    private func shownIds(_ filter: PassageFilter, _ query: String = "") throws -> [String] {
        PassageList.show(try filterable(), filter, query).shown.map(\.id)
    }

    func testArchivedPassagesAreHiddenUntilShown() throws {
        let shown = PassageList.show(try filterable(), PassageFilter(), "")
        XCTAssertEqual(["bare", "esv", "gospel", "five"], shown.shown.map(\.id))
        XCTAssertEqual(1, shown.hidden)
        XCTAssertEqual([.archived], shown.reasons)
        XCTAssertEqual(5, PassageList.show(try filterable(), PassageFilter(hideArchived: false), "").shown.count)
    }

    func testTheArchiveIsNotATagNorDoesItMakeAPassageUntagged() throws {
        let archived = try XCTUnwrap(try filterable().first { $0.id == "archived" })
        XCTAssertTrue(archived.archived)
        XCTAssertEqual([], archived.tagIds)
        XCTAssertEqual([.archived], PassageList.reasons(archived, PassageFilter(hideUntagged: true)))
    }

    func testEachKindOfFilterHidesOnlyWhatItNames() throws {
        func open(_ change: (inout PassageFilter) throws -> Void) rethrows -> PassageFilter {
            var filter = PassageFilter(hideArchived: false)
            try change(&filter)
            return filter
        }
        XCTAssertEqual(["archived", "esv", "gospel", "five"], try shownIds(open { $0.hideUntagged = true }))
        XCTAssertEqual(["archived", "bare", "gospel"], try shownIds(open { $0.hiddenTagIds = ["t2"] }))
        XCTAssertEqual(["archived", "bare", "esv", "gospel"], try shownIds(try open { $0.levels = try LevelRange(.one, .four) }))
        XCTAssertEqual(["five"], try shownIds(try open { $0.levels = try LevelRange(.three, .five) }))
        XCTAssertEqual(["archived", "bare", "gospel", "five"], try shownIds(open { $0.hiddenTranslationIds = [TranslationText.esv] }))
    }

    func testTheHiddenCountNamesEveryReasonThatHidOne() throws {
        let filter = PassageFilter(levels: try LevelRange(.one, .four), hiddenTranslationIds: ["unused"])
        let shown = PassageList.show(try filterable(), filter, "gosp")
        XCTAssertEqual(["gospel"], shown.shown.map(\.id))
        XCTAssertEqual(4, shown.hidden)
        XCTAssertEqual([.search, .archived, .level], shown.reasons)
    }

    func testNothingHiddenNamesNoReason() throws {
        let shown = PassageList.show(try filterable(), PassageFilter(hideArchived: false), "")
        XCTAssertEqual(0, shown.hidden)
        XCTAssertEqual([], shown.reasons)
    }

    func testTheFilterOffersWhatThePassagesHaveAndWhatItHides() throws {
        let listed =
            try filterable()
            + items(
                [try passage("syn", try genesis11(), ShippedTranslations.synodal), try passage("own", try genesis11(), nil, text: "typed")]
            )
        let unused = Tag(id: "t3", updatedAt: 1, name: "Unused")
        let hiddenGone = Tag(id: "t4", updatedAt: 1, name: "Hidden")
        let choices = PassageList.choices(
            listed, PassageFilter(hiddenTagIds: ["t4"]), tags: [gospel, comfort, archive, unused, hiddenGone])
        XCTAssertTrue(choices.archived)
        XCTAssertEqual(["Comfort", "Gospel", "Hidden"], choices.tags.map(\.name))
        XCTAssertTrue(choices.untagged)
        XCTAssertEqual(["KJV", "ESV", "Синодальний"], choices.translations.map(\.name))
    }

    func testNoTagsIsOfferedOnlyWhereItSeparatesSomething() throws {
        let untagged = items([try passage("a", try genesis11()), try passage("b", try john316())])
        XCTAssertFalse(PassageList.choices(untagged, PassageFilter(), tags: [gospel]).untagged)
        XCTAssertTrue(PassageList.choices(untagged, PassageFilter(hideUntagged: true), tags: [gospel]).untagged)
        let allTagged = items([try passage("a", try genesis11(), tagIds: ["t1"])])
        XCTAssertFalse(PassageList.choices(allTagged, PassageFilter(), tags: [gospel]).untagged)
        XCTAssertFalse(PassageList.choices(allTagged, PassageFilter(), tags: [gospel]).archived)
    }

    func testTheSwipeTagIsTheChosenLiveTagAndNeverAnArchiveTag() {
        let gone = Tag(id: "g", updatedAt: 1, deleted: true, name: "Gone")
        let tags = [gospel, archive, gone]
        XCTAssertEqual(gospel, PassageList.swipeTag(tags, "t1"))
        XCTAssertNil(PassageList.swipeTag(tags, "a"))
        XCTAssertNil(PassageList.swipeTag(tags, "g"))
        XCTAssertNil(PassageList.swipeTag(tags, "missing"))
        XCTAssertNil(PassageList.swipeTag(tags, nil))
    }

    func testASwipeChangeShowsAtOnceWithTheTagAndItsNameOnOrOff() throws {
        let item = try XCTUnwrap(items([try passage("j", try john316(), tagIds: ["t2"])]).first)
        let tagged = PassageList.changed(item, .tagged(tagId: "t1", on: true), gospel)
        XCTAssertEqual(["t2", "t1"], tagged.tagIds)
        XCTAssertEqual(["Comfort", "Gospel"], tagged.tagNames)
        XCTAssertEqual(tagged, PassageList.changed(tagged, .tagged(tagId: "t1", on: true), gospel))

        let untagged = PassageList.changed(tagged, .tagged(tagId: "t1", on: false), gospel)
        XCTAssertEqual(["t2"], untagged.tagIds)
        XCTAssertEqual(["Comfort"], untagged.tagNames)
    }

    func testArchivingShowsAtOnceAndASearchForTheArchiveFindsIt() throws {
        let item = try XCTUnwrap(items([try passage("j", try john316())]).first)
        let archived = PassageList.changed(item, .archived(on: true), nil)
        XCTAssertTrue(archived.archived)
        XCTAssertEqual(["j"], PassageList.search([archived], Tag.archivedName).map(\.id))
        XCTAssertEqual(1, PassageList.show([archived], PassageFilter(), "").hidden)

        let back = PassageList.changed(archived, .archived(on: false), nil)
        XCTAssertFalse(back.archived)
        XCTAssertEqual([], back.tagNames)
    }
}
