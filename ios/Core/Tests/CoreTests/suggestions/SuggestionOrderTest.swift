import Core
import XCTest

final class SuggestionOrderTest: XCTestCase {
    private func shipped() throws -> Suggestions { try ShippedSuggestions.dataset() }

    func testBeforeAnyChoiceTheOrderIsThePopularityInTheLanguage() throws {
        let order = SuggestionOrder(try shipped(), .ukrainian, "ukr-turk").after([])
        let popular = try shipped().popular(.ukrainian)
        XCTAssertEqual(popular.filter { $0.addressIn("ukr-turk") != nil }, order)
        XCTAssertEqual("psalm-23", order.first?.id)
    }

    func testAPassageTheTranslationLacksIsNeverOffered() throws {
        let turkoniak = SuggestionOrder(try shipped(), .ukrainian, "ukr-turk").after([])
        XCTAssertFalse(turkoniak.contains { $0.id == "lamentations-3-22-23" })
        let synodal = SuggestionOrder(try shipped(), .russian, "rus-syn").after([])
        XCTAssertTrue(synodal.contains { $0.id == "lamentations-3-22-23" })
    }

    func testEnglishReadersGetThePopularityAmongEnglishReaders() throws {
        let english = SuggestionOrder(try shipped(), .english, "eng-kjv").after([])
        XCTAssertEqual(try shipped().popular(.english), english)
    }

    func testChosenPassagesAreLeftOut() throws {
        let order = SuggestionOrder(try shipped(), .english, "esv")
        let chosen = Array(order.after([]).prefix(3))
        let next = order.after(chosen)
        XCTAssertEqual(try shipped().popular(.english).count - 3, next.count)
        XCTAssertFalse(next.contains { chosen.contains($0) })
    }

    func testAChoiceLiftsWhatIsLearnedWithItFirstAndItsThemeALittle() throws {
        // p0 and p9 are about loving others, the rest about fear; p6 is learned with p0.
        let set = try dataset(themes: ["others"] + Array(repeating: "fear", count: 8) + ["others"], links: [(0, 6)])
        let order = SuggestionOrder(set, .english, "esv").after([set.passages[0]])
        XCTAssertEqual([6, 1, 2, 3, 4, 5, 9, 7, 8], indices(order, set))
    }

    func testAPassageLearnedWithSeveralChoicesComesAheadOfOneLearnedWithOne() throws {
        let set = try dataset(themes: Array(repeating: "fear", count: 10), links: [(0, 5), (0, 8), (1, 8)])
        let order = SuggestionOrder(set, .english, "esv").after(Array(set.passages.prefix(2)))
        XCTAssertEqual([8, 5, 2, 3, 4, 6, 7, 9], indices(order, set))
    }

    func testAThemeChosenAgainAndAgainComesForwardStepByStep() throws {
        // p0 to p3 and p9 are about heaven, the rest about wisdom.
        let set = try dataset(themes: Array(repeating: "heaven", count: 4) + Array(repeating: "wisdom", count: 5) + ["heaven"], links: [])
        let order = SuggestionOrder(set, .english, "esv")
        func placeOfP9(_ chosen: Int) -> Int? { order.after(Array(set.passages.prefix(chosen))).firstIndex(of: set.passages[9]) }
        XCTAssertEqual(9, placeOfP9(0))
        XCTAssertEqual(6, placeOfP9(1))
        XCTAssertEqual(2, placeOfP9(2))
        XCTAssertEqual(1, placeOfP9(3))
    }

    func testAThemeChosenManyTimesNeverLiftsAPassagePastOneLearnedWithAChoice() throws {
        // p0 to p4 are about heaven, the rest about wisdom; p9, the least popular, is learned with p3.
        let set = try dataset(themes: Array(repeating: "heaven", count: 5) + Array(repeating: "wisdom", count: 5), links: [(3, 9)])
        let order = SuggestionOrder(set, .english, "esv").after(Array(set.passages.prefix(4)))
        XCTAssertEqual([9, 4, 5, 6, 7, 8], indices(order, set))
    }

    func testAThemeLiftsAPassageByAtMostTwoChoicesWorth() throws {
        // p0 to p2 and p9 are about heaven, the rest about wisdom; two heaven choices bring p9 level with p3.
        let set = try dataset(themes: Array(repeating: "heaven", count: 3) + Array(repeating: "wisdom", count: 6) + ["heaven"], links: [])
        let order = SuggestionOrder(set, .english, "esv")
        func ranked(_ chosen: Int) -> [Int] { indices(order.after(Array(set.passages.prefix(chosen))), set) }
        XCTAssertEqual([2, 3, 9, 4, 5, 6, 7, 8], ranked(2))
        XCTAssertEqual([3, 9, 4, 5, 6, 7, 8], ranked(3))
    }

    func testAPassageChosenTwiceCountsOnce() throws {
        // p8 is learned with p0, p2 with p1; counted twice, p0's link would put p8 ahead of p2.
        let set = try dataset(themes: Array(repeating: "fear", count: 10), links: [(0, 8), (1, 2)])
        let (p0, p1) = (set.passages[0], set.passages[1])
        let order = SuggestionOrder(set, .english, "esv")
        XCTAssertEqual(order.after([p0, p1]), order.after([p0, p0, p1]))
        XCTAssertEqual("p2", order.after([p0, p0, p1]).first?.id)
    }

    private func indices(_ order: [SuggestedPassage], _ set: Suggestions) -> [Int] {
        order.compactMap { set.passages.firstIndex(of: $0) }
    }

    /// Ten passages, p0 to p9, most popular first, of `themes`, learned together as `links` say.
    private func dataset(themes: [String], links: [(Int, Int)]) throws -> Suggestions {
        let rows = themes.enumerated().map { i, theme in
            let with = links.filter { $0.0 == i }.map { "\"p\($0.1)\"" }.joined(separator: ",")
            return "{\"id\": \"p\(i)\", \"theme\": \"\(theme)\", \"address\": \"John 1:\(i + 1)\", \"with\": [\(with)]}"
        }
        let ids = themes.indices.map { "\"p\($0)\"" }.joined(separator: ",")
        let topics = Set(themes).map { "{\"code\": \"\($0)\", \"en\": \"\($0)\", \"uk\": \"\($0)\"}" }.joined(separator: ",")
        return try Suggestions.read(
            "{\"topics\": [\(topics)], \"passages\": [\(rows.joined(separator: ","))], \"popular\": {\"en\": [\(ids)]}}"
        )
    }
}
