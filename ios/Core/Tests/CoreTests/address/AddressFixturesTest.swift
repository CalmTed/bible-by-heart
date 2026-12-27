import Core
import XCTest

/// The address rules against the cases the Android app wrote.
final class AddressFixturesTest: XCTestCase {
    private func address(_ numbers: [Int]?) -> Address? { Address.of(numbers: numbers) }

    private func cases(_ kind: String) throws -> [JsonValue] {
        let cases = try Fixtures.cases("addresses").filter { (try? $0.string("kind")) == kind }
        XCTAssertFalse(cases.isEmpty, kind)
        return cases
    }

    func testReadsEveryReferenceAsAndroidDoes() throws {
        for testCase in try cases("parse") {
            let text = try testCase.string("text")
            let translation = try testCase.optionalString("translation")
            let parsed = Address.parse(text, Numbering.of(translation))
            let expected = try testCase.optionalInts("address")
            XCTAssertEqual(expected, parsed?.address.numbers(), "\(text) in \(translation ?? "KJV")")
            XCTAssertEqual(try testCase.optionalString("language"), parsed?.language.code, text)
            XCTAssertEqual(try testCase.optionalString("reference").map { Array($0.utf16) }, parsed.map { Array($0.reference.utf16) }, text)
        }
    }

    func testWritesEveryAddressAsAndroidDoes() throws {
        for testCase in try cases("format") {
            let address = try XCTUnwrap(address(try testCase.ints("address")))
            let language = try XCTUnwrap(BookNameLanguage.of(try testCase.string("language")))
            XCTAssertEqual(try testCase.string("text"), address.format(language))
        }
    }

    func testCountsEveryAddressInEveryNumberingAsAndroidDoes() throws {
        for testCase in try cases("count") {
            let address = try XCTUnwrap(address(try testCase.ints("address")))
            let numbering = Numbering.of(try testCase.optionalString("translation"))
            XCTAssertEqual(try testCase.int("verseCount"), address.verseCount(numbering), "\(address)")
            let verses = try testCase.array("verses").map { pair -> Verse in
                guard case .array(let numbers) = pair, numbers.count == 2 else { throw FixtureError("\(pair) is no verse") }
                return Verse(Int(try numbers[0].integer()), Int(try numbers[1].integer()))
            }
            XCTAssertEqual(verses, address.verses(numbering), "\(address)")
        }
    }

    func testComparesEveryPairAsAndroidDoes() throws {
        for testCase in try cases("pair") {
            let a = try XCTUnwrap(address(try testCase.ints("a")))
            let b = try XCTUnwrap(address(try testCase.ints("b")))
            let numbering = Numbering.of(try testCase.optionalString("translation"))
            XCTAssertEqual(try testCase.bool("sharesVerse"), a.sharesVerse(with: b), "\(a), \(b)")
            XCTAssertEqual(try testCase.bool("isNextTo"), a.isNext(to: b, numbering), "\(a), \(b)")
            XCTAssertEqual(try testCase.ints("span"), a.span(with: b).numbers(), "\(a), \(b)")
            XCTAssertEqual(try testCase.int("distance"), a.distance(to: b), "\(a), \(b)")
        }
    }

    func testEveryNumberingHasTheChaptersAndVersesAndroidHas() throws {
        for testCase in try cases("numbering") {
            let translation = try testCase.optionalString("translation")
            let numbering = Numbering.of(translation)
            let books = try testCase.array("lastVerses")
            XCTAssertEqual(Address.bookCount, books.count)
            for (book, chapters) in books.enumerated() {
                guard case .array(let lastVerses) = chapters else { throw FixtureError("book \(book) holds no chapters") }
                XCTAssertEqual(lastVerses.count, numbering.chapterCount(book), "\(translation ?? "KJV") book \(book)")
                for (index, lastVerse) in lastVerses.enumerated() {
                    XCTAssertEqual(
                        Int(try lastVerse.integer()), numbering.lastVerse(book, index + 1), "\(translation ?? "KJV") \(book) \(index + 1)")
                }
            }
        }
    }

    func testEveryBookHasTheTitlesAndSpellingsAndroidHas() throws {
        let cases = try Fixtures.cases("book-titles")
        XCTAssertEqual(Address.bookCount * BookNameLanguage.allCases.count, cases.count)
        for testCase in cases {
            let language = try XCTUnwrap(BookNameLanguage.of(try testCase.string("language")))
            let book = try testCase.int("book")
            XCTAssertEqual(try testCase.string("long"), BookTitles.long(book, language))
            XCTAssertEqual(try testCase.string("short"), BookTitles.short(book, language))
            XCTAssertEqual(
                try testCase.strings("spellings").map { Array($0.utf16) }, BookTitles.spellings(book, language).map { Array($0.utf16) })
        }
    }
}
