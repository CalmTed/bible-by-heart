import Core
import UIKit

/// A training session: ✕ to leave, the progress in the middle and the bug at the top; under them
/// the test being asked: a chip with its level that opens the levels in a sheet, its prompt on top
/// and its answers at the bottom in thumb reach.
///
/// `plan` hands over the tests, on the main thread, the first time the screen is built. A right
/// answer fills with the gradient, the phone gives a short tap, and the next test slides in from
/// the right; after the last one `finished` runs with the session id. A wrong answer goes quiet
/// beside the right one, marked, and Continue moves it a little later in the session, its misses
/// and tries going with it, and slides the next test in; the last test left is asked again at
/// once. After the third miss, or a long while on a test at level 4 or 5, a quiet line steps the
/// passage back to the level below and asks it there. Another level picked in the levels' sheet
/// replaces the test being asked with a new one at it, the passage's own level kept. Each test
/// answered right goes to `store` with the errors made on the way, and so do a step back and the
/// session's end, finished or left, for the levels earned. A session of the passages
/// `passageIds` alone keeps them through a restart, and every session keeps where it stands:
/// `plan` hands the `saved` one over again, and the screen takes up its answers, words and tries
/// where they were. A test answered by an address opens the address picker in a sheet, its books
/// named as `interfaceLanguage` says for own text. A test answered by first words opens the
/// keyboard under its field. A tap on a done dot looks back at that test, its right answer
/// marked, sliding in from the left; its button, the current dot or back return to the test being
/// asked. ✕ or back asks first in a sheet, whose Leave runs `leave`. The bug runs `report`.
@MainActor
final class TrainingScreen: Screen {
    private let theme: () -> Theme
    private let clock: FrameClock
    private let strings: Strings
    private let interfaceLanguage: BookNameLanguage
    let passageIds: [String]
    private let plan: (_ onPlanned: @escaping (Result<TrainingPlan.Session, any Error>) -> Void) -> Void
    let finished: (_ sessionId: String) -> Void
    let leave: () -> Void
    private let store: (TrainingResults) -> Void
    let report: () -> Void

    /// The session; nil until its tests are planned.
    private(set) var run: TrainingRun?

    /// Where the session's tests come from, to ask one at another level; nil until planned.
    private var session: TrainingPlan.Session?

    /// The session saved before the screen was built again, until its tests are planned.
    private var restoring: SavedTraining?

    private var planning = false
    private var builtTheme: Theme?
    private var root: TrainingRoot?
    private var stage: UIView?
    private var progress: TrainingProgress?
    private var message: Label?
    private var page: TestPage?
    private var leaving: TestPage?
    private var topRow: UIView?
    private var bottom: NSLayoutConstraint?
    private var keyboardRoom: KeyboardRoom?
    private var keyboardHeight: CGFloat = 0

    /// The sheet open over the session, if any: the leave question, the levels or the address.
    private var sheet: Sheet?

    /// When the test being asked was first asked, on the clock that runs while the phone sleeps too.
    private var askedAt: Int64 = 0

    /// The tries at the test being asked so far, and when the one under way began, on the wall clock.
    private var tries: [TestTry] = []
    private var tryStartedAt: Int64 = 0

    /// Whether the session's end is stored already.
    private var ended = false

    /// Counts the waits for moving on and for offering the level below, so a wait that was
    /// called off does nothing when it is over.
    private var moveOnWait = 0
    private var stepBackWait = 0

    /// How far the next test has slid in, from the edge it came from (0) to its place (1).
    private lazy var slide = AnimatedValue(clock: clock, initial: 1, threshold: 0.001) { [weak self] _ in self?.applySlide() }

    /// The edge the sliding test comes from: 1 the right, -1 the left.
    private var slideFrom: CGFloat = 1

    init(
        kind: String,
        theme: @escaping () -> Theme,
        clock: FrameClock,
        strings: Strings,
        interfaceLanguage: BookNameLanguage,
        passageIds: [String],
        saved: SavedTraining?,
        plan: @escaping (_ onPlanned: @escaping (Result<TrainingPlan.Session, any Error>) -> Void) -> Void,
        finished: @escaping (_ sessionId: String) -> Void,
        leave: @escaping () -> Void,
        store: @escaping (TrainingResults) -> Void,
        report: @escaping () -> Void
    ) {
        self.theme = theme
        self.clock = clock
        self.strings = strings
        self.interfaceLanguage = interfaceLanguage
        self.passageIds = passageIds
        restoring = saved
        self.plan = plan
        self.finished = finished
        self.leave = leave
        self.store = store
        self.report = report
        super.init(kind: kind)
    }

    /// Back asks before leaving while there are tests to answer.
    override var stepsBackInside: Bool { run?.finished == false }

    override func stepBackInside() {
        if let sheet, sheet.isOpen {
            sheet.stepBack()
        } else if let run, run.looking != nil {
            lookAt(run.current)
        } else {
            askToLeave()
        }
    }

    override func parts() -> [UIView] { [topRow, stage].compactMap { $0 } }

    override func createView() -> UIView {
        let theme = theme()
        builtTheme = theme
        // The pages and the sheet belong to the view being replaced.
        page = nil
        leaving = nil
        sheet = nil
        let edge = CGFloat(Metrics.screenEdge)
        let root = TrainingRoot()
        self.root = root
        root.backgroundColor = theme.color(theme.palette.background)

        let progress = TrainingProgress(theme: theme, clock: clock, strings: strings) { [weak self] in self?.lookAt($0) }
        self.progress = progress
        let close = IconButton(
            clock: clock, icon: ArtworkView(CloseIcon.of(theme.palette.textSecond), theme: theme, height: IconButton.icon),
            description: strings("training_close")
        ) { [weak self] in
            guard let self else { return }
            if self.stepsBackInside { self.askToLeave() } else { self.leave() }
        }
        let bug = ReportButton(theme: theme, clock: clock, strings: strings) { [weak self] in self?.report() }
        let top = UIStackView(arrangedSubviews: [close, progress, bug])
        top.axis = .horizontal
        top.alignment = .center
        top.spacing = CGFloat(Metrics.spaceS)
        topRow = top

        let stage = TrainingStage()
        stage.clipsToBounds = true
        self.stage = stage
        let message = Label(theme: theme, style: .body, color: theme.palette.textSecond)
        message.textAlignment = .center
        message.isHidden = true
        self.message = message

        for view in [top, stage] as [UIView] {
            view.translatesAutoresizingMaskIntoConstraints = false
            root.addSubview(view)
        }
        message.translatesAutoresizingMaskIntoConstraints = false
        stage.addSubview(message)
        let size = CGFloat(IconButton.size)
        // The icons' own edges stand in line with the content's edge while their touch targets reach past it.
        let reach = CGFloat((IconButton.size - IconButton.icon) / 2)
        let bottom = stage.bottomAnchor.constraint(equalTo: root.bottomAnchor)
        self.bottom = bottom
        NSLayoutConstraint.activate([
            top.topAnchor.constraint(equalTo: root.safeAreaLayoutGuide.topAnchor, constant: CGFloat(TopInset.gap)),
            top.leadingAnchor.constraint(equalTo: root.leadingAnchor, constant: edge - reach),
            top.trailingAnchor.constraint(equalTo: root.trailingAnchor, constant: reach - edge),
            close.widthAnchor.constraint(equalToConstant: size),
            close.heightAnchor.constraint(equalToConstant: size),
            bug.widthAnchor.constraint(equalToConstant: size),
            bug.heightAnchor.constraint(equalToConstant: size),
            progress.heightAnchor.constraint(equalToConstant: size),
            stage.topAnchor.constraint(equalTo: top.bottomAnchor),
            stage.leadingAnchor.constraint(equalTo: root.leadingAnchor),
            stage.trailingAnchor.constraint(equalTo: root.trailingAnchor),
            bottom,
            message.centerYAnchor.constraint(equalTo: stage.centerYAnchor),
            message.leadingAnchor.constraint(equalTo: stage.leadingAnchor, constant: edge),
            message.trailingAnchor.constraint(equalTo: stage.trailingAnchor, constant: -edge),
        ])
        root.onSafeArea = { [weak self] in self?.fitBottom() }
        root.onWindow = { [weak self] inWindow in self?.inSight(inWindow) }
        // The answers stay above the home indicator and the keyboard.
        keyboardRoom = KeyboardRoom(root) { [weak self] height in
            self?.keyboardHeight = height
            self?.fitBottom()
        }
        fitBottom()

        if let run { show(run, slideFrom: 0) } else { load() }
        return root
    }

    override func save(into state: inout JsonObject) {
        state[Self.passageIdsKey] = .array(passageIds.map { .string($0) })
        let saved: SavedTraining?
        if let session, let run {
            let firstWords = page.flatMap { $0.index == run.current ? $0.firstWordsTyped : nil } ?? ""
            saved = SavedTraining.of(session.id, run, tries: tries, tryStartedAt: tryStartedAt, spent: spent(), firstWords: firstWords)
        } else {
            saved = restoring
        }
        if let saved { state[Self.savedKey] = .string(saved.encode()) }
    }

    /// The passages a saved session of chosen passages trains; empty for a session of a train mode.
    static func passageIds(_ state: JsonObject) -> [String] {
        guard case .array(let ids)? = state[passageIdsKey] else { return [] }
        return ids.compactMap { value -> String? in
            guard case .string(let id) = value else { return nil }
            return id
        }
    }

    /// The session saved in `state`, where it stood; nil when none was planned or it cannot be read.
    static func saved(_ state: JsonObject) -> SavedTraining? {
        guard case .string(let text)? = state[savedKey] else { return nil }
        return try? SavedTraining.decode(text)
    }

    private func load() {
        guard !planning else { return }
        planning = true
        plan { [weak self] planned in
            guard let self else { return }
            self.planning = false
            switch planned {
            case .success(let session): self.start(session)
            case .failure: self.showMessage("training_not_planned")
            }
        }
    }

    /// Takes up `session`, where the saved one stood when it is the same session.
    private func start(_ session: TrainingPlan.Session) {
        self.session = session
        let saved = restoring.flatMap { $0.sessionId == session.id ? $0 : nil }
        restoring = nil
        var run = TrainingRun(session.tests)
        if let saved {
            run = saved.run
            run.tests = session.tests
        }
        self.run = run
        askedAt = Self.elapsed() - (saved?.spent ?? 0)
        if let saved {
            tries = saved.tries
            tryStartedAt = saved.tryStartedAt
        } else {
            startTry()
        }
        if run.finished {
            showMessage("training_nothing")
        } else {
            show(run, slideFrom: 0)
            // The session's first test is read before it is answered: its answers arrive a moment after it.
            if saved == nil, let page { Entrance.inTurn(page.answering(), clock: clock, delayMs: Motion.answersAfterMs) }
        }
        if let saved {
            if let page, page.index == run.current { page.firstWordsTyped = saved.firstWords }
            // A right answer saved on its way to the next test moves on, as it would have.
            if run.pickedRight { waitToMoveOn() }
        }
    }

    private func showMessage(_ key: String) {
        message?.show(strings(key))
        message?.isHidden = false
    }

    /// Ends the stage above the home indicator, or above the keyboard while it is open.
    private func fitBottom() {
        guard let root else { return }
        bottom?.constant = -(max(root.safeAreaInsets.bottom, keyboardHeight) + CGFloat(BottomInset.gap))
    }

    /// The session moves on only in sight, so its end never replaces a screen opened over it; a
    /// right answer left in sight when the person went to another screen moves on once they are back.
    private func inSight(_ inWindow: Bool) {
        if inWindow {
            if run?.pickedRight == true { waitToMoveOn() }
            if let run { scheduleStepBack(run) }
        } else {
            moveOnWait += 1
            stepBackWait += 1
        }
    }

    /// Shows the test `run` stands at, sliding it in from the right when `slideFrom` is 1, from
    /// the left when it is -1, else in place.
    private func show(_ run: TrainingRun, slideFrom: CGFloat) {
        guard let stage, let theme = builtTheme, run.tests.indices.contains(run.shown) else { return }
        let test = run.tests[run.shown]
        progress?.show(done: run.current, total: run.tests.count, looking: run.looking)
        scheduleStepBack(run)
        if let old = page, old.index == run.shown, old.test == test {
            old.render(run)
            return
        }
        let next = TestPage(screen: self, theme: theme, test: test, index: run.shown, lookingBack: run.looking != nil)
        next.render(run)
        leaving?.removeFromSuperview()
        leaving = nil
        let old = page
        page = next
        stage.addSubview(next)
        stage.setNeedsLayout()
        stage.layoutIfNeeded()
        if !next.typing { hideKeyboard() }
        if let old, slideFrom != 0, stage.bounds.width > 0 {
            leaving = old
            self.slideFrom = slideFrom
            slide.snapTo(0)
            slide.animateTo(1, spring: Motion.move) { [weak self] in
                self?.leaving?.removeFromSuperview()
                self?.leaving = nil
            }
        } else {
            old?.removeFromSuperview()
            slide.snapTo(1)
            applySlide()
        }
    }

    private func applySlide() {
        guard let width = stage?.bounds.width else { return }
        let t = CGFloat(slide.value)
        page?.transform = CGAffineTransform(translationX: slideFrom * (1 - t) * width, y: 0)
        leaving?.transform = CGAffineTransform(translationX: -slideFrom * t * width, y: 0)
    }

    fileprivate func pick(_ answer: Answer) {
        guard let run else { return }
        settle(run.pick(answer))
    }

    /// How long the test being asked has been asked, in milliseconds.
    private func spent() -> Int64 { Self.elapsed() - askedAt }

    /// How long a step back is offered after, as `spent` counts, for the test being asked.
    fileprivate var spentNow: Int64 { spent() }

    /// Renders the test again when its time offers the level below, if it has not yet.
    private func scheduleStepBack(_ run: TrainingRun) {
        stepBackWait += 1
        guard let level = run.test?.level, let after = TrainingRun.timeToStepBack(level) else { return }
        let left = after - spent()
        guard left > 0 else { return }
        let wait = stepBackWait
        Later.run(afterMs: left) { [weak self] in
            guard let self, self.stepBackWait == wait, let run = self.run else { return }
            self.page?.render(run)
        }
    }

    /// Moves the session on to `picked`, after an answer.
    private func settle(_ picked: TrainingRun) {
        guard let run, picked != run else { return }
        self.run = picked
        if run.picked == nil && picked.picked != nil { endTry() }
        if picked.pickedRight { recordDone(picked) }
        page?.render(picked)
        if picked.pickedRight {
            UINotificationFeedbackGenerator().notificationOccurred(.success)
            waitToMoveOn()
        } else if picked.pickedWrong {
            // The keyboard stays through a right answer's pause, as the next test may want it too.
            hideKeyboard()
        }
    }

    /// Moves on after a right answer has been in sight a moment.
    private func waitToMoveOn() {
        moveOnWait += 1
        let wait = moveOnWait
        Later.run(afterMs: Self.rightPauseMs) { [weak self] in
            guard let self, self.moveOnWait == wait, self.root?.window != nil else { return }
            self.advance()
        }
    }

    fileprivate func hideKeyboard() {
        root?.endEditing(true)
    }

    /// Moves on after an answer: to the next test, a missed one moved later, the same one again, or the end.
    fileprivate func advance() {
        guard let run else { return }
        let next = run.next(tries: tries, spent: spent())
        guard next != run else { return }
        self.run = next
        // The last test left, missed, is the same test asked again: its tries and time go on.
        let another = next.current != run.current || run.current < run.tests.count - 1
        if another {
            // A test coming back takes up the tries and time it had before it was moved later.
            let back = next.waiting[next.current]
            askedAt = Self.elapsed() - (back?.spent ?? 0)
            tries = back?.tries ?? []
        }
        startTry()
        if next.finished {
            end()
            if let session { finished(session.id) }
        } else {
            show(next, slideFrom: another ? 1 : 0)
        }
    }

    /// Looks back at the done test `index`, or comes back to the one being asked when `index` is it.
    fileprivate func lookAt(_ index: Int) {
        guard let run else { return }
        let next = run.lookAt(index)
        guard next != run else { return }
        self.run = next
        show(next, slideFrom: next.shown < run.shown ? -1 : 1)
    }

    private func askToLeave() {
        open { [weak self] theme in
            guard let self else { return nil }
            return LeaveSheet(theme: theme, clock: self.clock, strings: self.strings) { [weak self] in
                self?.end()
                self?.leave()
            }
        }
    }

    private func startTry() {
        tryStartedAt = Storage.systemClock()
    }

    private func endTry() {
        tries.append(TestTry(startedAt: tryStartedAt, finishedAt: Storage.systemClock()))
    }

    /// Stores the test `run` has just answered right, with the errors made on the way.
    private func recordDone(_ run: TrainingRun) {
        guard let session, let test = run.test else { return }
        store(.done(TestRecord.of(RecordId.random(), session.id, test, run.wrongs, tries)))
    }

    /// Stores the session's end once, with the passages of the tests done in it.
    private func end() {
        guard let run, !ended else { return }
        ended = true
        let trained = Set(run.tests.prefix(run.current).map(\.planned.passageId))
        if !trained.isEmpty { store(.ended(passageIds: trained)) }
    }

    /// Steps the passage of the test being asked back to `level`: the test goes into the history
    /// with the step, the passage is asked there from now on, its later tests in the session too,
    /// and a new test at it slides in.
    fileprivate func stepBack(to level: PassageLevel) {
        guard let run, let test = run.test, let session else { return }
        let passage = SessionLevels.stepBack(test.standing.passage, level)
        guard let asked = try? session.steppedBack(passage) else { return }
        let replaced = run.replace(asked)
        guard replaced != run else { return }
        let stepped = Set(replaced.tests.indices.filter { $0 > replaced.current && replaced.tests[$0].planned.passageId == passage.id })
        var next = replaced
        for i in stepped {
            if let later = try? session.steppedBack(passage) { next.tests[i] = later }
        }
        // A later test stepped back is a new one: a missed one waiting there no longer comes back.
        next.waiting = replaced.waiting.filter { !stepped.contains($0.key) }
        if run.picked == nil { endTry() }
        store(.steppedBack(entry: TestRecord.of(RecordId.random(), session.id, test, run.wrongs, tries, steppedBack: true), passage: passage))
        self.run = next
        askedAt = Self.elapsed()
        tries = []
        startTry()
        show(next, slideFrom: 1)
    }

    fileprivate func showLevels(_ test: AskedTest) {
        let developerMode = session?.developerMode == true
        open { [weak self] theme in
            guard let self else { return nil }
            return LevelSheet(
                theme: theme, clock: self.clock, strings: self.strings, test: test,
                pickable: Core.LevelSheet.pickable(test, developerMode: developerMode)
            ) { [weak self] level in self?.ask(at: level) }
        }
    }

    /// Asks the test being asked again as a new test at `level`, sliding it in from the right.
    private func ask(at level: PassageLevel) {
        guard let run, let test = run.test, let session, let again = try? session.again(test, level) else { return }
        let next = run.replace(again)
        guard next != run else { return }
        self.run = next
        askedAt = Self.elapsed()
        tries = []
        startTry()
        show(next, slideFrom: 1)
    }

    fileprivate func pickPlace(_ place: AskedTest.Place) {
        let interfaceLanguage = interfaceLanguage
        open { [weak self] theme in
            guard let self else { return nil }
            return AddressSheet(theme: theme, clock: self.clock, strings: self.strings, place: place, interfaceLanguage: interfaceLanguage) {
                [weak self] address in self?.pick(.at(address))
            }
        }
    }

    /// Opens the sheet `make` builds, unless one is open already.
    private func open(_ make: (Theme) -> Sheet?) {
        guard let root, let theme = builtTheme else { return }
        if let sheet, sheet.isOpen { return }
        hideKeyboard()
        guard let made = make(theme) else { return }
        sheet = made
        made.show(in: root)
    }

    /// How long a right answer stays in sight before the next test comes in.
    private static let rightPauseMs: Int64 = 450

    private static let passageIdsKey = "passage_ids"
    private static let savedKey = "saved"

    /// Milliseconds on the clock that keeps running while the phone sleeps.
    private static func elapsed() -> Int64 {
        Int64(clock_gettime_nsec_np(CLOCK_MONOTONIC) / 1_000_000)
    }

    /// The answers' scroll keeps to this share of the screen's height.
    fileprivate static let answersShare: CGFloat = 0.5

    /// The least room, in points, the prompt keeps above the answers to choose from: an address in its card.
    fileprivate static let promptLeast: CGFloat = 96

    /// Above and below the level chip's text, in points: a slim pill that leaves the room to the test.
    fileprivate static let chipPadding: CGFloat = 6
}

extension Sheet {
    /// Whether the sheet is on the screen and not on its way out.
    fileprivate var isOpen: Bool { superview != nil && !isClosing }
}

/// The screen's view: tells when it comes into or leaves the window and when its safe area changes.
@MainActor
private final class TrainingRoot: UIView {
    var onWindow: (Bool) -> Void = { _ in }
    var onSafeArea: () -> Void = {}

    override func didMoveToWindow() {
        super.didMoveToWindow()
        onWindow(window != nil)
    }

    override func safeAreaInsetsDidChange() {
        super.safeAreaInsetsDidChange()
        onSafeArea()
    }
}

/// Where the tests stand: each fills it, moved sideways only by its transform.
@MainActor
private final class TrainingStage: UIView {
    override func layoutSubviews() {
        super.layoutSubviews()
        for case let page as TestPage in subviews {
            page.bounds = bounds
            page.center = CGPoint(x: bounds.midX, y: bounds.midY)
        }
    }
}

/// One test: the level chip, the question, the prompt in a card, then the answers and Continue.
/// Scripture is set in its own style wherever it stands: in the card, or in the answers when they
/// are passages' text and the card holds the address. A test answered by an address has one
/// button to pick it instead of answers; a test answered by first words has the address large on
/// top and a field at the bottom, right above the keyboard, with the passages found rising over
/// it, the typed part in bold amber. Once answered, the right answer shows where the answers
/// would, and a wrong one stands crossed out under it. A done test `lookingBack` at shows its
/// right answer and a button back to the test being asked, and nothing in it can be picked.
@MainActor
private final class TestPage: UIView {
    let test: AskedTest
    let index: Int
    private let lookingBack: Bool
    private weak var screen: TrainingScreen?
    private let theme: Theme
    private let strings: Strings

    private let column = UIStackView()
    private let caption: Label
    private var options: [AnswerOption] = []
    private let wrongPick: AnswerOption
    private var pickPlace: Button?
    private var wordsField: Input?
    private var found: [FirstWords.Found] = []
    private var foundOptions: [AnswerOption] = []
    private let nextButton: Button
    private var stepBackLink: UIView?

    /// How many of the column's views, from the top, ask the test; the rest answer it.
    private var asked = 0

    init(screen: TrainingScreen, theme: Theme, test: AskedTest, index: Int, lookingBack: Bool) {
        self.screen = screen
        self.theme = theme
        self.test = test
        self.index = index
        self.lookingBack = lookingBack
        let strings = screen.stringsForPages
        self.strings = strings
        let clock = screen.clockForPages
        let scriptureAnswers = test.choosesText || test.firstWords != nil
        let answerStyle: TextStyle = scriptureAnswers ? .scriptureCard : .button
        let answerAlignment: NSTextAlignment = test.firstWords != nil ? .natural : .center
        caption = Label(theme: theme, style: .caption, color: theme.palette.textSecond)
        wrongPick = AnswerOption(theme: theme, clock: clock, text: "", style: answerStyle, alignment: answerAlignment)
        wrongPick.isEnabled = false
        nextButton = Button(theme: theme, clock: clock, title: strings(lookingBack ? "training_back_to_test" : "training_continue")) { [weak screen] in
            guard let screen else { return }
            if lookingBack {
                if let run = screen.run { screen.lookAt(run.current) }
            } else {
                screen.advance()
            }
        }
        super.init(frame: .zero)
        backgroundColor = theme.color(theme.palette.background)

        column.axis = .vertical
        column.translatesAutoresizingMaskIntoConstraints = false
        addSubview(column)
        let edge = CGFloat(Metrics.screenEdge)
        NSLayoutConstraint.activate([
            column.topAnchor.constraint(equalTo: topAnchor, constant: CGFloat(Metrics.spaceM)),
            column.bottomAnchor.constraint(equalTo: bottomAnchor),
            column.leadingAnchor.constraint(equalTo: leadingAnchor, constant: edge),
            column.trailingAnchor.constraint(equalTo: trailingAnchor, constant: -edge),
        ])

        add(levelChip(clock), gap: 0)
        caption.show(strings(test.firstWords != nil ? "training_how_it_begins" : test.choosesText ? "training_which_text" : "training_where_written"))
        add(caption, gap: Metrics.spaceXL)
        add(room(clock, answerStyle, answerAlignment), gap: Metrics.spaceS)
        asked = column.arrangedSubviews.count

        let choosing = test.choosing
        options = test.options.enumerated().map { i, text in
            AnswerOption(theme: theme, clock: clock, text: text, style: answerStyle, alignment: answerAlignment) { [weak screen] in
                if choosing { screen?.pick(.option(i)) }
            }
        }
        if options.isEmpty {
            if !choosing { add(wrongPick, gap: Metrics.spaceS) }
        } else {
            let answers = UIStackView(arrangedSubviews: options)
            answers.axis = .vertical
            answers.spacing = CGFloat(Metrics.spaceS)
            if !choosing { answers.addArrangedSubview(wrongPick) }
            add(CappedScrollView(content: answers, cap: TrainingScreen.answersShare), gap: Metrics.spaceM)
        }
        if let place = test.place {
            let button = Button(theme: theme, clock: clock, title: strings("training_pick_address")) { [weak screen] in screen?.pickPlace(place) }
            pickPlace = button
            add(button, gap: Metrics.spaceM)
        }
        if test.firstWords != nil {
            let field = Input(theme: theme, hint: strings("training_first_words"))
            field.accessibilityLabel = strings("training_first_words")
            field.returnKeyType = .done
            field.autocorrectionType = .no
            field.addAction(UIAction { [weak self, weak field] _ in self?.showFound(field?.text ?? "") }, for: .editingChanged)
            field.addAction(UIAction { _ in }, for: .editingDidEndOnExit)
            wordsField = field
            add(field, gap: Metrics.spaceL)
        }
        add(nextButton, gap: Metrics.spaceL)
    }

    required init?(coder: NSCoder) { nil }

    /// The first words typed in the field of a test answered by them; empty for any other test.
    var firstWordsTyped: String {
        get { wordsField?.text ?? "" }
        set {
            wordsField?.text = newValue
            showFound(newValue)
        }
    }

    /// The parts in sight that answer the test, below the ones that ask it, from the top.
    func answering() -> [UIView] { column.arrangedSubviews.dropFirst(asked).filter { !$0.isHidden } }

    /// Whether the field is open for typing: the keyboard belongs to this page.
    var typing: Bool { wordsField?.isHidden == false }

    /// The level chip: it opens the levels in a sheet; on a done test its place stays, so the
    /// page lines up with the others, but it is not there.
    private func levelChip(_ clock: FrameClock) -> UIView {
        let chip = LevelChip(theme: theme, clock: clock, text: strings.format("training_level_chip", test.level.number)) { [weak self] in
            guard let self, let screen = self.screen, screen.run?.pickedRight != true else { return }
            // After a right answer the next test is on its way in: the levels of this one are no longer asked.
            screen.showLevels(self.test)
        }
        chip.accessibilityLabel = strings.format("training_level_change", test.level.number)
        chip.alpha = lookingBack ? 0 : 1
        chip.isUserInteractionEnabled = !lookingBack
        chip.isAccessibilityElement = !lookingBack
        let row = UIStackView(arrangedSubviews: [chip])
        row.axis = .vertical
        row.alignment = .leading
        return row
    }

    /// The prompt in a card, or the address large with the passages found by first words rising
    /// over it; it takes the room the answers leave, at least `TrainingScreen.promptLeast`.
    private func room(_ clock: FrameClock, _ answerStyle: TextStyle, _ answerAlignment: NSTextAlignment) -> UIView {
        let prompt: UIView
        if test.firstWords != nil {
            prompt = Label(theme: theme, style: .addressLarge, text: test.prompt)
        } else {
            let card = Card(theme: theme)
            card.addArrangedSubview(Label(theme: theme, style: test.choosesText ? .heading : .scripture, text: test.prompt))
            prompt = card
        }
        let scroll = UIScrollView()
        scroll.showsVerticalScrollIndicator = false
        prompt.translatesAutoresizingMaskIntoConstraints = false
        scroll.addSubview(prompt)
        let room = UIView()
        scroll.translatesAutoresizingMaskIntoConstraints = false
        room.addSubview(scroll)
        NSLayoutConstraint.activate([
            prompt.topAnchor.constraint(equalTo: scroll.contentLayoutGuide.topAnchor),
            prompt.bottomAnchor.constraint(equalTo: scroll.contentLayoutGuide.bottomAnchor),
            prompt.leadingAnchor.constraint(equalTo: scroll.contentLayoutGuide.leadingAnchor),
            prompt.trailingAnchor.constraint(equalTo: scroll.contentLayoutGuide.trailingAnchor),
            prompt.widthAnchor.constraint(equalTo: scroll.frameLayoutGuide.widthAnchor),
            scroll.topAnchor.constraint(equalTo: room.topAnchor),
            scroll.bottomAnchor.constraint(equalTo: room.bottomAnchor),
            scroll.leadingAnchor.constraint(equalTo: room.leadingAnchor),
            scroll.trailingAnchor.constraint(equalTo: room.trailingAnchor),
            room.heightAnchor.constraint(greaterThanOrEqualToConstant: TrainingScreen.promptLeast),
        ])
        room.setContentHuggingPriority(.init(1), for: .vertical)
        room.setContentCompressionResistancePriority(.required, for: .vertical)
        if test.firstWords != nil {
            // The passages found rise into the room under the address and scroll there when it is
            // short, so the field stays in sight.
            foundOptions = (0..<FirstWords.shownCount).map { i in
                let option = AnswerOption(theme: theme, clock: clock, text: "", style: answerStyle, alignment: answerAlignment) { [weak self] in
                    guard let self, i < self.found.count else { return }
                    self.pickFound(self.found[i])
                }
                option.isHidden = true
                return option
            }
            let column = UIStackView(arrangedSubviews: foundOptions)
            column.axis = .vertical
            column.spacing = CGFloat(Metrics.spaceS)
            let foundScroll = CappedScrollView(content: column, cap: 1)
            foundScroll.backgroundColor = theme.color(theme.palette.background)
            foundScroll.translatesAutoresizingMaskIntoConstraints = false
            room.addSubview(foundScroll)
            NSLayoutConstraint.activate([
                foundScroll.bottomAnchor.constraint(equalTo: room.bottomAnchor),
                foundScroll.leadingAnchor.constraint(equalTo: room.leadingAnchor),
                foundScroll.trailingAnchor.constraint(equalTo: room.trailingAnchor),
                foundScroll.topAnchor.constraint(greaterThanOrEqualTo: room.topAnchor),
            ])
        }
        return room
    }

    /// Adds `view` to the column, `gap` points below the view before it.
    private func add(_ view: UIView, gap: Float) {
        if let last = column.arrangedSubviews.last { column.setCustomSpacing(CGFloat(gap), after: last) }
        column.addArrangedSubview(view)
    }

    /// Marks the answers for the answer `run` holds, if any, and offers the level below when it
    /// does. A test looked back at shows its right answer.
    func render(_ run: TrainingRun) {
        let shown = lookingBack ? nil : run.picked
        let wrong = shown.map { !test.isRight($0) } ?? false
        if test.choosing {
            var shownPick: Int?
            if lookingBack {
                shownPick = test.right
            } else if case .option(let index)? = shown {
                shownPick = index
            }
            for (i, option) in options.enumerated() {
                option.show(AnswerOption.Mark.of(i, picked: shownPick, right: test.right))
                option.isEnabled = shownPick == nil
            }
            // On a short screen the answers scroll: the right one is brought into sight once marked.
            if shownPick != nil, options.indices.contains(test.right) { bringIntoSight(options[test.right]) }
        } else {
            let answered = (shown != nil && !(wrong && shown?.fills == true)) || lookingBack
            for option in options {
                option.isEnabled = false
                option.show(shown != nil && !wrong ? .pickedRight : .shownRight)
                option.isHidden = !answered
            }
            let wrongText = wrong ? self.wrongText(shown) : ""
            wrongPick.show(wrongText)
            wrongPick.show(.pickedWrong)
            wrongPick.isHidden = wrongText.isEmpty
            pickPlace?.isHidden = answered || run.filling
            if let field = wordsField {
                field.isHidden = answered
                if answered { showFound("") } else { openKeyboard(field) }
            }
        }
        nextButton.isHidden = !(wrong || lookingBack)
        showStepBack(lookingBack ? nil : screen.flatMap { run.stepBack($0.spentNow) })
    }

    /// Offers the level `lower` in a quiet line under Continue; none hides the line.
    private func showStepBack(_ lower: PassageLevel?) {
        stepBackLink?.removeFromSuperview()
        stepBackLink = nil
        guard let lower, let screen else { return }
        let link = TextLink(theme: theme, clock: screen.clockForPages, title: strings.format("training_step_back", lower.number)) { [weak screen] in
            screen?.stepBack(to: lower)
        }
        let row = UIStackView(arrangedSubviews: [link])
        row.axis = .vertical
        row.alignment = .center
        stepBackLink = row
        add(row, gap: 0)
    }

    private func bringIntoSight(_ option: UIView) {
        DispatchQueue.main.async {
            guard let scroll = option.superview?.superview as? UIScrollView else { return }
            scroll.scrollRectToVisible(option.convert(option.bounds, to: scroll), animated: false)
        }
    }

    /// How a wrong `answer` is shown, crossed out under the right one.
    private func wrongText(_ answer: Answer?) -> String {
        switch answer {
        case .at(let address)?: test.place.map { address.format($0.language) } ?? ""
        case .found(let passageId)?: test.firstWords?.textOf(passageId).map { FirstWords.shown($0) } ?? ""
        default: ""
        }
    }

    /// Raises the passages that start with `typed` over the field, the typed part in bold amber.
    private func showFound(_ typed: String) {
        guard let words = test.firstWords else { return }
        found = typed.isEmpty ? [] : words.found(typed)
        for (i, option) in foundOptions.enumerated() {
            if i < found.count {
                option.show(FirstWords.shown(found[i].text, typed: typed), marked: typed.utf16.count)
                option.isHidden = false
            } else {
                option.isHidden = true
            }
        }
    }

    /// Answers with the passage `passage`; the field starts empty when the test is asked again.
    private func pickFound(_ passage: FirstWords.Found) {
        wordsField?.text = ""
        screen?.pick(.found(passageId: passage.passageId))
    }

    /// Opens the keyboard for `field` once it is on the screen, on a page still on its way in
    /// once it is there.
    private func openKeyboard(_ field: Input) {
        DispatchQueue.main.async { [weak self, weak field] in
            guard let self, let field, field.window != nil, !field.isHidden, self.screen?.isShowing(self) == true else { return }
            field.becomeFirstResponder()
        }
    }
}

extension TrainingScreen {
    fileprivate var stringsForPages: Strings { strings }
    fileprivate var clockForPages: FrameClock { clock }

    /// Whether `page` is the test in sight.
    fileprivate func isShowing(_ page: UIView) -> Bool { self.page === page }
}

/// The slim accent pill with the test's level that opens the levels: overline text inside the
/// gradient outline.
@MainActor
private final class LevelChip: PressControl {
    private let label = UILabel()
    private let ring: CAGradientLayer
    private let inside: CALayer

    init(theme: Theme, clock: FrameClock, text: String, onPress: @escaping () -> Void) {
        let outline = theme.gradientOutline(radius: Metrics.cornerPill)
        ring = outline.ring
        inside = outline.inside
        super.init(clock: clock, onPress: onPress)
        layer.addSublayer(ring)
        // The pill sits on the screen's background, so its inside is that color.
        inside.backgroundColor = theme.color(theme.palette.background).cgColor
        theme.style(label, text, .overline, color: theme.palette.accent)
        label.isAccessibilityElement = false
        addSubview(label)
    }

    required init?(coder: NSCoder) { nil }

    override var intrinsicContentSize: CGSize {
        let text = label.sizeThatFits(CGSize(width: CGFloat.greatestFiniteMagnitude, height: .greatestFiniteMagnitude))
        return CGSize(width: text.width + 2 * CGFloat(Metrics.spaceM), height: text.height + 2 * TrainingScreen.chipPadding)
    }

    override func layoutSubviews() {
        super.layoutSubviews()
        label.frame = bounds.insetBy(dx: CGFloat(Metrics.spaceM), dy: TrainingScreen.chipPadding)
        CATransaction.begin()
        CATransaction.setDisableActions(true)
        ring.frame = bounds
        ring.cornerRadius = bounds.height / 2
        let outline = CGFloat(Metrics.outline)
        inside.frame = bounds.insetBy(dx: outline, dy: outline)
        inside.cornerRadius = bounds.height / 2 - outline
        CATransaction.commit()
    }
}
