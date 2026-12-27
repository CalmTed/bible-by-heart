/// Where a training session stands: its `tests`, the one being asked, the answer `picked` in it,
/// if any, the `wrongs` given to it, the done test the person is `looking` back at, if any, the
/// banked words `putBack` into the gaps of the one being asked, in the order they went in, and the
/// passage `typed` in it so far, nil for where its typing starts.
/// A right answer moves on to the next test. A wrong one moves the test `missedMovesAhead` tests
/// later, or to the end when fewer are left, and the next test is asked in its place; the last test
/// left is asked again at once. A missed test comes back with what it offers in a new order, the
/// right option in another place, so it is answered by reading, not by where the answer stood. A
/// test moved later is `waiting` with its misses, tries and time, and comes back where its wrong
/// answer left it. A right word only fills its gap: the test is answered by the address once every
/// gap is filled, and the words put back stay through a wrong answer. A right word taken while
/// typing only goes into the text; the typed text answers the test once it is whole, or asks the
/// address when the test has one to pick. A wrong word taken starts the typing again; a wrong
/// address keeps the text.
///
/// Level 5's text is `check`ed instead: a right check answers the test, or asks the address; a
/// check that misses while `cuts` are left cuts the text back, the `hint` letter at its end; the
/// miss after the last cut is a wrong answer, and Continue starts the typing again. A text once
/// `textChecked` stays through a wrong address.
///
/// Only text typed a letter at a time is `keyIn`ed: text put in at once, pasted or a whole word a
/// keyboard suggests, is refused, the person `warned` the first time; the next time it is a wrong
/// answer, and Continue starts the typing again. The warning stays for the rest of the test.
///
/// Lengths and the `hint` count UTF-16 units, as on Android.
public struct TrainingRun: Hashable, Sendable {
    /// A missed test moved later in the session, as it comes back: its `wrongs`, the words
    /// `putBack` and text `typed` it keeps, its level 5 `cuts` and `textChecked`, whether it
    /// `warned` about pasting, and the `tries` and milliseconds `spent` on it so far. The entry of
    /// the test being asked stays until it is answered right, replaced or moved again.
    public struct Waiting: Hashable, Sendable {
        public let wrongs: [Answer]
        public let putBack: [Int]
        public let typed: String?
        public let cuts: Int
        public let textChecked: Bool
        public let warned: Bool
        public let tries: [TestTry]
        public let spent: Int64

        public init(
            wrongs: [Answer], putBack: [Int], typed: String?, cuts: Int, textChecked: Bool, warned: Bool, tries: [TestTry], spent: Int64
        ) {
            self.wrongs = wrongs
            self.putBack = putBack
            self.typed = typed
            self.cuts = cuts
            self.textChecked = textChecked
            self.warned = warned
            self.tries = tries
            self.spent = spent
        }
    }

    public var tests: [AskedTest]
    public var current: Int
    public var picked: Answer?
    public var wrongs: [Answer]
    public var looking: Int?
    public var putBack: [Int]
    public var typed: String?
    public var cuts: Int
    public var hint: Int?
    public var textChecked: Bool
    public var warned: Bool
    public var waiting: [Int: Waiting]

    public init(
        _ tests: [AskedTest],
        current: Int = 0,
        picked: Answer? = nil,
        wrongs: [Answer] = [],
        looking: Int? = nil,
        putBack: [Int] = [],
        typed: String? = nil,
        cuts: Int = 0,
        hint: Int? = nil,
        textChecked: Bool = false,
        warned: Bool = false,
        waiting: [Int: Waiting] = [:]
    ) {
        self.tests = tests
        self.current = current
        self.picked = picked
        self.wrongs = wrongs
        self.looking = looking
        self.putBack = putBack
        self.typed = typed
        self.cuts = cuts
        self.hint = hint
        self.textChecked = textChecked
        self.warned = warned
        self.waiting = waiting
    }

    /// How many misses of the same test offer to step back a level.
    public static let missesToStepBack = 3

    /// How many tests later a missed test is asked again, when that many are left.
    public static let missedMovesAhead = 2

    private static let minuteMs: Int64 = 60_000

    /// How many times the test being asked was missed.
    public var missed: Int { wrongs.count }

    /// Whether the test being asked has gaps to fill or text to type before its address is asked.
    public var filling: Bool {
        guard let test else { return false }
        if let gaps = test.gaps, putBack.count < gaps.count { return true }
        if let typing = test.typing { return !typing.done(typedText) || (typing.checked && !textChecked) }
        return false
    }

    /// The text typed in the test being asked, its typing's start until something else is typed.
    public var typedText: String { typed ?? test?.typing?.start ?? "" }

    /// The test being asked; nil once every test is done.
    public var test: AskedTest? { tests.indices.contains(current) ? tests[current] : nil }

    /// Where the screen stands: the done test looked back at, else the one being asked.
    public var shown: Int { looking ?? current }

    public var finished: Bool { current >= tests.count }

    /// Whether the test `index` is done: answered right, now or before. Only then it shows its
    /// passage's whole text.
    public func isDone(_ index: Int) -> Bool { index < current || (index == current && pickedRight) }

    /// The passages of the tests done so far.
    public var trained: Set<String> { Set(tests.indices.filter(isDone).map { tests[$0].planned.passageId }) }

    public var pickedRight: Bool {
        guard let picked, let test else { return false }
        return test.isRight(picked)
    }

    /// Whether the test, answered right, stays on the passage's whole text until Continue: it asked
    /// only a part, so the person reads the rest. One that asked all of it `movesOn` by itself.
    public var waits: Bool { pickedRight && test?.whole.isPartAsked == true }

    public var movesOn: Bool { pickedRight && !waits }

    public var pickedWrong: Bool {
        guard let picked, let test else { return false }
        return !test.isRight(picked)
    }

    /// The level below the test being asked, offered once it is missed `missesToStepBack` times
    /// and shows its wrong answer, or once `spent` milliseconds on it reach its `timeToStepBack`
    /// while it is not answered right; never above the level the passage has earned; nil otherwise
    /// and at the first level.
    public func stepBack(_ spent: Int64) -> PassageLevel? {
        guard let test else { return nil }
        let level = test.level
        guard looking == nil, !pickedRight, let below = PassageLevel(rawValue: level.rawValue - 1) else { return nil }
        let missedEnough = pickedWrong && missed >= Self.missesToStepBack
        let longEnough = Self.timeToStepBack(level).map { spent >= $0 } ?? false
        guard missedEnough || longEnough else { return nil }
        return min(below, test.standing.reached)
    }

    /// Gives `answer` to the test being asked, if it takes it now: a word for the next gap while
    /// gaps are left, the address once they are filled. A right word goes into its gap; a test
    /// already answered keeps its answer.
    public func pick(_ answer: Answer) -> TrainingRun {
        guard let test else { return self }
        if picked != nil || looking != nil || !test.takes(answer) { return self }
        if (test.gaps != nil || test.typing != nil) && answer.fills != filling { return self }
        switch answer {
        case .word(let gap, let word):
            if gap != putBack.count || putBack.contains(word) { return self }
            if test.isRight(answer) {
                var next = self
                next.putBack.append(word)
                return next
            }
        case .taken(let typed, let word):
            if typed != typedText { return self }
            if test.isRight(answer) {
                guard let typing = test.typing else { return self }
                return type(typing.take(typed, word))
            }
        case .typed:
            // The whole text answers only as it is typed, through `type`.
            return self
        case .option, .at, .found, .pasted:
            break
        }
        var next = self
        next.picked = answer
        if !test.isRight(answer) { next.wrongs.append(answer) }
        return next
    }

    /// Puts `text` in the field of the test being asked while its text is typed. Once the text is
    /// whole it answers the test, unless the test asks the address after it.
    public func type(_ text: String) -> TrainingRun {
        guard let test, let typing = test.typing else { return self }
        if picked != nil || looking != nil || !filling { return self }
        var next = self
        next.typed = text
        if typing.checked {
            // The hint letter stays while the text still holds it where the cut left it.
            if let hint {
                let keepsHint = text.utf16.count > hint && Array(text.utf16.prefix(hint + 1)) == Array(typedText.utf16.prefix(hint + 1))
                next.hint = keepsHint ? hint : nil
            }
            return next
        }
        if typing.done(text) && test.place == nil { next.picked = .typed(text) }
        return next
    }

    /// Puts `text` in the field as `type` does when at most one letter came in at once; else
    /// refuses it, warning the first time and answering wrong the next.
    public func keyIn(_ text: String) -> TrainingRun {
        if test?.typing == nil || picked != nil || looking != nil || !filling { return self }
        if Self.insertedAtOnce(typedText, text) <= 1 { return type(text) }
        var next = self
        if !warned {
            next.warned = true
            return next
        }
        let pasted = Answer.pasted(typed: typedText)
        next.picked = pasted
        next.wrongs.append(pasted)
        next.hint = nil
        return next
    }

    /// Checks the text typed in a test that is checked as a whole. A whole text answers the test,
    /// or asks the address when the test has one to pick; one that is not cuts it back while cuts
    /// are left, else answers wrong.
    public func check() -> TrainingRun {
        guard let test, let typing = test.typing else { return self }
        if !typing.checked || picked != nil || looking != nil || !filling { return self }
        let text = typedText
        var next = self
        next.hint = nil
        if typing.done(text) {
            if test.place == nil { next.picked = .typed(text) } else { next.textChecked = true }
            return next
        }
        if cuts < (typing.cuts ?? 0) {
            let cut = typing.cut(text)
            next.typed = cut
            next.cuts = cuts + 1
            // A cut that is the whole text has no letter left to give: only what was added after it goes.
            next.hint = typing.done(cut) ? nil : cut.utf16.count - 1
            return next
        }
        next.picked = .typed(text)
        next.wrongs.append(.typed(text))
        return next
    }

    /// Picks the option `index` in the test being asked.
    public func pick(_ index: Int) -> TrainingRun { pick(.option(index)) }

    /// After a right answer the next test; after a wrong one the next test with the missed one
    /// moved later, taking the `tries` at it and the milliseconds `spent` on it along, or the same
    /// test again when it is the last, what it offers reordered by `random`; else no change.
    public func next(tries: [TestTry] = [], spent: Int64 = 0, random: SeededRandom = SeededRandom()) -> TrainingRun {
        if looking != nil { return self }
        if pickedRight {
            var left = waiting
            left[current] = nil
            return asking(current + 1, tests, left)
        }
        guard pickedWrong, let missedTest = test else { return self }
        let order = Self.newOrder(missedTest, random)
        var reordered = tests
        reordered[current] = missedTest.reordered(order)
        var again = self
        again.tests = reordered
        // Options picked wrong keep pointing at the same options in their new places.
        again.wrongs = wrongs.map { (wrong: Answer) -> Answer in
            if case .option(let index) = wrong { return .option(order.firstIndex(of: index) ?? -1) }
            return wrong
        }
        again.picked = nil
        // A wrong word starts the typing again; a wrong address keeps the text.
        if case .at? = picked {
        } else {
            again.typed = nil
            again.cuts = 0
            again.hint = nil
        }
        let later = min(current + Self.missedMovesAhead, tests.count - 1)
        if later == current { return again }
        var moved = reordered
        moved.insert(moved.remove(at: current), at: later)
        var shifted: [Int: Waiting] = [:]
        for (index, entry) in waiting where index != current {
            shifted[(current + 1...later).contains(index) ? index - 1 : index] = entry
        }
        shifted[later] = Waiting(
            wrongs: again.wrongs, putBack: again.putBack, typed: again.typed, cuts: again.cuts, textChecked: again.textChecked,
            warned: again.warned, tries: tries, spent: spent
        )
        return asking(current, moved, shifted)
    }

    /// The test `index` of `tests` asked, where its `waiting` entry left it, else from its start.
    private func asking(_ index: Int, _ tests: [AskedTest], _ waiting: [Int: Waiting]) -> TrainingRun {
        let back = waiting[index]
        return TrainingRun(
            tests,
            current: index,
            wrongs: back?.wrongs ?? [],
            putBack: back?.putBack ?? [],
            typed: back?.typed,
            cuts: back?.cuts ?? 0,
            textChecked: back?.textChecked ?? false,
            warned: back?.warned ?? false,
            waiting: waiting
        )
    }

    /// Asks `test` in place of the test being asked, unanswered and not missed yet; its answer
    /// counts as the other's would. A right answer on its way to the next test is not replaced.
    public func replace(_ test: AskedTest) -> TrainingRun {
        if finished || pickedRight || looking != nil { return self }
        var tests = tests
        tests[current] = test
        var waiting = waiting
        waiting[current] = nil
        return TrainingRun(tests, current: current, waiting: waiting)
    }

    /// Looks back at the done test `index`, or comes back to the one being asked when `index` is
    /// it. A right answer on its way to the next test is not interrupted.
    public func lookAt(_ index: Int) -> TrainingRun {
        if finished || movesOn { return self }
        var next = self
        if index == current {
            next.looking = nil
        } else if (0..<current).contains(index) {
            next.looking = index
        } else {
            return self
        }
        return next
    }

    /// How long one test at `level` is worked on before the level below is offered; nil where
    /// time does not offer it.
    public static func timeToStepBack(_ level: PassageLevel) -> Int64? {
        switch level {
        case .four: 5 * minuteMs
        case .five: 10 * minuteMs
        case .one, .two, .three: nil
        }
    }

    /// A new order for what `test` offers, drawn by `random`: never the order it had, and the
    /// right option never where it stood, when there is more than one thing to move.
    public static func newOrder(_ test: AskedTest, _ random: SeededRandom) -> [Int] {
        let same = Array(0..<test.offered)
        if same.count < 2 { return same }
        while true {
            let order = same.shuffled(by: random)
            if order == same { continue }
            if test.gaps == nil && order.firstIndex(of: test.right) == test.right { continue }
            return order
        }
    }

    /// How many characters `after` holds that `before` did not, where the two differ.
    public static func insertedAtOnce(_ before: String, _ after: String) -> Int {
        let old = Array(before.utf16)
        let new = Array(after.utf16)
        var prefix = 0
        while prefix < old.count && prefix < new.count && old[prefix] == new[prefix] { prefix += 1 }
        var suffix = 0
        while suffix < old.count - prefix && suffix < new.count - prefix && old[old.count - 1 - suffix] == new[new.count - 1 - suffix] {
            suffix += 1
        }
        return new.count - prefix - suffix
    }
}
