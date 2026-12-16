import XCTest

@testable import Core

final class BookAliasesTest: XCTestCase {
    private let books = 0..<Address.bookCount

    private var aliases: [(book: Int, language: BookNameLanguage, alias: String)] {
        BookNameLanguage.allCases.flatMap { language in
            books.flatMap { book in BookAliases.of(book, language).map { (book: book, language: language, alias: $0) } }
        }
    }

    func testTheTableCoversEnglishAndUkrainian() {
        XCTAssertGreaterThan(aliases.count, 300)
        XCTAssertTrue(aliases.contains { $0.language == .english })
        XCTAssertTrue(aliases.contains { $0.language == .ukrainian })
    }

    func testEveryAliasReadsAsItsOwnBook() throws {
        for (book, language, alias) in aliases {
            let parsed = Address.parse("\(alias) 1:1", Numbering.kjv)
            XCTAssertEqual(
                ParsedAddress(address: try addr(book, 1, 1), language: language, reference: "\(alias) 1:1"), parsed, "\"\(alias)\"")
        }
    }

    func testNoSpellingNamesTwoBooksInAnyLanguage() {
        var bookBySpelling: [String: Int] = [:]
        for language in BookNameLanguage.allCases {
            for book in books {
                for spelling in BookTitles.spellings(book, language) {
                    let earlier = bookBySpelling[spelling.lowercased()]
                    if earlier == nil { bookBySpelling[spelling.lowercased()] = book }
                    XCTAssertTrue(earlier == nil || earlier == book, "\"\(spelling)\" names books \(earlier ?? -1) and \(book)")
                }
            }
        }
    }

    func testNoAliasRepeatsATitleTheBookAlreadyHas() {
        for (book, language, alias) in aliases {
            let titles = [BookTitles.long(book, language), BookTitles.short(book, language)]
            XCTAssertFalse(titles.contains { $0.lowercased() == alias.lowercased() }, "\"\(alias)\"")
        }
    }

    func testRussianReadsNoEnglishAbbreviationInPlaceOfItsOwn() {
        XCTAssertFalse(BookTitles.spellings(8, .russian).contains("1 Sam"))
        XCTAssertTrue(BookTitles.spellings(8, .russian).contains("1 Царств"))
        XCTAssertEqual(.english, Address.parse("1 Sam 1:1", Numbering.kjv)?.language)
    }
}
