import Core
import UIKit

/// One `day`: the week strip with the day ringed, the date and the days in a row that end on it,
/// the day's card (its score, time spent and verses, its records and a level risen), then its
/// tests by session, each session under its part of the day and its start and finish time. A test
/// card names its passage, its level and its time, the level it rose to when it did (outlined in
/// the accent), and when it slipped, an outline in the attention red, "Worth repeating soon" and
/// the words that slipped. One button at the bottom repeats the passages that slipped. No error
/// counts.
///
/// Everything under the title follows a sideways drag: past halfway, or flicked, it slides out and
/// the nearest day trained before or after slides in on a spring (`Core.DayScreen`), and `onDay`
/// hears of it; with no day that way it resists and bounces back. A tap on the strip turns to that
/// day the same way. The strip itself stands while the day changes within its week, only its ring
/// moves; it slides along to a day of another week. The button runs `repeatPassages` with the passages' ids. The bug runs
/// `report`. `load` hands over the day's summary, on the main thread, each time the screen comes
/// into sight or its day changes.
@MainActor
final class DayScreen: Screen {
    private let theme: () -> Theme
    private let clock: FrameClock
    private let strings: Strings
    private let load: (_ day: LocalDate, _ onLoaded: @escaping (Result<DaySummary, any Error>) -> Void) -> Void
    private let onDay: (LocalDate) -> Void
    let repeatPassages: (_ passageIds: [String]) -> Void
    let report: () -> Void

    /// The day shown.
    private(set) var day: LocalDate

    /// The day's summary; nil until it is loaded.
    private(set) var summary: DaySummary?

    /// Counts the loads asked for, so only the newest one's answer is shown.
    private var loads = 0

    private var restoredScrollY: CGFloat?
    private var builtTheme: Theme?
    private var scroll: ScreenScroll?
    private var date: Label?
    private var strip: WeekStrip?
    private var inARow: Label?
    private var overview: UIStackView?
    private var sessions: UIStackView?
    private var note: Label?
    private var repeatButton: Button?
    private var allParts: [UIView] = []

    /// The parts that move with every turn: everything under the strip.
    private var moving: [UIView] = []

    /// Whether the strip slides with the turn under way, known once its day is; nil while a finger may still choose.
    private var stripSlides: Bool?
    private var turn: SideTurn?

    init(
        kind: String,
        theme: @escaping () -> Theme,
        clock: FrameClock,
        strings: Strings,
        day: LocalDate,
        load: @escaping (_ day: LocalDate, _ onLoaded: @escaping (Result<DaySummary, any Error>) -> Void) -> Void,
        onDay: @escaping (LocalDate) -> Void,
        repeatPassages: @escaping (_ passageIds: [String]) -> Void,
        report: @escaping () -> Void,
        restoredScrollY: CGFloat? = nil
    ) {
        self.theme = theme
        self.clock = clock
        self.strings = strings
        self.day = day
        self.load = load
        self.onDay = onDay
        self.repeatPassages = repeatPassages
        self.report = report
        self.restoredScrollY = restoredScrollY
        super.init(kind: kind)
    }

    override func save(into state: inout JsonObject) {
        state[Self.dayKey] = .string(day.description)
        if let y = scroll?.contentOffset.y ?? restoredScrollY { state[Self.scrollKey] = .decimal(Double(y)) }
    }

    override func parts() -> [UIView] { allParts }

    /// Goes to the nearest day trained before (or, `forward`, after) the one shown.
    func step(forward: Bool) {
        guard let to = Core.DayScreen.neighbour(day, summary, forward: forward) else { return }
        turnTo(to)
    }

    /// Turns to `to`, a day tapped on the strip, sliding as a swipe does.
    private func tap(_ to: LocalDate) {
        if to == day { return }
        guard let turn else { return turnTo(to) }
        stripSlides = false
        turn.go(forward: to > day) { [weak self] in self?.turnTo(to) }
    }

    /// Puts the parts `offset` points from their places, the strip only when the day turned to is of another week.
    private func place(_ offset: Float) {
        let moved = CGAffineTransform(translationX: CGFloat(offset), y: 0)
        moving.forEach { $0.transform = moved }
        let neighbour = Core.DayScreen.neighbour(day, summary, forward: offset < 0)
        let slides = stripSlides ?? neighbour.map { !Core.DayScreen.sameWeek(day, $0) } ?? false
        strip?.transform = slides ? moved : .identity
        if offset == 0 { stripSlides = nil }
    }

    /// Shows `to`, any day, and loads it; another week's strip follows once it is loaded.
    private func turnTo(_ to: LocalDate) {
        if to == day { return }
        stripSlides = !Core.DayScreen.sameWeek(day, to)
        day = to
        onDay(day)
        showDate()
        strip?.ringTo(day)
        // What the day before showed goes at once, so it never stands under the new date.
        clear()
        inARow?.isHidden = true
        note?.isHidden = true
        repeatButton?.isHidden = true
        reload()
    }

    private func clear() {
        overview?.arrangedSubviews.forEach { $0.removeFromSuperview() }
        sessions?.arrangedSubviews.forEach { $0.removeFromSuperview() }
    }

    /// Shows `summary`, the day's numbers and its tests by session.
    func show(_ summary: DaySummary) {
        guard Core.DayScreen.shows(summary, on: day) else { return }
        self.summary = summary
        guard let theme = builtTheme, let overview, let sessions else { return }
        strip?.show(summary.day, trained: summary.trainedWeek)
        if let inARow {
            inARow.isHidden = summary.inARow <= 0
            inARow.show(DaysInARow.text(strings, summary.inARow))
        }
        clear()
        showRepeat(summary.toRepeat)
        if summary.sessions.isEmpty {
            note?.show(strings("calendar_day_nothing"))
            note?.isHidden = false
            restoreScroll()
            return
        }
        note?.isHidden = true
        overview.addArrangedSubview(DayOverview.card(theme: theme, strings: strings, summary: summary))
        let time = DateFormatter()
        time.locale = strings.locale
        time.timeZone = .current
        time.timeStyle = .short
        time.dateStyle = .none
        for session in summary.sessions {
            let line = Label(
                theme: theme, style: .caption,
                text: strings.format(
                    "calendar_session", strings(Self.partName(session.part)), time.string(from: Self.date(session.startedAt)),
                    time.string(from: Self.date(session.finishedAt))),
                color: theme.palette.textSecond
            )
            if let last = sessions.arrangedSubviews.last { sessions.setCustomSpacing(CGFloat(Metrics.spaceXL), after: last) }
            sessions.addArrangedSubview(line)
            for start in stride(from: 0, to: session.tests.count, by: 2) {
                let row = UIStackView()
                row.axis = .horizontal
                row.distribution = .fillEqually
                row.alignment = .fill
                row.spacing = CGFloat(Metrics.spaceS)
                for test in session.tests[start..<min(start + 2, session.tests.count)] { row.addArrangedSubview(card(theme, test)) }
                // A single card keeps half the row, as when it has a neighbor.
                if session.tests.count - start == 1 { row.addArrangedSubview(UIView()) }
                sessions.setCustomSpacing(CGFloat(Metrics.spaceS), after: sessions.arrangedSubviews[sessions.arrangedSubviews.count - 1])
                sessions.addArrangedSubview(row)
            }
        }
        restoreScroll()
    }

    /// A test's card: its passage, its level, the level it rose to, its time, and the words that slipped in it.
    private func card(_ theme: Theme, _ test: DayTest) -> UIView {
        let p = theme.palette
        let column = UIStackView()
        column.axis = .vertical
        let address = Label(theme: theme, style: .bodyStrong, text: test.address)
        column.addArrangedSubview(address)
        let level =
            test.newLevel.map { strings.format("calendar_level_up", test.level, $0) } ?? strings.format("stats_level", test.level)
        column.addArrangedSubview(
            Label(
                theme: theme, style: .caption, text: strings.format("calendar_test_detail", level, strings.duration(test.timeMs)),
                color: p.textSecond))
        if test.slipped {
            column.addArrangedSubview(
                Label(theme: theme, style: .captionStrong, text: strings("finish_worth_repeating"), color: p.attention))
        }
        if !test.slippedWords.isEmpty {
            column.addArrangedSubview(
                Label(
                    theme: theme, style: .caption, text: strings.format("finish_slipped_words", test.slippedWords.joined(separator: ", ")),
                    color: p.attention))
        }
        column.addArrangedSubview(UIView())
        let pad = CGFloat(Metrics.spaceM)
        column.isLayoutMarginsRelativeArrangement = true
        column.directionalLayoutMargins = NSDirectionalEdgeInsets(top: pad, leading: pad, bottom: pad, trailing: pad)
        column.isAccessibilityElement = true
        column.accessibilityLabel = column.arrangedSubviews.compactMap { ($0 as? UILabel)?.text }.joined(separator: ". ")
        return TestCard(theme: theme, content: column, outline: test.slipped ? .slipped : test.newLevel != nil ? .rose : .plain)
    }

    /// The repeat button at the bottom: hidden when no passage slipped, else naming the passages it repeats.
    private func showRepeat(_ toRepeat: [DayRepeat]) {
        guard let repeatButton else { return }
        repeatButton.isHidden = toRepeat.isEmpty
        repeatButton.title =
            switch toRepeat.count {
            case 0: ""
            case 1: strings.format("finish_repeat_one", toRepeat[0].address)
            default: strings.plural("finish_repeat_these", toRepeat.count)
            }
    }

    private func showDate() {
        let format = DateFormatter()
        format.locale = strings.locale
        format.timeZone = .current
        format.dateStyle = .long
        date?.show(format.string(from: Self.date(day.start(in: .current))))
    }

    override func createView() -> UIView {
        let theme = theme()
        builtTheme = theme
        let p = theme.palette
        let edge = CGFloat(Metrics.screenEdge)

        let column = UIStackView()
        column.axis = .vertical
        column.isLayoutMarginsRelativeArrangement = true
        column.directionalLayoutMargins = NSDirectionalEdgeInsets(top: CGFloat(TopInset.gap), leading: edge, bottom: 0, trailing: edge)
        func add(_ view: UIView, after gap: Float) {
            if let last = column.arrangedSubviews.last { column.setCustomSpacing(CGFloat(gap), after: last) }
            column.addArrangedSubview(view)
        }
        let heading = Label(theme: theme, style: .title, text: strings("calendar_day_title"))
        heading.accessibilityTraits = .header
        let top = ReportButton.titleRow(
            theme: theme, clock: clock, strings: strings, title: heading, open: { [weak self] in self?.report() },
            back: makeBackButton(theme: theme, clock: clock, strings: strings))
        let topRow = Inset.frame(top, leading: 0, trailing: -ReportButton.reach)
        add(topRow, after: 0)

        let strip = WeekStrip(theme: theme, clock: clock, strings: strings) { [weak self] in self?.tap($0) }
        add(strip, after: Metrics.spaceXL)
        let date = Label(theme: theme, style: .heading)
        date.textAlignment = .center
        date.accessibilityTraits = .header
        add(date, after: Metrics.spaceL)
        let inARow = Label(theme: theme, style: .body, color: p.textSecond)
        inARow.textAlignment = .center
        inARow.isHidden = true
        add(inARow, after: Metrics.spaceXS)
        let note = Label(theme: theme, style: .body, color: p.textSecond)
        note.textAlignment = .center
        note.isHidden = true
        add(note, after: Metrics.spaceXXXL)
        let overview = UIStackView()
        overview.axis = .vertical
        add(overview, after: Metrics.spaceM)
        let sessions = UIStackView()
        sessions.axis = .vertical
        add(sessions, after: Metrics.spaceXL)
        let repeatButton = Button(theme: theme, clock: clock, kind: .secondary, title: "") { [weak self] in
            guard let self, let shown = self.summary else { return }
            self.repeatPassages(shown.toRepeat.map(\.passageId))
        }
        repeatButton.isHidden = true
        add(repeatButton, after: Metrics.spaceL)
        self.date = date
        self.strip = strip
        self.inARow = inARow
        self.note = note
        self.overview = overview
        self.sessions = sessions
        self.repeatButton = repeatButton

        let root = TurnFrame()
        root.backgroundColor = theme.color(p.background)
        let scroll = ScreenScroll(column: column)
        self.scroll = scroll
        scroll.pin(in: root)
        moving = [date, inARow, note, overview, sessions, repeatButton]
        let turn = SideTurn(
            clock: clock, width: { [weak root] in Float(root?.bounds.width ?? 0) }, besideShown: false,
            can: { [weak self] forward in
                guard let self else { return false }
                return Core.DayScreen.neighbour(self.day, self.summary, forward: forward) != nil
            },
            place: { [weak self] in self?.place($0) },
            turn: { [weak self] in self?.step(forward: $0) }
        )
        root.turn = turn
        self.turn = turn
        root.onShown = { [weak self] in self?.reload() }
        allParts = [topRow, strip, date, inARow, overview, sessions, repeatButton]
        showDate()
        if let summary { show(summary) }
        return root
    }

    private func reload() {
        loads += 1
        let asked = loads
        let day = day
        load(day) { [weak self] loaded in
            guard let self, asked == self.loads else { return }
            switch loaded {
            case .success(let summary): self.show(summary)
            case .failure:
                // The failure is in the device log. A day shown before stays; with none yet, a calm
                // line says it could not be read.
                if self.summary?.day != day {
                    self.clear()
                    self.note?.show(self.strings("calendar_day_not_loaded"))
                    self.note?.isHidden = false
                }
            }
        }
    }

    /// Scrolls to where the screen was when it was saved, once the day is in.
    private func restoreScroll() {
        guard let y = restoredScrollY, let scroll, scroll.bounds.height > 0 else { return }
        restoredScrollY = nil
        scroll.restore(y)
    }

    private static func date(_ millis: Int64) -> Date { Date(timeIntervalSince1970: TimeInterval(millis) / 1000) }

    private static func partName(_ part: DayPart) -> String {
        switch part {
        case .morning: "calendar_part_morning"
        case .afternoon: "calendar_part_afternoon"
        case .evening: "calendar_part_evening"
        case .night: "calendar_part_night"
        }
    }

    /// The day a saved day screen showed, `today` when none was saved.
    static func day(_ state: JsonObject, today: LocalDate) -> LocalDate {
        guard case .string(let saved)? = state[dayKey] else { return today }
        return Core.DayScreen.day(saved: saved, today: today)
    }

    static func scrollY(_ state: JsonObject) -> CGFloat? {
        guard case .decimal(let y)? = state[scrollKey] else { return nil }
        return CGFloat(y)
    }

    private static let dayKey = "day"
    private static let scrollKey = "scrollY"
}

/// A test's card on the day screen: a slip outlines it in the attention red, a level reached in
/// the accent gradient; a plain test has no outline.
@MainActor
private final class TestCard: UIView {
    enum Outline { case plain, slipped, rose }

    private var ring: CAGradientLayer?
    private var inside: CALayer?

    init(theme: Theme, content: UIView, outline: Outline) {
        super.init(frame: .zero)
        let p = theme.palette
        switch outline {
        case .plain:
            theme.rounded(layer, color: p.surface, radius: Metrics.corner)
        case .slipped:
            theme.rounded(layer, color: p.surface, radius: Metrics.corner)
            layer.borderWidth = CGFloat(Metrics.outline)
            layer.borderColor = theme.color(p.attention).cgColor
        case .rose:
            let made = theme.gradientOutline(radius: Metrics.corner)
            layer.addSublayer(made.ring)
            ring = made.ring
            inside = made.inside
        }
        content.translatesAutoresizingMaskIntoConstraints = false
        addSubview(content)
        NSLayoutConstraint.activate([
            content.topAnchor.constraint(equalTo: topAnchor),
            content.bottomAnchor.constraint(equalTo: bottomAnchor),
            content.leadingAnchor.constraint(equalTo: leadingAnchor),
            content.trailingAnchor.constraint(equalTo: trailingAnchor),
        ])
    }

    required init?(coder: NSCoder) { nil }

    override func layoutSubviews() {
        super.layoutSubviews()
        CATransaction.begin()
        CATransaction.setDisableActions(true)
        ring?.frame = bounds
        let edge = CGFloat(Metrics.outline)
        inside?.frame = bounds.insetBy(dx: edge, dy: edge)
        CATransaction.commit()
    }
}
