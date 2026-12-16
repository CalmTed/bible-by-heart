import Core
import Foundation
import XCTest

final class BookTitlesTest: XCTestCase {
    private let books = 0..<Address.bookCount

    func testEveryLanguageNamesAllSixtySixBooksInBibleOrder() {
        XCTAssertEqual("Genesis", BookTitles.long(0, .english))
        XCTAssertEqual("Revelation", BookTitles.long(65, .english))
        XCTAssertEqual("Буття", BookTitles.long(0, .ukrainian))
        XCTAssertEqual("Об'явлення", BookTitles.long(65, .ukrainian))
        XCTAssertEqual("Бытие", BookTitles.long(0, .russian))
        XCTAssertEqual("Откровение", BookTitles.long(65, .russian))
        for language in BookNameLanguage.allCases {
            for book in books {
                XCTAssertFalse(BookTitles.long(book, language).trimmingCharacters(in: .whitespaces).isEmpty, "\(language) \(book)")
                XCTAssertFalse(BookTitles.short(book, language).trimmingCharacters(in: .whitespaces).isEmpty, "\(language) \(book)")
            }
        }
    }

    func testTheFourBooksOfKingdomsAreNumberedAsEachLanguageNumbersThem() {
        let samuelAndKings = 8...11
        XCTAssertEqual(["1 Samuel", "2 Samuel", "1 Kings", "2 Kings"], samuelAndKings.map { BookTitles.long($0, .english) })
        XCTAssertEqual(["1 Самуїла", "2 Самуїла", "1 Царів", "2 Царів"], samuelAndKings.map { BookTitles.long($0, .ukrainian) })
        XCTAssertEqual(["1 Царств", "2 Царств", "3 Царств", "4 Царств"], samuelAndKings.map { BookTitles.long($0, .russian) })
    }

    func testALanguageWithoutItsOwnAbbreviationShowsTheEnglishOne() {
        XCTAssertEqual("1 Sam", BookTitles.short(8, .russian))
        XCTAssertEqual("2 Sam", BookTitles.short(9, .russian))
        XCTAssertEqual("3 Цар", BookTitles.short(10, .russian))
        XCTAssertEqual("Ин", BookTitles.short(42, .russian))
        XCTAssertEqual("Ів", BookTitles.short(42, .ukrainian))
        XCTAssertEqual("John", BookTitles.short(42, .english))
    }

    func testNoSpellingNamesTwoBooksInAnyLanguage() {
        var bookBySpelling: [String: Int] = [:]
        for language in BookNameLanguage.allCases {
            for book in books {
                for spelling in Set([BookTitles.long(book, language), BookTitles.short(book, language)]) {
                    let earlier = bookBySpelling[spelling]
                    if earlier == nil { bookBySpelling[spelling] = book }
                    XCTAssertTrue(earlier == nil || earlier == book, "\"\(spelling)\" names books \(earlier ?? -1) and \(book)")
                }
            }
        }
    }
}
