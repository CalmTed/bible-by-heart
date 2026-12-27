import Core
import XCTest

final class PassageTextTest: XCTestCase {
    private let three = "In the beginning was the Word. And the Word was with God! Was the Word God?"
    private let five = "One. Two. Three. Four. Five."

    /// A character by its code, so no lookalike in this file can be misread.
    private func chr(_ code: UInt32) -> String { Unicode.Scalar(code).map { String($0) } ?? "" }

    /// The part of `text` between two UTF-16 offsets.
    private func substring(_ text: String, _ range: Range<Int>) -> String {
        String(decoding: Array(text.utf16)[range], as: UTF16.self)
    }

    func testSentencesKeepTheirClosingPunctuation() {
        XCTAssertEqual(
            ["In the beginning was the Word.", "And the Word was with God!", "Was the Word God?"],
            PassageText.sentences(three)
        )
    }

    func testSentencesJoinBackIntoTheSameText() {
        XCTAssertEqual(three, PassageText.joinSentences(PassageText.sentences(three)))
    }

    func testEmptyPiecesAndPunctuationAloneAreNoSentences() {
        XCTAssertEqual([], PassageText.sentences(""))
        XCTAssertEqual([], PassageText.sentences("   "))
        XCTAssertEqual([], PassageText.sentences("..."))
        XCTAssertEqual(["A.", "B."], PassageText.sentences("A.  B."))
        XCTAssertEqual(["A;", "b."], PassageText.sentences("A; b."))
    }

    func testATextWithNoClosingPunctuationIsOneSentence() {
        XCTAssertEqual(["no full stop here"], PassageText.sentences("no full stop here"))
    }

    func testRangeTextIsTheSentencesTheRangeCovers() {
        XCTAssertEqual("And the Word was with God! Was the Word God?", PassageText.rangeText(three, 1...2))
        XCTAssertEqual("And the Word was with God!", PassageText.rangeText(three, 1...1))
    }

    func testNoRangeMeansTheWholePassage() {
        XCTAssertEqual(three, PassageText.rangeText(three, nil))
        XCTAssertEqual(three, PassageText.rangeDisplayText(three, nil))
    }

    func testARangeReachingPastAnEditedTextIsCutToIt() {
        XCTAssertEqual("Was the Word God?", PassageText.rangeText(three, 2...6))
        XCTAssertEqual("...Was the Word God?", PassageText.rangeDisplayText(three, 2...6))
        XCTAssertEqual("", PassageText.rangeText(three, 5...6))
        XCTAssertEqual("", PassageText.rangeDisplayText(three, 5...6))
        XCTAssertEqual(SentenceContext(text: "A. B.", truncated: false), PassageText.contextBefore("A. B.", 5...5, maxSentences: 3))
    }

    func testDisplayTextMarksTheSidesThePassageContinuesOn() {
        XCTAssertEqual("...And the Word was with God!...", PassageText.rangeDisplayText(three, 1...1))
        XCTAssertEqual("In the beginning was the Word....", PassageText.rangeDisplayText(three, 0...0))
        XCTAssertEqual("...Was the Word God?", PassageText.rangeDisplayText(three, 2...2))
    }

    func testDisplayTextMarksNothingWhenTheRangeIsTheWholePassage() {
        XCTAssertEqual(three, PassageText.rangeDisplayText(three, 0...2))
    }

    func testThereIsNoContextOutsideARange() {
        XCTAssertNil(PassageText.contextBefore(five, 0...1, maxSentences: 3))
        XCTAssertNil(PassageText.contextAfter(five, 0...4, maxSentences: 3))
        XCTAssertNil(PassageText.contextBefore(five, nil, maxSentences: 3))
        XCTAssertNil(PassageText.contextAfter(five, nil, maxSentences: 3))
    }

    func testContextIsTheSentencesOnEachSideUntruncatedWhenTheyFit() {
        XCTAssertEqual(SentenceContext(text: "One. Two.", truncated: false), PassageText.contextBefore(five, 2...2, maxSentences: 3))
        XCTAssertEqual(SentenceContext(text: "Four. Five.", truncated: false), PassageText.contextAfter(five, 2...2, maxSentences: 3))
    }

    func testContextSaysSoWhenItLeftSentencesOut() {
        let six = "A. B. C. D. E. F."
        XCTAssertEqual(SentenceContext(text: "B. C. D.", truncated: true), PassageText.contextBefore(six, 4...4, maxSentences: 3))
        XCTAssertEqual(SentenceContext(text: "B. C. D.", truncated: true), PassageText.contextAfter(six, 0...0, maxSentences: 3))
    }

    func testContextThatFitsExactlyIsNotTruncated() {
        XCTAssertEqual(SentenceContext(text: "One. Two. Three.", truncated: false), PassageText.contextBefore(five, 3...3, maxSentences: 3))
        XCTAssertEqual(
            SentenceContext(text: "Three. Four. Five.", truncated: false), PassageText.contextAfter(five, 0...1, maxSentences: 3))
    }

    func testShownContextPointsAtTheRangeAndMarksWhatWasLeftOut() {
        XCTAssertEqual("One. Two. …", SentenceContext(text: "One. Two.", truncated: false).shownBefore())
        XCTAssertEqual("… B. C. D. …", SentenceContext(text: "B. C. D.", truncated: true).shownBefore())
        XCTAssertEqual("… Four. Five.", SentenceContext(text: "Four. Five.", truncated: false).shownAfter())
        XCTAssertEqual("… B. C. D. …", SentenceContext(text: "B. C. D.", truncated: true).shownAfter())
    }

    func testWordRangesPointAtTheWordsAsWordsCountsThem() {
        let texts = [
            "For God so loved the world,",
            "  For  God\n\nso\tloved ",
            "In the beginning\nwas the Word",
            "Бо так Бог полюбив  світ",
            "one",
            "",
            "   ",
        ]
        for text in texts {
            XCTAssertEqual(PassageText.words(text), PassageText.wordRanges(text).map { substring(text, $0) }, text)
        }
    }

    func testWordsCollapseRunsOfWhitespace() {
        XCTAssertEqual(["all", "things", "work", "together"], PassageText.words("all  things   work together"))
        XCTAssertEqual(["one", "two"], PassageText.words("one  two"))
    }

    func testWordSimilarityWeighsSharedCharactersAndLength() {
        XCTAssertEqual(1.0, PassageText.wordSimilarity("world", "world"), accuracy: 1e-9)
        XCTAssertEqual(0.8, PassageText.wordSimilarity("world", "word"), accuracy: 1e-9)
        XCTAssertEqual(1.0 / 6, PassageText.wordSimilarity("a", "xyz"), accuracy: 1e-9)
        XCTAssertEqual(5.0 / 6, PassageText.wordSimilarity("Son", "son"), accuracy: 1e-9)
    }

    func testDifferentWordsOfTheSameLettersLookEqual() {
        XCTAssertEqual(1.0, PassageText.wordSimilarity("evil", "live"), accuracy: 1e-9)
    }

    func testEmptyTextHasNoWords() {
        XCTAssertEqual([], PassageText.words(""))
        XCTAssertEqual([], PassageText.words("  "))
    }

    func testFirstWordsKeepTheTrailingSpace() {
        XCTAssertEqual("a b c ", PassageText.firstWords("a b c d e f", count: 3))
        XCTAssertEqual("a b c d ", PassageText.firstWords("a b c d e f"))
        XCTAssertEqual("a b ", PassageText.firstWords("a b"))
    }

    func testSameWordIgnoresThePunctuationHangingOffAWord() {
        XCTAssertTrue(PassageText.sameWord("good.", "good"))
        XCTAssertTrue(PassageText.sameWord("good,", "good."))
        XCTAssertTrue(PassageText.sameWord("\"good\"", "good!"))
        XCTAssertTrue(PassageText.sameWord("(good)", "good"))
    }

    func testSameWordIgnoresCaseInBothAlphabets() {
        XCTAssertTrue(PassageText.sameWord("Good", "good"))
        XCTAssertTrue(PassageText.sameWord("Даниїла", "даниїла"))
    }

    func testSameWordIsEqualityOfLettersNotSimilarity() {
        XCTAssertFalse(PassageText.sameWord("good", "god"))
        XCTAssertFalse(PassageText.sameWord("things", "thing"))
        XCTAssertFalse(PassageText.sameWord("Даниїла", "Даниила"))
    }

    func testSameWordKeepsDigits() {
        XCTAssertTrue(PassageText.sameWord("123", "123"))
        XCTAssertFalse(PassageText.sameWord("123", "124"))
    }

    func testTwoPiecesOfPurePunctuationAreNeverTheSameWord() {
        XCTAssertFalse(PassageText.sameWord("-", "..."))
        XCTAssertFalse(PassageText.sameWord("...", "..."))
        XCTAssertFalse(PassageText.sameWord("", ""))
    }

    /// What a stored passage may carry, and what the phone keyboard produces instead.
    private let pairs: [(String, UInt32, String)] = [
        ("hyphen", 0x2010, "-"),
        ("non-breaking hyphen", 0x2011, "-"),
        ("figure dash", 0x2012, "-"),
        ("en dash", 0x2013, "-"),
        ("em dash", 0x2014, "-"),
        ("horizontal bar", 0x2015, "-"),
        ("minus sign", 0x2212, "-"),
        ("left curly double quote", 0x201C, "\""),
        ("right curly double quote", 0x201D, "\""),
        ("low double quote", 0x201E, "\""),
        ("high-reversed double quote", 0x201F, "\""),
        ("opening guillemet", 0x00AB, "\""),
        ("closing guillemet", 0x00BB, "\""),
        ("double prime", 0x2033, "\""),
        ("left curly single quote", 0x2018, "'"),
        ("right curly single quote", 0x2019, "'"),
        ("low single quote", 0x201A, "'"),
        ("high-reversed single quote", 0x201B, "'"),
        ("prime", 0x2032, "'"),
        ("acute accent", 0x00B4, "'"),
        ("backtick", 0x0060, "'"),
        ("no-break space", 0x00A0, " "),
        ("narrow no-break space", 0x202F, " "),
        ("thin space", 0x2009, " "),
        ("figure space", 0x2007, " "),
        ("tab", 0x0009, " "),
        ("Cyrillic a", 0x0430, "a"),
        ("Cyrillic A", 0x0410, "A"),
        ("Cyrillic es", 0x0441, "c"),
        ("Cyrillic Es", 0x0421, "C"),
        ("Cyrillic ie", 0x0435, "e"),
        ("Cyrillic Ie", 0x0415, "E"),
        ("Ukrainian i", 0x0456, "i"),
        ("Ukrainian I", 0x0406, "I"),
        ("Cyrillic o", 0x043E, "o"),
        ("Cyrillic O", 0x041E, "O"),
        ("Cyrillic er", 0x0440, "p"),
        ("Cyrillic Er", 0x0420, "P"),
        ("Cyrillic ha", 0x0445, "x"),
        ("Cyrillic Ha", 0x0425, "X"),
        ("Cyrillic u", 0x0443, "y"),
        ("Cyrillic U", 0x0423, "Y"),
    ]

    func testTypedEqualsForgivesEveryLookalikeBothWays() {
        for (name, code, typed) in pairs {
            let stored = chr(code)
            XCTAssertTrue(PassageText.typedEquals("one\(typed)two", "one\(stored)two"), name)
            XCTAssertTrue(PassageText.typedEquals("one\(stored)two", "one\(typed)two"), name)
        }
    }

    func testEveryLookalikeFoldsToItsKeyboardCharacter() {
        for (name, code, typed) in pairs {
            XCTAssertEqual(typed, PassageText.foldTypeable(chr(code)), name)
        }
    }

    func testTypedEqualsForgivesTheEllipsis() {
        XCTAssertTrue(PassageText.typedEquals("He said... and left", "He said\(chr(0x2026)) and left"))
    }

    func testTypedEqualsForgivesALetterWrittenAsBasePlusCombiningMark() {
        let precomposed = chr(0x0457)
        let decomposed = chr(0x0456) + chr(0x0308)
        XCTAssertTrue(PassageText.typedEquals(decomposed, precomposed))
        XCTAssertTrue(PassageText.typedEquals(precomposed, decomposed))
    }

    func testTypedEqualsDoesNotAskForWhitespaceOrLineBreaks() {
        XCTAssertTrue(PassageText.typedEquals("one two", "one\ntwo"))
        XCTAssertTrue(PassageText.typedEquals("one two", "one   two"))
        XCTAssertTrue(PassageText.typedEquals(" one two ", "one two"))
        XCTAssertTrue(PassageText.typedEquals("one two", "one\(chr(0x3000))two"))
    }

    func testTypedEqualsIgnoresUngradedPunctuation() {
        XCTAssertTrue(PassageText.typedEquals("In the beginning", "In the beginning,"))
        XCTAssertTrue(PassageText.typedEquals("God said: let", "God said, let"))
        XCTAssertTrue(PassageText.typedEquals("word - word", "word word"))
    }

    func testTypedEqualsIsNotWidenedToMisspellings() {
        XCTAssertFalse(PassageText.typedEquals("in the begining", "in the beginning"))
        XCTAssertFalse(PassageText.typedEquals("word", "words"))
    }

    func testTypedEqualsNeverFoldsTwoDifferentUkrainianLettersTogether() {
        XCTAssertFalse(PassageText.typedEquals(chr(0x0456), chr(0x0457)))
        XCTAssertFalse(PassageText.typedEquals(chr(0x0456), chr(0x0438)))
        XCTAssertFalse(PassageText.typedEquals("t", chr(0x0442)))
    }

    func testFoldingKeepsTheLength() {
        let source = "a\(chr(0x2014))b\(chr(0x2019))c\(chr(0x00A0))d\(chr(0x0430))"
        XCTAssertEqual("a-b'c da", PassageText.foldTypeable(source))
    }

    func testFoldingLeavesOtherCharactersAlone() {
        XCTAssertEqual("Book 3:16", PassageText.foldTypeable("Book 3:16"))
        let untouched = chr(0x0436) + chr(0x0442) + chr(0x0432)
        XCTAssertEqual(untouched, PassageText.foldTypeable(untouched))
    }

    func testALookalikeCountsAsTypedRight() {
        let stored = "God\(chr(0x2019))s word"
        XCTAssertEqual(stored.utf16.count, PassageText.typedPrefixLength("God's word", stored))
    }

    func testTheTypedPrefixIgnoresCase() {
        XCTAssertEqual(6, PassageText.typedPrefixLength("in the", "In the"))
    }

    func testTheTypedPrefixStopsAtTheFirstGenuineDifference() {
        XCTAssertEqual(8, PassageText.typedPrefixLength("In the bxginning", "In the beginning"))
        XCTAssertEqual(0, PassageText.typedPrefixLength("", "In the beginning"))
        XCTAssertEqual(0, PassageText.typedPrefixLength("Xn", "In the beginning"))
    }

    func testWhatIsTypedSoFarIsTheStartOfThePassage() {
        XCTAssertTrue(PassageText.typedStartsWith("In the beginning", "In the"))
        XCTAssertTrue(PassageText.typedStartsWith("In the beginning", ""))
        XCTAssertTrue(PassageText.typedStartsWith("In the beginning", "In the beginning"))
    }

    func testAWrongOrTooLongStartIsRejected() {
        XCTAssertFalse(PassageText.typedStartsWith("In the beginning", "On the"))
        XCTAssertFalse(PassageText.typedStartsWith("In the", "In the beginning was the Word"))
        XCTAssertFalse(PassageText.typedStartsWith("beginning", "bxg"))
    }

    func testTheStartForgivesWhatAKeyboardCannotProduce() {
        let stored = "God\(chr(0x2019))s word endures"
        XCTAssertTrue(PassageText.typedStartsWith(stored, "God's word"))
        XCTAssertTrue(PassageText.typedStartsWith("God\(chr(0x2019))s", "god's"))
        XCTAssertTrue(PassageText.typedStartsWith("\(chr(0x0406))сус", "I"))
    }

    func testAStartTypedWithACombiningMarkStillCounts() {
        let word = "\(chr(0x0457))жа"
        XCTAssertTrue(PassageText.typedStartsWith(word, chr(0x0456) + chr(0x0308)))
    }
}
