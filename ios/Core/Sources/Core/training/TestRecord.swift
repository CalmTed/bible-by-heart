/// How a finished test goes into the history, with every wrong answer given to it.
public enum TestRecord {
    /// The history entry `id` of `test`, asked in session `sessionId`, after its `tries`, each
    /// answer in `wrongs` one error; a `steppedBack` test ends with one more, the step back to the
    /// level below. Words are counted from the passage's start.
    public static func of(
        _ id: String,
        _ sessionId: String,
        _ test: AskedTest,
        _ wrongs: [Answer],
        _ tries: [TestTry],
        steppedBack: Bool = false
    ) -> HistoryEntry {
        let kinds = wrongs.map { kindOf(test, $0) } + (steppedBack ? [TestErrorKind.levelDown] : [])
        return HistoryEntry(
            id: id,
            createdAt: tries.last?.finishedAt ?? 0,
            sessionId: sessionId,
            passageId: test.planned.passageId,
            level: test.planned.level,
            tries: tries,
            question: test.planned.question,
            errorCount: kinds.count,
            errorKinds: kinds,
            wrongAddresses: wrongs.compactMap { addressOf(test, $0) },
            wrongPassageIds: wrongs.compactMap { passageOf(test, $0) },
            wrongWords: wrongs.compactMap { wordOf(test, $0) }
        )
    }

    private static func kindOf(_ test: AskedTest, _ answer: Answer) -> TestErrorKind {
        switch answer {
        case .option: test.choosesText ? .wrongTextForAddress : .wrongAddressForText
        case .at: .wrongAddressForText
        case .found: .wrongTextForAddress
        case .word, .taken, .typed: .wrongWord
        case .pasted: .moreThanOneCharacter
        }
    }

    private static func addressOf(_ test: AskedTest, _ answer: Answer) -> Address? {
        switch answer {
        case .at(let address): return address
        case .option(let index):
            let options = test.planned.question.addressOptions
            return test.choosesText || !options.indices.contains(index) ? nil : options[index]
        default: return nil
        }
    }

    private static func passageOf(_ test: AskedTest, _ answer: Answer) -> String? {
        switch answer {
        case .found(let passageId): return passageId
        case .option(let index):
            let ids = test.planned.question.passageOptionIds
            return test.choosesText && ids.indices.contains(index) ? ids[index] : nil
        default: return nil
        }
    }

    /// The passage's word a wrong word stands in place of, and the word given there.
    private static func wordOf(_ test: AskedTest, _ answer: Answer) -> WrongWord? {
        switch answer {
        case .word(let gap, let word):
            guard let gaps = test.gaps, gaps.order.indices.contains(gap) else { return nil }
            return WrongWord(index: gaps.order[gap], given: gaps.text(word))
        case .taken(let typed, let word):
            guard let typing = test.typing else { return nil }
            return WrongWord(index: typing.firstWord + typing.at(typed), given: word)
        case .typed(let text):
            guard let typing = test.typing else { return nil }
            let wrong = typing.wrongWord(text)
            return WrongWord(index: typing.firstWord + wrong.index, given: wrong.typed ?? "")
        default:
            return nil
        }
    }
}
