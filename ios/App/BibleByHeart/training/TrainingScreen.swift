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
/// `plan` hands the `saved` one over again, and the screen takes up its answers, words, text and
/// tries where they were. A test answered by an address opens the address picker in a sheet, its books
/// named as `interfaceLanguage` says for own text. A test answered by first words opens the
/// keyboard under its field, and so does one answered by typing the passage, with a row of the
/// passage's words to take above the keyboard. A tap on a done dot looks back at that test, its
/// right answer marked, sliding in from the left; its button, the current dot or back return to
/// the test being asked. A sideways drag moves the test in sight under the finger with the one
/// beside it: to the right the test before, to the left the next one while looking back; released
/// past half the way, or flicked, it settles there. ✕ or back asks first in a sheet, whose Leave
/// runs `leave`. The bug runs `report`.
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

    /// The screen opened and no test was there yet to let its answers arrive.
    private var opens = false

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

    /// How far a sideways drag has moved the test in sight, in points: to the right toward the test before it.
    private lazy var swipe = AnimatedValue(clock: clock, initial: 0, threshold: 0.5) { [weak self] _ in self?.applySwipe() }

    /// Where the drag stood when the finger took it.
    private var swipeStart: Float = 0

    /// The test the drag uncovers beside the one in sight, and its side: -1 the one before, 1 the one after.
    private var peek: TestPage?
    private var peekSide = 0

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
        // A drag under way belongs to the view being replaced.
        swipe.stop()
        peek = nil
        peekSide = 0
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
        stage.mayDrag = { [weak self] point in self?.mayDrag(point) == true }
        stage.onDrag = { [weak self] drag in self?.dragged(drag) }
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
            if opens { answersArrive() }
        }
        if let saved {
            if let page, page.index == run.current { page.firstWordsTyped = saved.firstWords }
            // A right answer saved on its way to the next test moves on, as it would have.
            if run.movesOn { waitToMoveOn() }
        }
    }

    override func opened() {
        if page == nil { opens = true } else { answersArrive() }
    }

    /// The test in sight is read before it is answered: its answers arrive a moment after it.
    private func answersArrive() {
        opens = false
        guard let page, run?.pickedRight != true else { return }
        Entrance.inTurn(page.answering(), clock: clock, delayMs: Motion.answersAfterMs)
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
            if run?.movesOn == true { waitToMoveOn() }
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
        swipe.snapTo(0)
        dropPeek()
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

    /// Whether a drag may move the tests sideways from `point`, in the window: nothing settling, no
    /// right answer on its way, and not on the row of words, which scrolls sideways itself.
    private func mayDrag(_ point: CGPoint) -> Bool {
        guard let run, !run.finished, !run.movesOn, !slide.isAnimating else { return false }
        return page?.scrollsSideways(point) != true
    }

    private func dragged(_ drag: UIPanGestureRecognizer) {
        switch drag.state {
        case .began:
            swipe.stop()
            swipeStart = swipe.value
        case .changed:
            swipe.snapTo(swipeStart + Float(drag.translation(in: drag.view).x))
        case .ended, .cancelled, .failed:
            releaseSwipe(velocity: drag.state == .ended ? Float(drag.velocity(in: drag.view).x) : 0)
        default:
            break
        }
    }

    /// The test beside the one in sight on `side`, -1 before and 1 after, if it can be shown from here.
    private func besideShown(_ run: TrainingRun, _ side: Int) -> Int? {
        let beside = run.shown + side
        return side != 0 && run.lookAt(beside) != run ? beside : nil
    }

    /// Places the test in sight where the drag has moved it, and the one it uncovers beside it,
    /// built on its first frame in sight. With none on that side, the test moves a third as far.
    private func applySwipe() {
        guard let stage, let page, let run, let theme = builtTheme else { return }
        let moved = swipe.value
        let side = moved > 0 ? -1 : moved < 0 ? 1 : 0
        if side != peekSide { dropPeek() }
        if peek == nil, let beside = besideShown(run, side) {
            let built = TestPage(screen: self, theme: theme, test: run.tests[beside], index: beside, lookingBack: beside != run.current)
            built.render(run)
            stage.addSubview(built)
            stage.setNeedsLayout()
            stage.layoutIfNeeded()
            peek = built
            peekSide = side
        }
        let shownAt = CGFloat(peek == nil ? moved / Motion.dragResistance : moved)
        page.transform = CGAffineTransform(translationX: shownAt, y: 0)
        peek?.transform = CGAffineTransform(translationX: shownAt + CGFloat(peekSide) * stage.bounds.width, y: 0)
    }

    /// Removes the test a drag uncovered, if any.
    private func dropPeek() {
        peek?.removeFromSuperview()
        peek = nil
        peekSide = 0
    }

    /// Ends a sideways drag let go at `velocity`: past half the way, or flicked there, the test
    /// uncovered settles in sight; else the one in sight settles back.
    private func releaseSwipe(velocity: Float) {
        guard let stage else { return }
        let width = Float(stage.bounds.width)
        let moved = swipe.value
        let next = peek.flatMap { run?.lookAt($0.index) }
        guard let peek, let run, let next, next != run, TrainingSwipe.settlesBeside(moved, velocity: velocity, width: width) else {
            swipe.animateTo(0, spring: Motion.move, startVelocity: velocity) { [weak self] in self?.dropPeek() }
            return
        }
        self.run = next
        progress?.show(done: next.current, total: next.tests.count, looking: next.looking)
        scheduleStepBack(next)
        leaving?.removeFromSuperview()
        leaving = page
        page = peek
        self.peek = nil
        slideFrom = CGFloat(peekSide)
        peekSide = 0
        swipe.snapTo(0)
        peek.render(next)
        if peek.typing { peek.openField() } else { hideKeyboard() }
        slide.snapTo(abs(moved) / width)
        applySlide()
        slide.animateTo(1, spring: Motion.move, startVelocity: -Float(slideFrom) * velocity / width) { [weak self] in
            self?.leaving?.removeFromSuperview()
            self?.leaving = nil
        }
    }

    fileprivate func pick(_ answer: Answer) {
        guard let run else { return }
        settle(run.pick(answer))
    }

    /// Puts `text` in the field of the test being asked, as the person typed it.
    fileprivate func keyIn(_ text: String) {
        guard let run else { return }
        settle(run.keyIn(text))
    }

    /// Checks the text typed in the test being asked.
    fileprivate func check() {
        guard let run else { return }
        settle(run.check())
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

    /// Moves the session on to `picked`, after an answer or a change to what is typed.
    private func settle(_ picked: TrainingRun) {
        guard let run, picked != run else { return }
        self.run = picked
        if run.picked == nil && picked.picked != nil { endTry() }
        if picked.pickedRight { recordDone(picked) }
        page?.render(picked)
        if picked.pickedRight {
            UINotificationFeedbackGenerator().notificationOccurred(.success)
        }
        if picked.movesOn {
            waitToMoveOn()
        } else if picked.pickedWrong || picked.waits {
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
        if !run.trained.isEmpty { store(.ended(passageIds: run.trained)) }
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
        store(
            .steppedBack(entry: TestRecord.of(RecordId.random(), session.id, test, run.wrongs, tries, steppedBack: true), passage: passage))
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
            return AddressSheet(theme: theme, clock: self.clock, strings: self.strings, place: place, interfaceLanguage: interfaceLanguage)
            {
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

    /// The most of the screen's height the bank of missing words takes before it scrolls.
    fileprivate static let bankShare: CGFloat = 0.4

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

/// Where the tests stand: each fills it, moved sideways only by its transform. A drag more
/// sideways than up or down, starting where `mayDrag` allows, goes to `onDrag`.
@MainActor
private final class TrainingStage: UIView, UIGestureRecognizerDelegate {
    var mayDrag: (CGPoint) -> Bool = { _ in false }
    var onDrag: (UIPanGestureRecognizer) -> Void = { _ in }
    private let pan = UIPanGestureRecognizer()

    override init(frame: CGRect) {
        super.init(frame: frame)
        pan.delegate = self
        pan.addTarget(self, action: #selector(dragged(_:)))
        addGestureRecognizer(pan)
    }

    required init?(coder: NSCoder) { nil }

    @objc private func dragged(_ recognizer: UIPanGestureRecognizer) { onDrag(recognizer) }

    override func gestureRecognizerShouldBegin(_ recognizer: UIGestureRecognizer) -> Bool {
        guard recognizer === pan else { return super.gestureRecognizerShouldBegin(recognizer) }
        let velocity = pan.velocity(in: self)
        // Where the finger came down, not where it has moved to by now.
        let at = pan.location(in: self)
        let moved = pan.translation(in: self)
        return abs(velocity.x) > abs(velocity.y) && mayDrag(convert(CGPoint(x: at.x - moved.x, y: at.y - moved.y), to: nil))
    }

    /// The back swipe from the screen's edge goes first: the tests move only once it is not one.
    func gestureRecognizer(_ recognizer: UIGestureRecognizer, shouldRequireFailureOf other: UIGestureRecognizer) -> Bool {
        recognizer === pan && other is UIScreenEdgePanGestureRecognizer
    }

    /// A test's own scrolling waits until the drag is known not to be sideways.
    func gestureRecognizer(_ recognizer: UIGestureRecognizer, shouldBeRequiredToFailBy other: UIGestureRecognizer) -> Bool {
        recognizer === pan && other.view is UIScrollView && other.view?.isDescendant(of: self) == true
    }

    override func layoutSubviews() {
        super.layoutSubviews()
        for case let page as TestPage in subviews {
            page.bounds = bounds
            page.center = CGPoint(x: bounds.midX, y: bounds.midY)
        }
    }
}

/// One test: the level chip, the question, the prompt in a card, then the answers, the calm line
/// and Continue. Scripture is set in its own style wherever it stands: in the card, or in the
/// answers when they are passages' text and the card holds the address. A test answered by an
/// address has one button to pick it instead of answers; a test answered by first words has the
/// address large on top and a field at the bottom, right above the keyboard, with the passages
/// found rising over it, the typed part in bold amber. A test with gaps has the bank of its
/// missing words under the card: a right word flies from its chip into its gap, a wrong one is
/// crossed out and the right one ringed in the gap. A test answered by typing the passage has its
/// address large on top, unless the address is asked after the text, and the field under it, the
/// row of words to take at the bottom; once typed, the text settles from the field into the card,
/// and a wrong word taken shows the text up to it there, the right word ringed. Once answered,
/// the right answer shows where the answers would, and a wrong one stands crossed out under it.
/// Once a test is done, the whole text of its passage stands above the answers, whatever part was
/// asked (see `WholeText`), the rest of it quiet beside that part; a long text scrolls there.
/// A done test `lookingBack` at shows its right answer and a button back to the test being
/// asked, and nothing in it can be picked.
@MainActor
private final class TestPage: UIView {
    let test: AskedTest
    let index: Int
    private let lookingBack: Bool
    private weak var screen: TrainingScreen?
    private let theme: Theme
    private let strings: Strings
    private let clock: FrameClock

    private let column = UIStackView()
    private let caption: Label
    private let promptText: PromptText
    private let promptScroll = UIScrollView()

    /// Under an address that asks for the text: the whole text in a card, once the test is done.
    private var textUnderAddress: PromptText?
    private var underAddress: UIView?
    private var wholeShown = false

    /// The text that shows the whole passage once the test is done.
    private var wholeText: PromptText { textUnderAddress ?? promptText }
    private var options: [AnswerOption] = []
    private let wrongPick: AnswerOption
    private var pickPlace: Button?
    private var wordsField: Input?
    private var found: [FirstWords.Found] = []
    private var foundOptions: [AnswerOption] = []

    /// The calm line under a wrong answer refused for text put in at once; any other wrong answer
    /// is said by its marks alone.
    private let line: Label
    private let nextButton: Button
    private var stepBackLink: UIView?

    /// The bank's pieces, in its order: chips that put their piece into the next gap.
    private var bank: [(word: Int, chip: Chip)] = []
    private let bankFlow: ChipFlow
    private var bankScroll: UIView?

    /// Where each word of the card's text starts in it, while it shows gaps.
    private var wordStarts: [Int] = []

    /// The gap whose word is flying into it, held empty until it lands; nil while none is.
    private var landing: Int?
    private var flying: UILabel?
    private var flightFrom = CGPoint.zero
    private var flightTo = CGPoint.zero
    private lazy var flight = AnimatedValue(clock: clock, initial: 1, threshold: 0.001) { [weak self] _ in self?.applyFlight() }

    private var typingField: TypingField?
    private var wasTyping = false

    /// The sentences before the part, over the field and the card.
    private var surroundingBefore: SurroundingText?

    /// The sentences after the part: under the field while it is typed, then right under the card.
    private var surroundingAfter: SurroundingText?
    private var cardAfter: SurroundingText?

    /// The card the typed text settles into once the field closes; nil for a test not typed.
    private var typedCard: Card?

    /// The field's height the card settles from, and how far its text stood from the card's.
    private var settleHeight: CGFloat = 0
    private var settleShift = CGPoint.zero
    private var settleFloor: NSLayoutConstraint?
    private lazy var settle = AnimatedValue(clock: clock, initial: 1, threshold: 0.001) { [weak self] _ in self?.applySettle() }
    private let notFit: Label

    /// The calm line after text was put in at once: only what is typed counts.
    private let typedOnly: Label

    /// Level 5's check of the typed text, and the line naming the next letter after one that misses.
    private var checkText: Button?
    private let hintLine: Label

    /// The words the row offers to take, in its order.
    private var rowWords: [String] = []
    private let rowLine = UIStackView()
    private let rowScroll = UIScrollView()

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
        self.clock = clock
        let scriptureAnswers = test.choosesText || test.firstWords != nil
        let answerStyle: TextStyle = scriptureAnswers ? .scriptureCard : .button
        let answerAlignment: NSTextAlignment = test.firstWords != nil ? .natural : .center
        caption = Label(theme: theme, style: .caption, color: theme.palette.textSecond)
        promptText = PromptText(theme: theme, style: test.choosesText ? .heading : .scripture)
        wrongPick = AnswerOption(theme: theme, clock: clock, text: "", style: answerStyle, alignment: answerAlignment)
        wrongPick.isEnabled = false
        line = Label(theme: theme, style: .body, text: strings("training_typed_only"), color: theme.palette.textSecond)
        bankFlow = ChipFlow(gap: Metrics.spaceS, clock: clock)
        notFit = Label(theme: theme, style: .caption, text: strings("training_not_fit"), color: theme.palette.textSecond)
        typedOnly = Label(theme: theme, style: .caption, text: strings("training_typed_only"), color: theme.palette.textSecond)
        hintLine = Label(theme: theme, style: .caption, color: theme.palette.textSecond)
        nextButton = Button(theme: theme, clock: clock, title: strings(lookingBack ? "training_back_to_test" : "training_continue")) {
            [weak screen] in
            guard let screen else { return }
            if lookingBack {
                if let run = screen.run { screen.lookAt(run.current) }
            } else {
                screen.advance()
            }
        }
        super.init(frame: .zero)
        backgroundColor = theme.color(theme.palette.background)
        line.textAlignment = .center
        for quiet in [line, notFit, typedOnly, hintLine] { quiet.isHidden = true }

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
        caption.show(strings(captionKey))
        add(caption, gap: Metrics.spaceXL)
        if let typing = test.typing {
            let field = TypingField(
                theme: theme, hint: strings("training_start_typing"),
                onEnter: { [weak self] in self?.enter() },
                onChange: { [weak screen] text in screen?.keyIn(text) }
            )
            typingField = field
            add(typingRoom(field, typing), gap: Metrics.spaceS)
        } else {
            add(room(clock, answerStyle, answerAlignment), gap: Metrics.spaceS)
        }
        asked = column.arrangedSubviews.count
        add(line, gap: Metrics.spaceL)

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
        if let gaps = test.gaps {
            bank = gaps.missing.map { word in
                let chip = Chip(theme: theme, clock: clock, title: gaps.text(word), style: .scriptureCard) { [weak self] in
                    self?.putBack(word)
                }
                bankFlow.addSubview(chip)
                return (word: word, chip: chip)
            }
            // The bank keeps to its share of the screen, so the text above it stays in sight however many words are missing.
            let scroll = CappedScrollView(content: bankFlow, cap: TrainingScreen.bankShare)
            bankScroll = scroll
            add(scroll, gap: Metrics.spaceM)
        }
        if let place = test.place {
            let button = Button(theme: theme, clock: clock, title: strings("training_pick_address")) { [weak screen] in
                screen?.pickPlace(place)
            }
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
        if let typing = test.typing {
            add(row(), gap: Metrics.spaceM)
            if typing.checked {
                let check = Button(theme: theme, clock: clock, title: strings("training_check_text")) { [weak screen] in screen?.check() }
                check.isHidden = true
                checkText = check
                add(check, gap: Metrics.spaceM)
            }
        }
        add(nextButton, gap: Metrics.spaceL)
    }

    required init?(coder: NSCoder) { nil }

    /// What the caption asks before the test is answered.
    private var captionKey: String {
        if test.typing != nil { return test.place == nil ? "training_type_passage" : "training_finish_passage" }
        if test.firstWords != nil { return "training_how_it_begins" }
        return test.choosesText ? "training_which_text" : "training_where_written"
    }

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

    /// Whether a field is open for typing: the keyboard belongs to this page.
    var typing: Bool { wordsField?.isHidden == false || typingField?.isHidden == false }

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
        guard test.showsEsv else { return row }
        // The credit stands beside the chip and never makes its row taller, so every test lines up; the largest letters shrink it.
        let credit = esvCreditLink(theme: theme, clock: clock, strings: strings)
        credit.translatesAutoresizingMaskIntoConstraints = false
        row.addSubview(credit)
        NSLayoutConstraint.activate([
            credit.trailingAnchor.constraint(equalTo: row.trailingAnchor),
            credit.leadingAnchor.constraint(greaterThanOrEqualTo: chip.trailingAnchor, constant: CGFloat(Metrics.spaceM)),
            credit.centerYAnchor.constraint(equalTo: chip.centerYAnchor),
        ])
        return row
    }

    /// Puts `content` in the prompt's scroll, as wide as the scroll, scrolling up and down.
    private func scrollPrompt(_ content: UIView) {
        promptScroll.showsVerticalScrollIndicator = false
        content.translatesAutoresizingMaskIntoConstraints = false
        promptScroll.addSubview(content)
        NSLayoutConstraint.activate([
            content.topAnchor.constraint(equalTo: promptScroll.contentLayoutGuide.topAnchor),
            content.bottomAnchor.constraint(equalTo: promptScroll.contentLayoutGuide.bottomAnchor),
            content.leadingAnchor.constraint(equalTo: promptScroll.contentLayoutGuide.leadingAnchor),
            content.trailingAnchor.constraint(equalTo: promptScroll.contentLayoutGuide.trailingAnchor),
            content.widthAnchor.constraint(equalTo: promptScroll.frameLayoutGuide.widthAnchor),
        ])
    }

    /// The prompt in a card, or the address large with the passages found by first words rising
    /// over it; it takes the room the answers leave, at least `TrainingScreen.promptLeast`.
    private func room(_ clock: FrameClock, _ answerStyle: TextStyle, _ answerAlignment: NSTextAlignment) -> UIView {
        let prompt = UIStackView()
        prompt.axis = .vertical
        prompt.spacing = CGFloat(Metrics.spaceM)
        if test.firstWords != nil {
            prompt.addArrangedSubview(Label(theme: theme, style: .addressLarge, text: test.prompt))
        } else {
            promptText.show(test.prompt)
            let card = Card(theme: theme)
            card.addArrangedSubview(promptText)
            prompt.addArrangedSubview(card)
        }
        if test.choosesText || test.firstWords != nil {
            let text = PromptText(theme: theme, style: .scripture)
            let card = Card(theme: theme)
            card.addArrangedSubview(text)
            card.isHidden = true
            textUnderAddress = text
            underAddress = card
            prompt.addArrangedSubview(card)
        }
        scrollPrompt(prompt)
        let room = UIView()
        promptScroll.translatesAutoresizingMaskIntoConstraints = false
        room.addSubview(promptScroll)
        NSLayoutConstraint.activate([
            promptScroll.topAnchor.constraint(equalTo: room.topAnchor),
            promptScroll.bottomAnchor.constraint(equalTo: room.bottomAnchor),
            promptScroll.leadingAnchor.constraint(equalTo: room.leadingAnchor),
            promptScroll.trailingAnchor.constraint(equalTo: room.trailingAnchor),
            room.heightAnchor.constraint(greaterThanOrEqualToConstant: TrainingScreen.promptLeast),
        ])
        room.setContentHuggingPriority(.init(1), for: .vertical)
        room.setContentCompressionResistancePriority(.required, for: .vertical)
        if test.firstWords != nil {
            // The passages found rise into the room under the address and scroll there when it is
            // short, so the field stays in sight.
            foundOptions = (0..<FirstWords.shownCount).map { i in
                let option = AnswerOption(theme: theme, clock: clock, text: "", style: answerStyle, alignment: answerAlignment) {
                    [weak self] in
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

    /// The address large, when the test gives it, over the `field` the passage is typed into, and
    /// the card the typed text shows in once the field is closed; the field and the card take the
    /// room left, between the sentences around a part of a longer passage.
    private func typingRoom(_ field: TypingField, _ typing: Typing) -> UIView {
        let room = UIStackView()
        room.axis = .vertical
        func add(_ view: UIView, gap: Float) {
            if let last = room.arrangedSubviews.last { room.setCustomSpacing(CGFloat(gap), after: last) }
            room.addArrangedSubview(view)
        }
        if test.place == nil { add(Label(theme: theme, style: .addressLarge, text: test.prompt), gap: 0) }
        if !typing.before.isEmpty {
            let before = SurroundingText(theme: theme, text: typing.before, before: true)
            surroundingBefore = before
            add(before, gap: Metrics.spaceM)
        }
        let card = Card(theme: theme)
        card.addArrangedSubview(promptText)
        typedCard = card
        let floor = card.heightAnchor.constraint(greaterThanOrEqualToConstant: 0)
        floor.isActive = true
        settleFloor = floor
        let inside = UIStackView(arrangedSubviews: [card])
        inside.axis = .vertical
        if !typing.after.isEmpty {
            let after = SurroundingText(theme: theme, text: typing.after, before: false)
            cardAfter = after
            inside.setCustomSpacing(CGFloat(Metrics.spaceS), after: card)
            inside.addArrangedSubview(after)
        }
        scrollPrompt(inside)
        for rest in [promptScroll, field] as [UIView] {
            rest.setContentHuggingPriority(.init(1), for: .vertical)
            rest.setContentCompressionResistancePriority(.init(1), for: .vertical)
            add(rest, gap: Metrics.spaceM)
        }
        if !typing.after.isEmpty {
            let after = SurroundingText(theme: theme, text: typing.after, before: false)
            surroundingAfter = after
            add(after, gap: Metrics.spaceS)
        }
        add(notFit, gap: Metrics.spaceS)
        add(typedOnly, gap: Metrics.spaceS)
        add(hintLine, gap: Metrics.spaceS)
        room.setContentHuggingPriority(.init(1), for: .vertical)
        room.setContentCompressionResistancePriority(.defaultLow, for: .vertical)
        return room
    }

    /// The row of words to take above the keyboard, scrolling sideways.
    private func row() -> UIView {
        rowLine.axis = .horizontal
        rowLine.spacing = CGFloat(Metrics.spaceS)
        rowLine.translatesAutoresizingMaskIntoConstraints = false
        rowScroll.showsHorizontalScrollIndicator = false
        rowScroll.addSubview(rowLine)
        NSLayoutConstraint.activate([
            rowLine.topAnchor.constraint(equalTo: rowScroll.contentLayoutGuide.topAnchor),
            rowLine.bottomAnchor.constraint(equalTo: rowScroll.contentLayoutGuide.bottomAnchor),
            rowLine.leadingAnchor.constraint(equalTo: rowScroll.contentLayoutGuide.leadingAnchor),
            rowLine.trailingAnchor.constraint(equalTo: rowScroll.contentLayoutGuide.trailingAnchor),
            rowLine.heightAnchor.constraint(equalTo: rowScroll.frameLayoutGuide.heightAnchor),
        ])
        rowScroll.isHidden = true
        return rowScroll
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
        // A wrong word is shown in its gap and the bank: the address is not answered yet.
        var wrongWord: (gap: Int, word: Int)?
        if case .word(let gap, let word)? = shown { wrongWord = (gap, word) }
        if let gaps = test.gaps { renderGaps(gaps, run, wrongWord: wrongWord) }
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
            // A wrong word, put in a gap or taken while typing, is shown before the address is asked.
            let answered = (shown != nil && !(wrong && shown?.fills == true)) || lookingBack
            for option in options {
                option.isEnabled = false
                option.show(shown != nil && !wrong ? .pickedRight : .shownRight)
                option.isHidden = !answered
            }
            // A text that stops short of its wrong word has no word to cross out.
            let wrongText = wrong && wrongWord == nil ? self.wrongText(shown) : ""
            wrongPick.show(wrongText)
            wrongPick.show(.pickedWrong)
            wrongPick.isHidden = wrongText.isEmpty
            pickPlace?.isHidden = answered || run.filling
            if let field = wordsField {
                field.isHidden = answered
                if answered { showFound("") } else { openKeyboard(field) }
            }
            if let typing = test.typing {
                var wrongAt: Int?
                if wrong {
                    switch shown {
                    case .taken(let typed, _)?: wrongAt = typing.at(typed)
                    case .pasted(let typed)?: wrongAt = typing.at(typed)
                    case .typed(let text)?: wrongAt = typing.wrongWord(text).index
                    default: break
                    }
                }
                renderTyping(typing, run, wrongAt: wrongAt, answered: answered)
            }
        }
        // A typed test shows it before its text settles into the card.
        if run.isDone(index), test.typing == nil { showWhole() }
        var pasted = false
        if case .pasted? = shown { pasted = true }
        line.isHidden = !(wrong && pasted)
        nextButton.isHidden = !(wrong || lookingBack || run.waits)
        showStepBack(lookingBack ? nil : screen.flatMap { run.stepBack($0.spentNow) })
    }

    /// Shows the passage's whole text, the part that was asked in sight and the rest quiet around it.
    private func showWhole() {
        let whole = test.whole
        let shown = whole.text
        let text = NSMutableAttributedString(string: shown, attributes: wholeText.attributes)
        let quiet = theme.color(theme.palette.textSecond)
        let asked = whole.askedRange
        for rest in [0..<asked.lowerBound, asked.upperBound..<text.length] where !rest.isEmpty {
            text.addAttribute(.foregroundColor, value: quiet, range: NSRange(rest))
        }
        wholeText.show(text, spoken: shown)
        underAddress?.isHidden = false
        // The sentences around a typed part stand in the whole text now.
        for around in [surroundingBefore, surroundingAfter, cardAfter] { around?.isHidden = true }
        // Once: shown again, the text stays where the person has scrolled it.
        if !wholeShown { bringIntoSight(character: asked.lowerBound, of: wholeText) }
        wholeShown = true
    }

    /// Shows `gaps` as `run` has filled them, all of them on a test looked back at; a `wrongWord`
    /// rings the right word in its gap and crosses out its chip. The bank stays while gaps are
    /// left; the caption asks for the address once they are filled.
    private func renderGaps(_ gaps: Gaps, _ run: TrainingRun, wrongWord: (gap: Int, word: Int)?) {
        let filling = !lookingBack && run.filling
        let filled = lookingBack ? gaps.count : run.putBack.count
        let shown = Core.GapText.of(gaps, filled: filled, ringed: wrongWord?.gap, landing: landing)
        let drawn = GapSpans.of(shown, attributes: promptText.attributes, theme: theme)
        wordStarts = drawn.starts
        promptText.show(drawn.text, spoken: drawn.spoken)
        caption.show(strings(!filling ? "training_where_written" : test.inOrder ? "training_put_in_order" : "training_put_back"))
        bankScroll?.isHidden = !filling
        for (word, chip) in bank {
            chip.isHidden = run.putBack.contains(word) && !lookingBack
            chip.isEnabled = wrongWord == nil
            chip.crossOut(wrongWord?.word == word)
        }
        bankFlow.setNeedsLayout()
        // A word on its way in aims at where its gap stands now: the text scrolls once it has landed.
        if filling, landing == nil, let next = shown.next { bringIntoSight(word: next) }
    }

    /// Shows `typing` as `run` has typed it: the field open while the text is typed, the letters
    /// that do not fit quiet with a line saying so, and the row of words to take; at level 5 the
    /// Check instead, and the next letter after a check that misses. The card holds the text once
    /// it is typed, or up to the word at `wrongAt` of a wrong answer, that word ringed.
    private func renderTyping(_ typing: Typing, _ run: TrainingRun, wrongAt: Int?, answered: Bool) {
        guard let field = typingField else { return }
        let typingNow = !lookingBack && !answered && wrongAt == nil && run.filling
        // The field closing on this page: the text settles from where it was typed into the card.
        var settleFrom: (textAt: CGPoint, height: CGFloat)?
        if wasTyping && !typingNow && field.window != nil && !field.isHidden {
            let inset = field.textContainerInset
            settleFrom = (field.convert(CGPoint(x: inset.left, y: inset.top), to: self), field.bounds.height)
        }
        field.isHidden = !typingNow
        surroundingAfter?.isHidden = !typingNow
        // A text cut at a wrong word does not go on into the sentences after the part.
        cardAfter?.isHidden = wrongAt != nil
        promptScroll.isHidden = typingNow
        if test.place != nil && !typingNow && wrongAt == nil { caption.show(strings("training_where_written")) }
        checkText?.isHidden = !(typingNow && typing.checked)
        if let wrongAt {
            let right = wrongAt < typing.words.count ? typing.words[wrongAt] : ""
            let before = typing.words.prefix(wrongAt).joined(separator: " ")
            let text = NSMutableAttributedString(string: before.isEmpty ? "" : before + " ", attributes: promptText.attributes)
            text.append(RingSpan.of(right, attributes: promptText.attributes, theme: theme))
            promptText.show(text, spoken: before.isEmpty ? right : before + " " + right)
        } else if run.isDone(index) {
            showWhole()
        } else {
            promptText.show(typing.text)
        }
        if !typingNow {
            if let settleFrom {
                settleInto(settleFrom.textAt, settleFrom.height, from: run.isDone(index) ? test.whole.askedRange.lowerBound : 0)
            }
            notFit.isHidden = true
            typedOnly.isHidden = true
            hintLine.isHidden = true
            showRow([])
            // The address is asked next: the keyboard makes room for its button.
            if wasTyping && test.place != nil && !answered && wrongAt == nil { screen?.hideKeyboard() }
            wasTyping = false
            return
        }
        settle.snapTo(1)
        let text = run.typedText
        if field.text != text { field.fill(text) }
        let length = text.utf16.count
        // Level 5 tells nothing about the text until it is checked.
        let fitting = typing.checked ? length : typing.fitting(text)
        field.showUnfit(fitting)
        notFit.isHidden = fitting >= length
        typedOnly.isHidden = !run.warned
        let hint = run.hint.flatMap { $0 < length ? $0 : nil }
        field.showHint(hint)
        hintLine.isHidden = hint == nil
        if let hint {
            hintLine.show(strings.format("training_goes_on", (text as NSString).substring(with: NSRange(location: hint, length: 1))))
        }
        showRow(typing.row(text))
        if !wasTyping { openKeyboard(field) }
        wasTyping = true
    }

    /// Starts the card at the field's `height`, its text, what was typed standing at `offset` in it,
    /// where the field's stood at `textAt`, and settles it on the move spring to its own size and place.
    private func settleInto(_ textAt: CGPoint, _ height: CGFloat, from offset: Int) {
        settleHeight = height
        settleShift = .zero
        settle.snapTo(0)
        applySettle()
        // The card's text has its place once the card is laid out at the field's height.
        layoutIfNeeded()
        let cardText = promptText.convert(CGPoint.zero, to: self)
        let typedLine = promptText.lineRect(at: offset)?.minY ?? 0
        settleShift = CGPoint(x: textAt.x - cardText.x, y: textAt.y - cardText.y - typedLine)
        applySettle()
        settle.animateTo(1, spring: Motion.move)
    }

    private func applySettle() {
        guard let card = typedCard else { return }
        let rest = CGFloat(1 - settle.value)
        settleFloor?.constant = max(settleHeight * rest, 0)
        card.transform = CGAffineTransform(translationX: settleShift.x * rest, y: settleShift.y * rest)
    }

    /// Offers `words` in the row above the keyboard, each a chip that takes it; none hides the row.
    private func showRow(_ words: [String]) {
        guard words != rowWords else { return }
        rowWords = words
        rowLine.arrangedSubviews.forEach { $0.removeFromSuperview() }
        for word in words {
            rowLine.addArrangedSubview(
                Chip(theme: theme, clock: clock, title: word, style: .scriptureCard) { [weak self] in self?.take(word) })
        }
        rowScroll.contentOffset = .zero
        rowScroll.isHidden = words.isEmpty
    }

    /// The keyboard's action key: level 5 checks the text, the other levels take the row's first word.
    private func enter() {
        if test.typing?.checked == true {
            screen?.check()
        } else if let first = rowWords.first {
            take(first)
        }
    }

    /// Takes `word` from the row for the word being typed.
    private func take(_ word: String) {
        guard let screen, let run = screen.run else { return }
        screen.pick(.taken(typed: run.typedText, word: word))
    }

    /// Offers the level `lower` in a quiet line under Continue; none hides the line.
    private func showStepBack(_ lower: PassageLevel?) {
        stepBackLink?.removeFromSuperview()
        stepBackLink = nil
        guard let lower, let screen else { return }
        let link = TextLink(theme: theme, clock: clock, title: strings.format("training_step_back", lower.number)) { [weak screen] in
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

    /// Scrolls the card's text, once it is laid out, so the line of the word `word` stands in sight.
    private func bringIntoSight(word: Int) {
        guard word < wordStarts.count else { return }
        bringIntoSight(character: wordStarts[word], of: promptText)
    }

    /// Scrolls `text`, once it is laid out, so the line of its character at `offset` stands in sight.
    private func bringIntoSight(character offset: Int, of text: PromptText) {
        DispatchQueue.main.async { [weak self, weak text] in
            guard let self, let text else { return }
            self.layoutIfNeeded()
            guard let line = text.lineRect(at: offset) else { return }
            let scroll = self.promptScroll
            let rect = text.convert(line, to: scroll)
            let seen = CGRect(origin: scroll.contentOffset, size: scroll.bounds.size)
            guard !seen.contains(rect) else { return }
            let most = max(scroll.contentSize.height - scroll.bounds.height, 0)
            scroll.setContentOffset(CGPoint(x: 0, y: min(max(rect.minY - scroll.bounds.height / 3, 0), most)), animated: true)
        }
    }

    /// Puts the bank's `word` into the next gap. A right word flies there from its chip, its gap
    /// held empty until it lands; a wrong one stays and is crossed out.
    private func putBack(_ word: Int) {
        guard let screen, let gaps = test.gaps, let chip = bank.first(where: { $0.word == word })?.chip else { return }
        land()
        guard let run = screen.run else { return }
        let gap = run.putBack.count
        let answer = Answer.word(gap: gap, word: word)
        let goesIn = run.pick(answer).putBack.count > run.putBack.count
        let from = goesIn ? chip.convert(CGPoint.zero, to: self) : nil
        if goesIn { landing = gap }
        screen.pick(answer)
        if let from, gaps.order.indices.contains(gap) { fly(gaps.text(gaps.order[gap]), from: from, chipSize: chip.bounds.size) }
    }

    /// Flies `word` from the chip that stood at `from` into the held gap, drawn over the page, on
    /// the move spring. Its text starts in the middle of the chip and lands on the gap's baseline.
    private func fly(_ word: String, from: CGPoint, chipSize: CGSize) {
        let label = UILabel()
        theme.style(label, word, promptText.style)
        label.isAccessibilityElement = false
        label.sizeToFit()
        let size = label.bounds.size
        flightFrom = CGPoint(x: from.x + (chipSize.width - size.width) / 2, y: from.y + (chipSize.height - size.height) / 2)
        label.frame.origin = flightFrom
        addSubview(label)
        flying = label
        // The gap's place is known once the text is laid out with it held.
        layoutIfNeeded()
        guard let target = heldGapPosition() else {
            land()
            return
        }
        // The label's one line ends at its font's descent below the baseline.
        let baseline = size.height + theme.font(promptText.style).descender
        flightTo = CGPoint(x: target.x, y: target.y - baseline)
        flight.snapTo(0)
        flight.animateTo(1, spring: Motion.move) { [weak self] in self?.land() }
    }

    /// Where the held gap's start stands on its baseline, in this page; nil when it is not laid out.
    private func heldGapPosition() -> CGPoint? {
        guard let landing, let gaps = test.gaps, let word = Core.GapText.of(gaps, filled: landing).next, word < wordStarts.count,
            let point = promptText.baselinePoint(at: wordStarts[word])
        else { return nil }
        return promptText.convert(point, to: self)
    }

    private func applyFlight() {
        guard let label = flying else { return }
        let t = CGFloat(flight.value)
        label.frame.origin = CGPoint(x: flightFrom.x + (flightTo.x - flightFrom.x) * t, y: flightFrom.y + (flightTo.y - flightFrom.y) * t)
    }

    /// Ends a word's flight where it is: the word stands in its gap.
    private func land() {
        guard let label = flying else { return }
        flying = nil
        flight.stop()
        label.removeFromSuperview()
        landing = nil
        if let screen, screen.isShowing(self), let run = screen.run { render(run) }
    }

    override func didMoveToWindow() {
        super.didMoveToWindow()
        guard window == nil else { return }
        flying?.removeFromSuperview()
        flying = nil
        landing = nil
        flight.stop()
        settle.snapTo(1)
    }

    /// How a wrong `answer` is shown, crossed out under the right one.
    private func wrongText(_ answer: Answer?) -> String {
        switch answer {
        case .at(let address)?: test.place.map { address.format($0.language) } ?? ""
        case .found(let passageId)?: test.firstWords?.textOf(passageId).map { FirstWords.shown($0) } ?? ""
        case .taken(_, let word)?: word
        case .typed(let text)?: test.typing?.wrongWord(text).typed ?? ""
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

    /// Opens the keyboard for the field open on this page, if any.
    func openField() {
        if let field = wordsField, !field.isHidden {
            openKeyboard(field)
        } else if let field = typingField, !field.isHidden {
            openKeyboard(field)
        }
    }

    /// Whether `point`, in the window, is on the row of words, which scrolls sideways.
    func scrollsSideways(_ point: CGPoint) -> Bool {
        guard !rowScroll.isHidden, rowScroll.window != nil else { return false }
        return rowScroll.bounds.contains(rowScroll.convert(point, from: nil))
    }

    /// Opens the keyboard for `field` once it is on the screen, on a page still on its way in
    /// once it is there.
    private func openKeyboard(_ field: UIView) {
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
