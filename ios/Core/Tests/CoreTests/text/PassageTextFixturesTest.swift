import Core
import XCTest

/// The passage text rules against the cases the Android app wrote. Texts are compared unit by
/// unit: Swift's own string equality would call a composed and a decomposed letter equal.
final class PassageTextFixturesTest: XCTestCase {
    private func cases(_ kind: String) throws -> [JsonValue] {
        let cases = try Fixtures.cases("passage-text").filter { (try? $0.string("kind")) == kind }
        XCTAssertFalse(cases.isEmpty, kind)
        return cases
    }

    private func same(_ expected: String, _ actual: String, _ what: String, file: StaticString = #filePath, line: UInt = #line) {
        XCTAssertEqual(Array(expected.utf16), Array(actual.utf16), "\(what): \(expected) / \(actual)", file: file, line: line)
    }

    private func same(_ expected: [String], _ actual: [String], _ what: String, file: StaticString = #filePath, line: UInt = #line) {
        XCTAssertEqual(
            expected.map { Array($0.utf16) }, actual.map { Array($0.utf16) }, "\(what): \(expected) / \(actual)", file: file, line: line)
    }

    private func context(_ value: JsonValue?) throws -> SentenceContext? {
        guard let value, value != .null else { return nil }
        return SentenceContext(text: try value.string("text"), truncated: try value.bool("truncated"))
    }

    func testCutsAndFoldsEveryTextAsAndroidDoes() throws {
        for testCase in try cases("text") {
            let text = try testCase.string("text")
            same(try testCase.string("textToLearn"), textToLearn(text), "textToLearn \(text)")
            same(try testCase.strings("sentences"), PassageText.sentences(text), "sentences \(text)")
            same(try testCase.strings("words"), PassageText.words(text), "words \(text)")
            let ranges = try testCase.array("wordRanges").map { range -> [Int] in
                guard case .array(let ends) = range else { throw FixtureError("\(range) is no range") }
                return try ends.map { Int(try $0.integer()) }
            }
            XCTAssertEqual(ranges, PassageText.wordRanges(text).map { [$0.lowerBound, $0.upperBound] }, "wordRanges \(text)")
            same(try testCase.string("foldTypeable"), PassageText.foldTypeable(text), "foldTypeable \(text)")
            same(try testCase.string("firstWords"), PassageText.firstWords(text), "firstWords \(text)")
            same(try testCase.string("firstTwoWords"), PassageText.firstWords(text, count: 2), "firstWords 2 \(text)")
            same(try testCase.string("fold"), Typeable.fold(text), "fold \(text)")
            let untypeable = try XCTUnwrap(testCase["untypeable"])
            for language in BookNameLanguage.allCases {
                same(try untypeable.strings(language.code), Typeable.untypeable(text, language), "untypeable \(language) \(text)")
            }
            let any = [BookNameLanguage.ukrainian] + BookNameLanguage.allCases
            same(try testCase.strings("untypeableInAny"), Typeable.untypeableInAny(text, any), "untypeableInAny \(text)")
        }
    }

    func testReadsEverySentenceRangeAsAndroidDoes() throws {
        for testCase in try cases("range") {
            let text = try testCase.string("text")
            let range = try testCase.optionalInts("range").map { $0[0]...$0[1] }
            let what = "\(text) \(range.map { "\($0)" } ?? "whole")"
            same(try testCase.string("rangeText"), PassageText.rangeText(text, range), "rangeText \(what)")
            same(try testCase.string("rangeDisplayText"), PassageText.rangeDisplayText(text, range), "rangeDisplayText \(what)")
            XCTAssertEqual(try context(testCase["contextBefore"]), PassageText.contextBefore(text, range, maxSentences: 3), what)
            XCTAssertEqual(try context(testCase["contextAfter"]), PassageText.contextAfter(text, range, maxSentences: 3), what)
            XCTAssertEqual(try context(testCase["contextBeforeOne"]), PassageText.contextBefore(text, range, maxSentences: 1), what)
            XCTAssertEqual(try context(testCase["contextAfterOne"]), PassageText.contextAfter(text, range, maxSentences: 1), what)
        }
    }

    func testComparesEveryTypingAsAndroidDoes() throws {
        for testCase in try cases("typed") {
            let typed = try testCase.string("typed")
            let target = try testCase.string("target")
            let what = "\(typed) / \(target)"
            XCTAssertEqual(try testCase.bool("equals"), PassageText.typedEquals(typed, target), what)
            XCTAssertEqual(try testCase.int("prefixLength"), PassageText.typedPrefixLength(typed, target), what)
            XCTAssertEqual(try testCase.int("fitLength"), PassageText.typedFitLength(typed, target), what)
            XCTAssertEqual(try testCase.bool("startsWith"), PassageText.typedStartsWith(target, typed), what)
        }
    }

    func testComparesEveryWordAsAndroidDoes() throws {
        for testCase in try cases("words") {
            let a = try testCase.string("a")
            let b = try testCase.string("b")
            XCTAssertEqual(try testCase.bool("sameWord"), PassageText.sameWord(a, b), "\(a) / \(b)")
            XCTAssertEqual(try XCTUnwrap(testCase["similarity"]).number(), PassageText.wordSimilarity(a, b), accuracy: 1e-12, "\(a) / \(b)")
        }
    }

    func testShowsEveryCharacterAsAndroidDoes() throws {
        for testCase in try cases("character") {
            let character = try testCase.string("character")
            same(try testCase.string("shown"), Typeable.shown(character), "shown")
            same(try testCase.string("describe"), Typeable.describe(character), "describe")
        }
    }
}
