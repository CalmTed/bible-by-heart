import Core
import Foundation
import XCTest

final class SuggestionsTest: XCTestCase {
    private static let num = 3
    private static let ps = 18
    private static let prov = 19
    private static let lam = 24
    private static let john = 42

    private func shipped() throws -> Suggestions { try ShippedSuggestions.dataset() }

    private func shipped(_ id: String) throws -> SuggestedPassage {
        try XCTUnwrap(try shipped().passages.first { $0.id == id }, id)
    }

    func testTheIPhoneAppShipsTheSameDatasetAsAndroid() throws {
        XCTAssertEqual(
            try Data(contentsOf: ShippedSuggestions.androidFile),
            try Data(contentsOf: ShippedSuggestions.iosFile),
            "run scripts/bundleSuggestionTexts.mjs"
        )
    }

    func testTheShippedDatasetReads() throws {
        XCTAssertGreaterThanOrEqual(try shipped().passages.count, 100)
    }

    func testAPassageNumberedAlikeEverywhereHasOneAddressInEveryTranslation() throws {
        let john = try addr(Self.john, 3, 16)
        for id in ["esv", "ukr-turk", "ukr-ogi", "ukr-hom", "ukr-kul", "rus-syn", "a translation someone named"] {
            XCTAssertEqual(john, try shipped("john-3-16").addressIn(id), id)
        }
    }

    func testAPsalmIsAddressedInTheNumberingOfEachTranslation() throws {
        let psalm = try shipped("psalm-23")
        XCTAssertEqual(try addr(Self.ps, 23, 1, 23, 6), psalm.addressIn("esv"))
        XCTAssertEqual(try addr(Self.ps, 22, 1, 22, 6), psalm.addressIn("ukr-turk"))
        XCTAssertEqual(try addr(Self.ps, 22, 1, 22, 6), psalm.addressIn("rus-syn"))
        XCTAssertEqual(try addr(Self.ps, 23, 1, 23, 6), psalm.addressIn("ukr-ogi"))
    }

    func testAPsalmWhoseTitleIsAVerseOfItsOwnStartsAfterIt() throws {
        let psalm = try shipped("psalm-51-10")
        XCTAssertEqual(try addr(Self.ps, 51, 12), psalm.addressIn("ukr-ogi"))
        XCTAssertEqual(try addr(Self.ps, 51, 12), psalm.addressIn("ukr-hom"))
        XCTAssertEqual(try addr(Self.ps, 51, 10), psalm.addressIn("ukr-kul"))
    }

    func testAVerseNumberedDifferentlyInOneTranslationKeepsItsNumberInTheOthers() throws {
        let proverb = try shipped("proverbs-13-20")
        XCTAssertEqual(try addr(Self.prov, 13, 20), proverb.addressIn("esv"))
        XCTAssertEqual(try addr(Self.prov, 13, 20), proverb.addressIn("ukr-turk"))
        XCTAssertEqual(try addr(Self.prov, 13, 21), proverb.addressIn("rus-syn"))
        XCTAssertEqual(try addr(Self.num, 23, 20), try shipped("numbers-23-19").addressIn("ukr-kul"))
        XCTAssertEqual(try addr(Self.num, 23, 19), try shipped("numbers-23-19").addressIn("ukr-ogi"))
    }

    func testAPassageATranslationLacksHasNoAddressThere() throws {
        let lamentations = try shipped("lamentations-3-22-23")
        XCTAssertNil(lamentations.addressIn("ukr-turk"))
        XCTAssertEqual(try addr(Self.lam, 3, 22, 3, 23), lamentations.addressIn("rus-syn"))
    }

    func testAPsalmWhoseFirstVerseTheHomenkoTextLacksIsNotOfferedInIt() throws {
        XCTAssertNil(try shipped("psalm-23").addressIn("ukr-hom"))
        XCTAssertEqual(try addr(Self.ps, 23, 1, 23, 6), try shipped("psalm-23").addressIn("ukr-ogi"))
    }

    func testEveryShippedTranslationIsOfferedPassagesInItsLanguage() throws {
        for translation in ShippedTranslations.all {
            let offered = try shipped().popular(translation.language).filter { $0.addressIn(translation.id) != nil }.count
            XCTAssertGreaterThanOrEqual(offered, 100, "\(translation.id) is offered \(offered) passages")
        }
    }

    func testEveryShippedPassageIsSuggestedInSomeLanguageAndLearnedWithAnother() throws {
        let set = try shipped()
        let suggested = Set(BookNameLanguage.allCases.flatMap { set.popular($0) })
        for passage in set.passages {
            XCTAssertTrue(suggested.contains(passage), "\(passage.id) is suggested nowhere")
            XCTAssertFalse(set.learnedWith(passage).isEmpty, "\(passage.id) is learned with nothing")
        }
    }

    func testEveryThemeHasPassages() throws {
        XCTAssertEqual(Set(try shipped().themes), Set(try shipped().passages.map(\.theme)))
    }

    func testEveryThemeFillsItsHeadingInEveryLanguage() throws {
        // A topic's heading shows its three most learned passages.
        for language in BookNameLanguage.allCases {
            let counts = Dictionary(grouping: try shipped().popular(language), by: \.theme).mapValues(\.count)
            for theme in try shipped().themes {
                XCTAssertGreaterThanOrEqual(counts[theme] ?? 0, 3, "\(theme) in \(language)")
            }
        }
    }

    func testOnlyPsalmsBothWholeAndAsTheirMainVerseShareVerses() throws {
        let passages = try shipped().passages
        var shared = Set<Set<String>>()
        for (i, one) in passages.enumerated() {
            for other in passages.dropFirst(i + 1) {
                let a = try XCTUnwrap(one.addressIn("eng-kjv"))
                let b = try XCTUnwrap(other.addressIn("eng-kjv"))
                if a.sharesVerse(with: b) { shared.insert([one.id, other.id]) }
            }
        }
        let meant: Set<Set<String>> = [
            ["psalm-15", "psalm-15-5"], ["psalm-19", "psalm-19-14"], ["psalm-37", "psalm-37-4-5"],
            ["psalm-139", "psalm-139-14"], ["psalm-139", "psalm-139-23-24"],
        ]
        XCTAssertEqual(meant, shared)
    }

    func testEveryLanguageHasSuggestions() throws {
        for language in BookNameLanguage.allCases {
            XCTAssertFalse(try shipped().popular(language).isEmpty, "\(language) has none")
        }
    }

    func testPopularityFollowsTheLanguage() throws {
        XCTAssertEqual("john-3-16", try shipped().popular(.english).first?.id)
        XCTAssertEqual("psalm-23", try shipped().popular(.ukrainian).first?.id)
    }

    func testALinkWorksBothWaysAndKeepsItsOrder() throws {
        let read = try Suggestions.read(
            dataset(
                passage("a", with: "[\"b\", \"c\"]"),
                passage("b"),
                passage("c", with: "[\"a\"]")
            ))
        let (a, b, c) = (read.passages[0], read.passages[1], read.passages[2])
        XCTAssertEqual([b, c], read.learnedWith(a))
        XCTAssertEqual([a], read.learnedWith(b))
        XCTAssertEqual([a], read.learnedWith(c))
    }

    func testANullOverrideLeavesThatNumberingWithoutTheOthersKeepTheDefault() throws {
        let read = try Suggestions.read(dataset(passage("a", extra: "\"in\": {\"ukr-turk\": null, \"rus-syn\": \"John 3:17\"}")))
        let a = try XCTUnwrap(read.passages.first)
        XCTAssertEqual(try addr(Self.john, 3, 16), a.addressIn("esv"))
        XCTAssertNil(a.addressIn("ukr-turk"))
        XCTAssertEqual(try addr(Self.john, 3, 17), a.addressIn("rus-syn"))
    }

    func testARangeAcrossChaptersReads() throws {
        let read = try Suggestions.read(dataset(passage("a", address: "John 3:16-4:2")))
        XCTAssertEqual(try addr(Self.john, 3, 16, 4, 2), read.passages.first?.addressIn("esv"))
    }

    func testADefectInTheDatasetIsRefused() {
        let defects = [
            dataset(passage("a", theme: "jokes")),
            dataset(passage("a", address: "Jonh 3:16")),
            dataset(passage("a", address: "John 3:99")),
            dataset(passage("a", address: "John 3:16-40")),
            dataset(passage("a", address: "John 3:16-14")),
            dataset(passage("a", address: "Psalm 151:1")),
            dataset(passage("a", extra: "\"in\": {\"ukr-xyz\": \"John 3:16\"}")),
            dataset(passage("a", address: "Psalm 46:1", extra: "\"in\": {\"ukr-ogi\": \"Psalm 46:13\"}")),
            dataset(passage("a"), passage("a")),
            dataset(passage("a", with: "[\"b\"]")),
            dataset(passage("a", with: "[\"a\"]")),
            dataset(passage("a"), popular: "{\"en\": [\"a\", \"a\"]}"),
            dataset(passage("a"), popular: "{\"en\": [\"b\"]}"),
            dataset(passage("a"), popular: "{\"de\": [\"a\"]}"),
        ]
        for text in defects {
            XCTAssertThrowsError(try Suggestions.read(text), text) { XCTAssertTrue($0 is StoredDataError, "\(text): \($0)") }
        }
    }

    private func passage(
        _ id: String,
        theme: String = "sharing",
        address: String = "John 3:16",
        with: String = "[]",
        extra: String? = nil
    ) -> String {
        "{\"id\": \"\(id)\", \"theme\": \"\(theme)\", \"address\": \"\(address)\", \"with\": \(with)\(extra.map { ", \($0)" } ?? "")}"
    }

    private func dataset(_ passages: String..., popular: String = "{\"en\": []}") -> String {
        "{\"topics\": [{\"code\": \"sharing\", \"en\": \"Faith\", \"uk\": \"Віра\"}], \"passages\": [\(passages.joined(separator: ", "))], \"popular\": \(popular)}"
    }
}
