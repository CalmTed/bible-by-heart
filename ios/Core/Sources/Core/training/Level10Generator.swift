/// Level 1, first kind: the person reads the passage and picks its address among
/// `TestRules.optionCount` addresses.
///
/// The wrong addresses come, by chance, from addresses the person mistook for this passage
/// before, from other passages of the same length in the same book or chapter, and otherwise
/// from an address made up near this one. Once the passage has a perfect run, the test may show
/// only a part of it.
public enum Level10Generator {
    private static let mistakenChance = 0.5
    private static let neighbourChance = 0.4

    public static func create(_ input: TestInput, _ passage: Passage) -> PlannedTest {
        let numbering = Numbering.of(passage.translationId)
        let verseCount = passage.address.verseCount(numbering)

        // Only an address mistaken exactly once becomes a decoy: one mistaken again and again
        // is left out.
        let mistaken = input.history.filter { $0.passageId == passage.id }.flatMap(\.wrongAddresses)
        var mistakenOptions = mistaken.filter { address in mistaken.filter { $0 == address }.count == 1 }

        let neighbours = input.passages
            .filter {
                $0.address.verseCount(Numbering.of($0.translationId)) == verseCount
                    && ($0.address.book == passage.address.book || $0.address.startChapter == passage.address.startChapter)
            }
            .map(\.address)
        var neighbourOptions = neighbours.filter { !mistakenOptions.contains($0) && $0 != passage.address }

        let mistakenOdds = mistaken.isEmpty ? 0 : mistakenChance
        let neighbourOdds = neighbours.isEmpty ? 0 : mistakenOdds + neighbourChance

        var options = [passage.address]
        for _ in 0..<(TestRules.optionCount - 1) {
            if input.random.nextDouble() < mistakenOdds && !mistakenOptions.isEmpty {
                let picked = mistakenOptions.randomElement(by: input.random)
                options.append(picked)
                mistakenOptions = mistakenOptions.filter { $0 != picked }
            } else if input.random.nextDouble() < neighbourOdds && !neighbourOptions.isEmpty {
                let picked = neighbourOptions.randomElement(by: input.random)
                options.append(picked)
                neighbourOptions = neighbourOptions.filter { $0 != picked }
            } else {
                options.append(madeUpAddress(input, passage.address, verseCount, numbering, options + mistakenOptions + neighbourOptions))
            }
        }

        return PlannedTest(
            passageId: passage.id,
            level: .l10,
            question: TestQuestion(addressOptions: options.shuffled(by: input.random), sentences: partToAsk(input, passage))
        )
    }

    /// A run of sentences that never starts with the first one, or nil for the whole passage:
    /// always before a perfect run, for a one-sentence text or a part too short to ask, and
    /// otherwise half of the time.
    private static func partToAsk(_ input: TestInput, _ passage: Passage) -> ClosedRange<Int>? {
        let sentences = PassageText.sentences(input.textOf(passage))
        let start = input.between(1, sentences.count > 1 ? sentences.count - 1 : 1)
        let end = input.between(start + 1, max(start + 1, sentences.count - 1))
        let whole =
            PerfectRun.of(input.history, passage) == 0
            || sentences.count < 2
            || PassageText.joinSentences(Array(sentences[start..<end])).utf16.count < TestRules.minSentenceLength
            || input.coin()
        return whole ? nil : start...(end - 1)
    }

    /// An address that exists in `numbering`, spans about as much as `target` and is none of
    /// `except`: most often in the same book, sometimes a book either side, sometimes anywhere.
    private static func madeUpAddress(
        _ input: TestInput,
        _ target: Address,
        _ verseCount: Int,
        _ numbering: Numbering,
        _ except: [Address]
    ) -> Address {
        while true {
            if let candidate = addressLike(input, target, verseCount, numbering), !except.contains(candidate) { return candidate }
        }
    }

    /// An address drawn near `target`; nil only for numbers no address has, which the draws never
    /// give.
    private static func addressLike(_ input: TestInput, _ target: Address, _ verseCount: Int, _ numbering: Numbering) -> Address? {
        let book = [
            target.book > 0 ? target.book - 1 : target.book,
            target.book,
            target.book,
            target.book,
            target.book < Address.bookCount - 1 ? target.book + 1 : target.book,
            input.between(0, Address.bookCount - 1),
        ].randomElement(by: input.random)
        let chapterCount = numbering.chapterCount(book)
        let startChapter = input.between(1, chapterCount)
        let endChapter: Int
        if let targetEndChapter = target.endChapter, targetEndChapter != target.startChapter {
            endChapter = startChapter + min(targetEndChapter - target.startChapter, chapterCount - startChapter)
        } else {
            endChapter = startChapter
        }
        let startVerse = input.between(1, numbering.lastVerse(book, startChapter))
        let endVerse: Int
        if target.endVerse == nil {
            endVerse = startVerse
        } else if startChapter == endChapter {
            endVerse = min(numbering.lastVerse(book, startChapter), startVerse + verseCount)
        } else {
            endVerse = input.between(1, min(numbering.lastVerse(book, endChapter), verseCount))
        }
        if endChapter == startChapter && endVerse <= startVerse {
            return try? Address(book: book, startChapter: startChapter, startVerse: startVerse)
        }
        return try? Address(book: book, startChapter: startChapter, startVerse: startVerse, endChapter: endChapter, endVerse: endVerse)
    }
}
