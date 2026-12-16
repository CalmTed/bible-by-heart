import Core
import XCTest

final class PassagePickerTest: XCTestCase {
    private func shipped() throws -> Suggestions { try ShippedSuggestions.dataset() }

    private func translation(_ id: String) throws -> ShippedTranslation { try XCTUnwrap(ShippedTranslations.of(id), id) }
    private func turk() throws -> ShippedTranslation { try translation(ShippedTranslations.turkoniak) }
    private func syn() throws -> ShippedTranslation { try translation(ShippedTranslations.synodal) }
    private func esvTranslation() throws -> ShippedTranslation { try translation(TranslationText.esv) }

    private func ids(_ picker: PassagePicker) -> [String] { picker.shown.map(\.id) }

    private func ordered(_ translation: ShippedTranslation, after chosen: [SuggestedPassage] = []) throws -> [SuggestedPassage] {
        SuggestionOrder(try shipped(), translation.language, translation.id).after(chosen)
    }

    private func sharesVerses(_ passage: SuggestedPassage, _ other: SuggestedPassage) throws -> Bool {
        let id = try turk().id
        guard let address = passage.addressIn(id), let otherAddress = other.addressIn(id) else { return false }
        return address.sharesVerse(with: otherAddress)
    }

    private func makePicker(
        _ translation: ShippedTranslation,
        shownIds: [String] = [],
        chosenIds: [String] = [],
        openedCodes: [String] = [],
        held: [PassagePicker.Held] = []
    ) throws -> PassagePicker {
        PassagePicker(try shipped(), translation, shownIds: shownIds, chosenIds: chosenIds, openedCodes: openedCodes, held: held)
    }

    private func showAll(_ picker: PassagePicker) {
        while picker.hasMore { XCTAssertFalse(picker.showMore().isEmpty) }
    }

    func testItOpensWithTheMostPopularPassagesOfTheTranslationsLanguage() throws {
        let picker = try makePicker(try turk())
        XCTAssertEqual(Array(try ordered(try turk()).prefix(PassagePicker.batch)), picker.shown)
        XCTAssertTrue(picker.chosen.isEmpty)
        XCTAssertTrue(picker.hasMore)
    }

    func testATapChoosesAndASecondTapLetsGo() throws {
        let picker = try makePicker(try turk())
        let passage = picker.shown[2]
        XCTAssertTrue(picker.toggle(passage))
        XCTAssertEqual([passage], picker.chosen)
        XCTAssertFalse(picker.toggle(passage))
        XCTAssertTrue(picker.chosen.isEmpty)
    }

    func testChoosingNeverMovesThePassagesInSight() throws {
        let picker = try makePicker(try turk())
        let before = ids(picker)
        picker.toggle(picker.shown[5])
        picker.toggle(picker.shown[1])
        XCTAssertEqual(before, ids(picker))
    }

    func testMorePassagesFollowTheChoicesMade() throws {
        let untouched = try makePicker(try turk())
        let chooser = try makePicker(try turk())
        let choice = try XCTUnwrap(chooser.shown.last)
        chooser.toggle(choice)
        let kept = chooser.shown.count
        let expected = Array(
            try ordered(try turk(), after: [choice])
                .filter { try !untouched.shown.contains($0) && !sharesVerses($0, choice) }
                .prefix(PassagePicker.batch))
        let added = chooser.showMore()
        XCTAssertEqual(expected, added)
        XCTAssertNotEqual(untouched.showMore(), added)
        XCTAssertEqual(kept + added.count, chooser.shown.count)
        XCTAssertEqual(chooser.shown.count, Set(chooser.shown.map(\.id)).count)
    }

    func testShowingMoreRunsOutWhenEveryPassageIsInSight() throws {
        let picker = try makePicker(try turk())
        showAll(picker)
        XCTAssertTrue(picker.showMore().isEmpty)
        XCTAssertEqual(try ordered(try turk()).count, picker.shown.count)
    }

    func testAPassageOutOfTheRecommendationsIsChosenWithoutMovingThem() throws {
        let picker = try makePicker(try turk())
        let before = ids(picker)
        let elsewhere = try XCTUnwrap(picker.inBibleOrder.first { !picker.shown.contains($0) })
        XCTAssertTrue(picker.toggle(elsewhere))
        XCTAssertEqual([elsewhere], picker.chosen)
        XCTAssertEqual(before, ids(picker))
        XCTAssertFalse(picker.toggle(elsewhere))
    }

    func testAPassageTheTranslationLacksCannotBeChosen() throws {
        let picker = try makePicker(try turk())
        let lacking = try XCTUnwrap(try makePicker(try syn()).inBibleOrder.first { $0.id == "lamentations-3-22-23" })
        XCTAssertFalse(picker.toggle(lacking))
        XCTAssertTrue(picker.chosen.isEmpty)
    }

    func testAPassageChosenElsewhereNeverComesIntoTheRecommendations() throws {
        let picker = try makePicker(try turk())
        let elsewhere = try XCTUnwrap(try ordered(try turk()).last)
        picker.toggle(elsewhere)
        showAll(picker)
        XCTAssertFalse(picker.shown.contains(elsewhere))
        XCTAssertEqual(picker.inBibleOrder.count - 1, picker.shown.count)
    }

    func testTopicsHoldEveryPassageOnceInTheTopicsOrderMostLearnedFirst() throws {
        let picker = try makePicker(try turk())
        let popular = try ordered(try turk())
        let themes = picker.topics.map(\.theme)
        XCTAssertEqual(SuggestionTheme.allCases.filter { themes.contains($0) }, themes)
        for topic in picker.topics {
            XCTAssertFalse(topic.passages.isEmpty)
            XCTAssertTrue(topic.passages.allSatisfy { $0.theme == topic.theme })
            XCTAssertEqual(popular.filter { $0.theme == topic.theme }, topic.passages)
        }
        XCTAssertEqual(Set(popular), Set(picker.topics.flatMap(\.passages)))
        XCTAssertEqual(popular.count, picker.topics.map(\.passages.count).reduce(0, +))
    }

    func testTopicsDoNotChangeWithTheChoices() throws {
        let picker = try makePicker(try turk())
        let before = picker.topics
        picker.toggle(picker.shown[3])
        picker.showMore()
        XCTAssertEqual(before, picker.topics)
    }

    func testBibleOrderFollowsTheAddressesInTheTranslation() throws {
        let synodal = try syn()
        let picker = try makePicker(synodal)
        let addresses = try picker.inBibleOrder.map { try XCTUnwrap($0.addressIn(synodal.id)) }
        XCTAssertEqual(addresses.sorted(), addresses)
        XCTAssertEqual(try ordered(synodal).count, addresses.count)
    }

    func testAnotherTranslationLaysOutTopicsAndBibleOrderAgain() throws {
        let picker = try makePicker(try syn())
        picker.switchTo(try turk())
        XCTAssertEqual(try makePicker(try turk()).inBibleOrder, picker.inBibleOrder)
        XCTAssertEqual(try makePicker(try turk()).topics, picker.topics)
    }

    func testAnotherTranslationKeepsTheChoicesOnTopAndFollowsItsOwnLanguage() throws {
        let esv = try esvTranslation()
        let picker = try makePicker(try turk())
        picker.showMore()
        let first = picker.shown[9]
        let second = picker.shown[3]
        picker.toggle(first)
        picker.toggle(second)
        picker.switchTo(esv)
        XCTAssertEqual(esv, picker.translation)
        XCTAssertEqual([first.id, second.id], picker.chosen.map(\.id))
        XCTAssertEqual([first.id, second.id], Array(ids(picker).prefix(2)))
        let next = try ordered(esv, after: picker.chosen)
        XCTAssertEqual(Array(next.prefix(2 * PassagePicker.batch - 2)), Array(picker.shown.dropFirst(2)))
    }

    func testAChoiceTheNextTranslationLacksIsLetGo() throws {
        let synodalPicker = try makePicker(try syn(), shownIds: ["lamentations-3-22-23"], chosenIds: ["lamentations-3-22-23"])
        XCTAssertEqual(["lamentations-3-22-23"], synodalPicker.chosen.map(\.id))
        synodalPicker.switchTo(try turk())
        XCTAssertTrue(synodalPicker.chosen.isEmpty)
        XCTAssertFalse(ids(synodalPicker).contains("lamentations-3-22-23"))
    }

    func testAPickerBuiltAgainIsAsItWasLeft() throws {
        let picker = try makePicker(try turk())
        picker.showMore()
        picker.toggle(picker.shown[12])
        picker.toggle(picker.shown[0])
        let again = try makePicker(try turk(), shownIds: ids(picker), chosenIds: picker.chosen.map(\.id))
        XCTAssertEqual(picker.shown, again.shown)
        XCTAssertEqual(picker.chosen, again.chosen)
    }

    func testATopicShowsItsMostLearnedPassagesUntilItIsOpened() throws {
        let picker = try makePicker(try turk())
        let topic = try XCTUnwrap(picker.topics.first { $0.passages.count > PassagePicker.topicPassages })
        XCTAssertEqual(Array(topic.passages.prefix(PassagePicker.topicPassages)), picker.inSight(topic))
        XCTAssertTrue(picker.canOpen(topic))
        XCTAssertEqual(Array(topic.passages.dropFirst(PassagePicker.topicPassages)), picker.open(topic))
        XCTAssertEqual(topic.passages, picker.inSight(topic))
        XCTAssertFalse(picker.canOpen(topic))
        XCTAssertTrue(picker.open(topic).isEmpty)
        let other = try XCTUnwrap(picker.topics.first { $0 != topic && $0.passages.count > PassagePicker.topicPassages })
        XCTAssertEqual(Array(other.passages.prefix(PassagePicker.topicPassages)), picker.inSight(other))
    }

    func testATopicOfFewPassagesHasNothingToOpen() throws {
        let picker = try makePicker(try turk())
        let topic = try XCTUnwrap(picker.topics.first)
        let small = PassagePicker.Topic(topic.theme, Array(topic.passages.prefix(PassagePicker.topicPassages)))
        XCTAssertFalse(picker.canOpen(small))
        XCTAssertTrue(picker.open(small).isEmpty)
        XCTAssertFalse(picker.opened.contains(small.theme))
    }

    func testAnOpenedTopicStaysOpenInAnotherTranslationAndWhenBuiltAgain() throws {
        let esv = try esvTranslation()
        let picker = try makePicker(try turk())
        let theme = try XCTUnwrap(picker.topics.first { $0.passages.count > PassagePicker.topicPassages }).theme
        picker.open(try XCTUnwrap(picker.topics.first { $0.theme == theme }))
        picker.switchTo(esv)
        let inEsv = try XCTUnwrap(picker.topics.first { $0.theme == theme })
        XCTAssertEqual(inEsv.passages, picker.inSight(inEsv))
        let again = try makePicker(esv, openedCodes: picker.opened.map(\.code) + ["gone"])
        XCTAssertEqual([theme], again.opened)
        XCTAssertEqual(inEsv.passages, again.inSight(try XCTUnwrap(again.topics.first { $0.theme == theme })))
    }

    func testAPickerBuiltAgainDropsWhatItCannotOfferAndKeepsChoicesOutOfSight() throws {
        let inSight = ids(try makePicker(try turk()))
        let outOfSight = try XCTUnwrap(try ordered(try turk()).last).id
        let again = try makePicker(try turk(), shownIds: inSight + ["gone"], chosenIds: ["gone", outOfSight, inSight[1]])
        XCTAssertEqual(inSight, ids(again))
        XCTAssertEqual([outOfSight, inSight[1]], again.chosen.map(\.id))
    }

    /// A popular passage both Турконяк and the ESV have, and where it is saved in `translationId`.
    private func savedIn(_ translationId: String) throws -> (SuggestedPassage, PassagePicker.Held) {
        let esvId = try esvTranslation().id
        let passage = try XCTUnwrap(try makePicker(try turk()).shown.first { $0.addressIn(esvId) != nil })
        let address = try XCTUnwrap(passage.addressIn(translationId))
        return (passage, PassagePicker.Held(translationId, address))
    }

    func testAPassageSavedInTheTranslationIsLeftOutOfEveryViewAndCannotBeChosen() throws {
        let (passage, held) = try savedIn(try turk().id)
        let picker = try makePicker(try turk(), chosenIds: [passage.id], held: [held])
        XCTAssertFalse(picker.shown.contains(passage))
        XCTAssertFalse(picker.inBibleOrder.contains(passage))
        XCTAssertFalse(picker.topics.contains { $0.passages.contains(passage) })
        XCTAssertTrue(picker.chosen.isEmpty)
        XCTAssertFalse(picker.toggle(passage))
    }

    func testAPassageSavedInAnotherTranslationIsOfferedAndTheRecommendationsFollowIt() throws {
        let (passage, held) = try savedIn(try esvTranslation().id)
        let picker = try makePicker(try turk(), held: [held])
        XCTAssertTrue(picker.inBibleOrder.contains(passage))
        let following = try ordered(try turk(), after: [passage])
        XCTAssertEqual(Array(following.prefix(PassagePicker.batch)), picker.shown)
        XCTAssertNotEqual(try makePicker(try turk()).shown, picker.shown)
        showAll(picker)
        XCTAssertFalse(picker.shown.contains(passage))
    }

    func testSwitchingToTheTranslationAPassageIsSavedInLeavesItOut() throws {
        let (passage, held) = try savedIn(try turk().id)
        let picker = try makePicker(try esvTranslation(), held: [held])
        XCTAssertTrue(picker.inBibleOrder.contains(passage))
        picker.switchTo(try turk())
        XCTAssertFalse(picker.inBibleOrder.contains(passage))
        XCTAssertFalse(picker.shown.contains(passage))
    }

    func testOwnTextNeitherLeavesOutNorLiftsAnything() throws {
        let (passage, held) = try savedIn(try turk().id)
        let picker = try makePicker(try turk(), held: [PassagePicker.Held(nil, held.address)])
        XCTAssertTrue(picker.inBibleOrder.contains(passage))
        XCTAssertEqual(try makePicker(try turk()).shown, picker.shown)
    }

    func testAChosenPassageTakesOutTheSuggestionsSharingItsVersesUntilItIsUnchosen() throws {
        let picker = try makePicker(try turk())
        let range = try XCTUnwrap(picker.inBibleOrder.first { $0.id == "psalm-139" })
        let verse = try XCTUnwrap(picker.inBibleOrder.first { $0.id == "psalm-139-14" })
        XCTAssertTrue(picker.toggle(range))
        XCTAssertFalse(picker.inBibleOrder.contains(verse))
        XCTAssertFalse(picker.topics.flatMap(\.passages).contains(verse))
        XCTAssertFalse(picker.shown.contains(verse))
        XCTAssertFalse(picker.toggle(verse))
        XCTAssertFalse(picker.toggle(range))
        XCTAssertTrue(picker.inBibleOrder.contains(verse))
    }

    func testASavedPassageTakesOutTheSuggestionsSharingItsVerses() throws {
        let turkoniak = try turk()
        let range = try XCTUnwrap(try shipped().passages.first { $0.id == "psalm-139" })
        let verse = try XCTUnwrap(try shipped().passages.first { $0.id == "psalm-139-14" })
        let held = PassagePicker.Held(turkoniak.id, try XCTUnwrap(range.addressIn(turkoniak.id)))
        let picker = try makePicker(turkoniak, held: [held])
        XCTAssertFalse(picker.inBibleOrder.contains(verse))
        XCTAssertFalse(picker.topics.flatMap(\.passages).contains(verse))
        XCTAssertFalse(picker.shown.contains(verse))
    }
}
