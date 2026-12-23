import Core
import UIKit

/// The totals of all training, top to bottom: the score large with how much it grew this month
/// beside it and an "i" that explains how it is counted, and a line of the verses and passages at
/// the top level; the days card (days in a row, the longest run, days trained, a heatmap of the
/// recent weeks and a button to the calendar, which the whole card opens too); a bar per level of
/// where the passages stand; the records and the latest level-ups; the passages worth repeating
/// soon; and the time trained. No error counts.
///
/// The first time the numbers are shown after the screen is built, they move in top to bottom: the
/// score opens at last month's value, its growth rises in beside it and the number counts up; then
/// the heatmap's cells pop in from the oldest week to today; then the level bars grow.
///
/// `calendar` opens the calendar, `openLevel` the passages at a tapped level, `repeatPassages`
/// trains the passages worth repeating soon, by id, and `report` opens the report form. `load`
/// hands over the summary, on the main thread, each time the screen comes into sight.
@MainActor
final class StatsScreen: Screen {
    private let theme: () -> Theme
    private let clock: FrameClock
    private let strings: Strings
    private let load: (_ onLoaded: @escaping (Result<StatsSummary, any Error>) -> Void) -> Void
    let calendar: () -> Void
    let openLevel: (PassageLevel) -> Void
    let repeatPassages: (_ passageIds: [String]) -> Void
    let report: () -> Void
    private let sync: SyncDriver
    private var syncFollowing: News.Following?

    /// What the screen shows; nil until it is first loaded.
    private(set) var summary: StatsSummary?

    /// Counts the loads asked for, so only the newest one's answer is shown.
    private var loads = 0

    private var restoredScrollY: CGFloat?
    private var built: Built?
    private var allParts: [UIView] = []

    /// The explanation of the score, while it is open or closing.
    private var explanation: NoteDialog?

    /// The views `show` fills, for the view built last.
    private final class Built {
        let theme: Theme
        let root: UIView
        let scroll: ScreenScroll
        let score: Label
        let scoreChange: Label
        let topLine: Label
        let notLoaded: Label
        let inARow: Label
        let inARowCaption: Label
        let longest: Label
        let longestCaption: Label
        let trained: Label
        let heatmap: Heatmap
        let levelBars: LevelBars
        let records: UIStackView
        let levelUps: UIStackView
        let repeatSection: UIStackView
        let dayTime: ListRow
        let allTime: ListRow
        let sessions: ListRow
        let sections: [UIView]

        /// The screen opened and its numbers have not moved in yet; any other load only changes them.
        var opens = false

        /// The score's count and its growth's lift, while they move in.
        var count: AnimatedValue?
        var lift: AnimatedValue?

        /// Counts the starts asked for, so a start overtaken by a settle does nothing.
        var starts = 0

        init(
            theme: Theme, root: UIView, scroll: ScreenScroll, score: Label, scoreChange: Label, topLine: Label, notLoaded: Label,
            inARow: Label, inARowCaption: Label, longest: Label, longestCaption: Label, trained: Label, heatmap: Heatmap,
            levelBars: LevelBars, records: UIStackView, levelUps: UIStackView, repeatSection: UIStackView, dayTime: ListRow,
            allTime: ListRow, sessions: ListRow, sections: [UIView]
        ) {
            self.theme = theme
            self.root = root
            self.scroll = scroll
            self.score = score
            self.scoreChange = scoreChange
            self.topLine = topLine
            self.notLoaded = notLoaded
            self.inARow = inARow
            self.inARowCaption = inARowCaption
            self.longest = longest
            self.longestCaption = longestCaption
            self.trained = trained
            self.heatmap = heatmap
            self.levelBars = levelBars
            self.records = records
            self.levelUps = levelUps
            self.repeatSection = repeatSection
            self.dayTime = dayTime
            self.allTime = allTime
            self.sessions = sessions
            self.sections = sections
        }
    }

    init(
        kind: String,
        theme: @escaping () -> Theme,
        clock: FrameClock,
        strings: Strings,
        load: @escaping (_ onLoaded: @escaping (Result<StatsSummary, any Error>) -> Void) -> Void,
        calendar: @escaping () -> Void,
        openLevel: @escaping (PassageLevel) -> Void,
        repeatPassages: @escaping (_ passageIds: [String]) -> Void,
        report: @escaping () -> Void,
        sync: SyncDriver,
        restoredScrollY: CGFloat? = nil
    ) {
        self.theme = theme
        self.clock = clock
        self.strings = strings
        self.load = load
        self.calendar = calendar
        self.openLevel = openLevel
        self.repeatPassages = repeatPassages
        self.report = report
        self.sync = sync
        self.restoredScrollY = restoredScrollY
        super.init(kind: kind)
    }

    /// Back closes the explanation of the score first.
    override var stepsBackInside: Bool {
        guard let explanation else { return false }
        return explanation.superview != nil && !explanation.isClosing
    }

    override func stepBackInside() { explanation?.close() }

    override func parts() -> [UIView] { allParts }

    /// Keeps the scroll position for the screen built again.
    override func save(into state: inout JsonObject) {
        if let y = built?.scroll.contentOffset.y ?? restoredScrollY { state[Self.scrollKey] = .decimal(Double(y)) }
    }

    /// Shows `summary`: the score, the days, the levels and the time.
    func show(_ summary: StatsSummary) {
        self.summary = summary
        guard let built else { return }
        let totals = summary.totals
        let top = summary.byLevel[.five] ?? PassageCount(0, 0)
        built.topLine.show(
            strings.format(
                "stats_top_line", strings.plural("stats_verses_by_heart", top.verses), strings.plural("stats_passages_at_top", top.passages)
            ))
        built.scoreChange.show(signed(totals.scoreChange))
        built.scoreChange.textColor = built.theme.color(StatTiles.changeColor(built.theme, totals.scoreChange))
        built.scoreChange.isHidden = totals.scoreChange == 0
        built.inARow.show("\(summary.days.inARow)")
        built.inARowCaption.show(DaysInARow.caption(strings, summary.days.inARow))
        built.longest.show("\(summary.days.longest)")
        built.longestCaption.show(DaysInARow.longestCaption(strings, summary.days.longest))
        built.trained.show("\(summary.days.trained)")
        built.heatmap.show(summary.days.recent)
        built.levelBars.show(summary.byLevel)
        showRecords(built, summary)
        showRepeat(built, summary)
        built.dayTime.setTrailing(value(built, strings.duration(totals.dayAverage.ms), totals.dayAverage.changePercent))
        built.allTime.setTrailing(value(built, strings.duration(totals.timeMs), nil))
        built.sessions.setTrailing(value(built, "\(totals.sessions)", nil))
        built.notLoaded.isHidden = true
        built.sections.forEach { $0.alpha = 1 }
        built.repeatSection.isHidden = summary.repeatPassages.isEmpty
        built.repeatSection.alpha = 1
        if built.opens {
            built.opens = false
            moveIn(built, totals)
        } else {
            settle(built, totals)
        }
        restoreScroll()
    }

    /// The numbers move in once they are read again; until then those shown before stand where the
    /// motion starts.
    override func opened() {
        guard let built else { return }
        built.opens = true
        if let summary { ready(built, summary.totals) }
    }

    /// Stops the motion and puts everything where it starts.
    private func ready(_ built: Built, _ totals: AppTotals) {
        stop(built)
        built.score.show(Self.grouped(totals.score - totals.scoreChange))
        built.scoreChange.alpha = 0
        built.heatmap.clear()
        built.levelBars.clear()
    }

    private func stop(_ built: Built) {
        built.starts += 1
        built.lift?.stop()
        built.count?.stop()
    }

    /// Ends the motion where it would settle: a later load only changes the numbers.
    private func settle(_ built: Built, _ totals: AppTotals) {
        stop(built)
        built.scoreChange.alpha = 1
        built.scoreChange.transform = .identity
        built.score.show(Self.grouped(totals.score))
        built.heatmap.settle()
        built.levelBars.settle()
    }

    /// The score's growth rises in and the score counts up, then the heatmap pops in, then the bars grow.
    private func moveIn(_ built: Built, _ totals: AppTotals) {
        ready(built, totals)
        let from = totals.score - totals.scoreChange
        let asked = built.starts
        if totals.scoreChange == 0 {
            Later.run(afterMs: Motion.afterEnterMs) { [weak built] in
                guard let built, built.starts == asked else { return }
                Self.popIn(built)
            }
            return
        }
        let rise = CGFloat(Motion.rise)
        built.scoreChange.transform = CGAffineTransform(translationX: 0, y: rise)
        let count = AnimatedValue(clock: clock, initial: Float(from), threshold: 0.5) { [weak built] in
            built?.score.show(Self.grouped(Int($0.rounded())))
        }
        built.count = count
        let lift = AnimatedValue(clock: clock, initial: 0, threshold: 0.002) { [weak built] at in
            built?.scoreChange.alpha = CGFloat(min(max(at, 0), 1))
            built?.scoreChange.transform = CGAffineTransform(translationX: 0, y: rise * CGFloat(1 - at))
        }
        built.lift = lift
        Later.run(afterMs: Motion.afterEnterMs) { [weak built] in
            guard let built, built.starts == asked else { return }
            lift.animateTo(1, spring: Motion.move) { [weak built] in
                count.animateTo(Float(totals.score), spring: Motion.gentle)
                if let built { Self.popIn(built) }
            }
        }
    }

    /// The heatmap pops in, then the level bars grow.
    private static func popIn(_ built: Built) {
        built.heatmap.play { [weak built] in built?.levelBars.grow() }
    }

    override func createView() -> UIView {
        let theme = theme()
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
        let heading = Label(theme: theme, style: .title, text: strings("stats_title"))
        heading.accessibilityTraits = .header
        let top = ReportButton.titleRow(
            theme: theme, clock: clock, strings: strings, title: heading, open: { [weak self] in self?.report() },
            back: makeBackButton(theme: theme, clock: clock, strings: strings))
        let topRow = Inset.frame(top, leading: 0, trailing: -ReportButton.reach)
        add(topRow, after: 0)
        // Until the first sync went to the end, what is counted here is not the account's whole history.
        let coming = Label(theme: theme, style: .body, text: strings("stats_history_coming"), color: p.textSecond)
        let comingFold = Fold(clock: clock, content: coming, open: sync.state.historyComing)
        add(comingFold, after: 0)
        syncFollowing = sync.news.follow { [weak self, weak comingFold] in
            MainActor.assumeIsolated {
                guard let self else { return }
                comingFold?.show(self.sync.state.historyComing)
            }
        }

        let score = Label(theme: theme, style: TextStyle(font: .sansBold, size: Self.scoreSize))
        let scoreChange = Label(theme: theme, style: TextStyle(font: .sansMedium, size: Self.changeSize), color: p.textSecond)
        let numbers = UIStackView(arrangedSubviews: [score, scoreChange])
        numbers.axis = .horizontal
        numbers.alignment = .lastBaseline
        numbers.spacing = CGFloat(Metrics.spaceXS)
        let hint = Label(theme: theme, style: .captionStrong, text: Self.hintMark, color: p.textSecond)
        hint.textAlignment = .center
        hint.layer.cornerRadius = CGFloat(Self.hint) / 2
        hint.layer.borderWidth = 1
        hint.layer.borderColor = theme.color(p.textSecond).cgColor
        let captionWords = Label(
            theme: theme, style: TextStyle(font: .sans, size: Self.changeSize), text: strings("stats_score"), color: p.textSecond)
        captionWords.numberOfLines = 1
        // The whole line opens the explanation, so the small "i" needs no touch target of its own.
        let caption = PressControl(clock: clock, description: strings("stats_score_hint_open")) { [weak self] in self?.explain() }
        let captionRow = UIStackView(arrangedSubviews: [captionWords, hint])
        captionRow.axis = .horizontal
        captionRow.alignment = .center
        captionRow.spacing = CGFloat(Metrics.spaceS)
        captionRow.isUserInteractionEnabled = false
        captionRow.translatesAutoresizingMaskIntoConstraints = false
        caption.addSubview(captionRow)
        NSLayoutConstraint.activate([
            hint.widthAnchor.constraint(equalToConstant: CGFloat(Self.hint)),
            hint.heightAnchor.constraint(equalToConstant: CGFloat(Self.hint)),
            captionRow.centerXAnchor.constraint(equalTo: caption.centerXAnchor),
            captionRow.centerYAnchor.constraint(equalTo: caption.centerYAnchor),
            captionRow.leadingAnchor.constraint(equalTo: caption.leadingAnchor),
            captionRow.trailingAnchor.constraint(equalTo: caption.trailingAnchor),
            caption.heightAnchor.constraint(greaterThanOrEqualToConstant: CGFloat(IconButton.size)),
            caption.heightAnchor.constraint(greaterThanOrEqualTo: captionRow.heightAnchor),
        ])
        let topLine = Label(theme: theme, style: .caption, color: p.textSecond)
        topLine.textAlignment = .center
        let scoreRow = UIStackView(arrangedSubviews: [numbers, caption, topLine])
        scoreRow.axis = .vertical
        scoreRow.alignment = .center
        scoreRow.alpha = 0
        add(scoreRow, after: Metrics.spaceXXXL)
        let notLoaded = Label(theme: theme, style: .body, text: strings("stats_not_loaded"), color: p.textSecond)
        notLoaded.textAlignment = .center
        notLoaded.isHidden = true
        add(notLoaded, after: 0)

        let days = section()
        days.addArrangedSubview(RowGroup.heading(theme: theme, text: strings("stats_days")))
        let daysCard = PressControl(clock: clock, description: nil) { [weak self] in self?.calendar() }
        daysCard.isAccessibilityElement = false
        theme.rounded(daysCard.layer, color: p.surface, radius: Metrics.corner)
        let tiles = UIStackView()
        tiles.axis = .horizontal
        tiles.distribution = .fillEqually
        let (inARow, inARowCaption) = dayTile(theme, tiles, DaysInARow.caption(strings, 0))
        let (longest, longestCaption) = dayTile(theme, tiles, DaysInARow.longestCaption(strings, 0))
        let trained = dayTile(theme, tiles, strings("stats_days_trained")).number
        let heatmap = Heatmap(theme: theme, clock: clock, strings: strings)
        let calendarButton = Button(theme: theme, clock: clock, kind: .secondary, title: strings("stats_open_calendar")) { [weak self] in
            self?.calendar()
        }
        let cardColumn = UIStackView(arrangedSubviews: [tiles, heatmap, calendarButton])
        cardColumn.axis = .vertical
        cardColumn.spacing = CGFloat(Metrics.spaceL)
        cardColumn.translatesAutoresizingMaskIntoConstraints = false
        daysCard.addSubview(cardColumn)
        let pad = CGFloat(Metrics.spaceL)
        NSLayoutConstraint.activate([
            heatmap.heightAnchor.constraint(equalToConstant: CGFloat(Heatmap.height)),
            cardColumn.topAnchor.constraint(equalTo: daysCard.topAnchor, constant: pad),
            cardColumn.bottomAnchor.constraint(equalTo: daysCard.bottomAnchor, constant: -pad),
            cardColumn.leadingAnchor.constraint(equalTo: daysCard.leadingAnchor, constant: edge),
            cardColumn.trailingAnchor.constraint(equalTo: daysCard.trailingAnchor, constant: -edge),
        ])
        days.setCustomSpacing(CGFloat(Metrics.spaceS), after: days.arrangedSubviews[0])
        days.addArrangedSubview(daysCard)
        add(days, after: 0)

        let levels = section()
        levels.addArrangedSubview(RowGroup.heading(theme: theme, text: strings("stats_levels")))
        let levelBars = LevelBars(theme: theme, clock: clock, strings: strings)
        levelBars.onLevelTap = { [weak self] in self?.openLevel($0) }
        let levelsCard = UIStackView(arrangedSubviews: [levelBars])
        levelsCard.isLayoutMarginsRelativeArrangement = true
        levelsCard.directionalLayoutMargins = NSDirectionalEdgeInsets(top: pad, leading: edge, bottom: pad, trailing: edge)
        theme.rounded(levelsCard.layer, color: p.surface, radius: Metrics.corner)
        levels.setCustomSpacing(CGFloat(Metrics.spaceS), after: levels.arrangedSubviews[0])
        levels.addArrangedSubview(levelsCard)
        add(levels, after: 0)

        let records = section()
        add(records, after: 0)
        let levelUps = section()
        add(levelUps, after: 0)
        let repeatSection = section()
        add(repeatSection, after: 0)

        let time = section()
        let dayTime = RowGroup.row(
            theme: theme, clock: clock, icon: RowIcons.of(RowIcons.clock, p.accent), title: strings("stats_day_time"), onPress: {})
        let allTime = RowGroup.row(
            theme: theme, clock: clock, icon: RowIcons.of(RowIcons.hourglass, p.accent), title: strings("stats_all_time"), onPress: {})
        let sessions = RowGroup.row(
            theme: theme, clock: clock, icon: RowIcons.of(RowIcons.sessions, p.accent), title: strings("stats_sessions"), onPress: {})
        [dayTime, allTime, sessions].forEach(Self.quiet)
        RowGroup.add(to: time, theme: theme, heading: strings("stats_time"), rows: [dayTime, allTime, sessions])
        add(time, after: 0)

        let root = StatsRoot()
        root.backgroundColor = theme.color(p.background)
        let scroll = ScreenScroll(column: column)
        scroll.pin(in: root)
        root.onShown = { [weak self] in self?.reload() }
        root.addSubview(DayFollower { [weak self] in self?.reload() })

        let built = Built(
            theme: theme, root: root, scroll: scroll, score: score, scoreChange: scoreChange, topLine: topLine, notLoaded: notLoaded,
            inARow: inARow, inARowCaption: inARowCaption, longest: longest, longestCaption: longestCaption, trained: trained,
            heatmap: heatmap, levelBars: levelBars, records: records, levelUps: levelUps, repeatSection: repeatSection,
            dayTime: dayTime, allTime: allTime, sessions: sessions, sections: [scoreRow, days, levels, records, levelUps, time]
        )
        self.built = built
        allParts = [topRow, scoreRow, days, levels, records, levelUps, repeatSection, time]
        if let summary { show(summary) }
        return root
    }

    /// Opens the explanation of how the score is counted.
    private func explain() {
        guard !stepsBackInside, let built else { return }
        let dialog = NoteDialog(
            theme: built.theme, clock: clock, strings: strings, title: strings("stats_score_hint_title"), text: strings("stats_score_hint"))
        explanation = dialog
        dialog.show(in: built.root)
    }

    private func reload() {
        loads += 1
        let asked = loads
        load { [weak self] loaded in
            guard let self, asked == self.loads else { return }
            switch loaded {
            case .success(let summary): self.show(summary)
            // The failure is in the device log. Numbers shown before stay; with none yet, a calm
            // line says they could not be read.
            case .failure:
                guard let built = self.built else { return }
                built.opens = false
                if let shown = self.summary { self.settle(built, shown.totals) } else { built.notLoaded.isHidden = false }
            }
        }
    }

    /// Scrolls to where the screen was when it was saved, once the numbers are in.
    private func restoreScroll() {
        guard let y = restoredScrollY, let scroll = built?.scroll, scroll.bounds.height > 0 else { return }
        restoredScrollY = nil
        scroll.restore(y)
    }

    /// Fills the milestones card and the recent level-ups of `summary`; both are rebuilt on each load.
    private func showRecords(_ built: Built, _ summary: StatsSummary) {
        let records = summary.records
        built.records.arrangedSubviews.forEach { $0.removeFromSuperview() }
        if !records.milestones.isEmpty {
            RowGroup.add(
                to: built.records, theme: built.theme, heading: strings("stats_milestones"),
                rows: records.milestones.map { nextMilestone(built.theme, $0) })
        }
        built.records.isHidden = records.milestones.isEmpty
        built.levelUps.arrangedSubviews.forEach { $0.removeFromSuperview() }
        if !records.recentLevelUps.isEmpty {
            RowGroup.add(
                to: built.levelUps, theme: built.theme, heading: strings("stats_recent_level_ups"),
                rows: records.recentLevelUps.map { levelUp(built.theme, $0, today: summary.today) })
        }
        built.levelUps.isHidden = records.recentLevelUps.isEmpty
    }

    /// Fills the worth-repeating section of `summary`: each passage with the words that slipped,
    /// and one button naming them that repeats them all. Rebuilt on each load; hidden when none.
    private func showRepeat(_ built: Built, _ summary: StatsSummary) {
        let section = built.repeatSection
        section.arrangedSubviews.forEach { $0.removeFromSuperview() }
        let toRepeat = summary.repeatPassages
        if toRepeat.isEmpty { return }
        let rows = toRepeat.map { passage -> UIView in
            let row = ListRow(theme: built.theme, clock: clock, title: passage.address) {}
            Self.quiet(row)
            if !passage.slippedWords.isEmpty {
                row.subtitle = strings.format("finish_slipped_words", passage.slippedWords.joined(separator: ", "))
            }
            return row
        }
        RowGroup.add(to: section, theme: built.theme, heading: strings("finish_worth_repeating"), rows: rows)
        let ids = toRepeat.map(\.id)
        let label =
            toRepeat.count == 1
            ? strings.format("finish_repeat_one", toRepeat[0].address) : strings.plural("stats_repeat_weakest", toRepeat.count)
        let button = Button(theme: built.theme, clock: clock, kind: .secondary, title: label) { [weak self] in self?.repeatPassages(ids) }
        section.setCustomSpacing(CGFloat(Metrics.spaceL), after: section.arrangedSubviews[section.arrangedSubviews.count - 1])
        section.addArrangedSubview(button)
    }

    /// The way to the next milestone of a kind: its goal alone ("10 days in a row"), a bar of the
    /// way there and "34 of 50".
    private func nextMilestone(_ theme: Theme, _ progress: Milestone.Progress) -> UIView {
        let name = Label(theme: theme, style: .bodyStrong, text: MilestoneText.name(strings, progress.next))
        let bar = GoalBar(theme: theme, fraction: Float(progress.amount) / Float(max(progress.target, 1)))
        let line = Label(
            theme: theme, style: .caption,
            text: strings.format("stats_milestone_progress", amount(progress, progress.amount), amount(progress, progress.target)),
            color: theme.palette.textSecond)
        let column = UIStackView(arrangedSubviews: [name, bar, line])
        column.axis = .vertical
        column.setCustomSpacing(CGFloat(Metrics.spaceS), after: name)
        column.setCustomSpacing(CGFloat(Metrics.spaceXS), after: bar)
        let edge = CGFloat(Metrics.screenEdge)
        column.isLayoutMarginsRelativeArrangement = true
        column.directionalLayoutMargins = NSDirectionalEdgeInsets(
            top: CGFloat(Metrics.spaceM), leading: edge, bottom: CGFloat(Metrics.spaceL), trailing: edge)
        column.isAccessibilityElement = true
        column.accessibilityLabel = "\(name.text ?? ""). \(line.text ?? "")"
        bar.heightAnchor.constraint(equalToConstant: CGFloat(Self.goalHeight)).isActive = true
        return column
    }

    /// `value` of `progress`'s kind in words: time trained as a duration, the rest as a number.
    private func amount(_ progress: Milestone.Progress, _ value: Int64) -> String {
        if case .trainingHours = progress.next { return strings.duration(value) }
        return "\(value)"
    }

    /// A recent level-up: the passage's name, the day it rose on (today, yesterday or the date), its level as dots.
    private func levelUp(_ theme: Theme, _ up: LevelUp, today: LocalDate) -> UIView {
        let row = ListRow(theme: theme, clock: clock, title: up.name) {}
        Self.quiet(row)
        row.subtitle =
            switch up.day {
            case today: strings("stats_day_today")
            case today.plusDays(-1): strings("stats_day_yesterday")
            default: dayLabel(up.day, today: today, locale: strings.locale)
            }
        let dots = LevelDots(theme: theme, level: up.level.number)
        NSLayoutConstraint.activate([
            dots.widthAnchor.constraint(equalToConstant: CGFloat(RowGroup.icon)),
            dots.heightAnchor.constraint(equalToConstant: CGFloat(RowGroup.icon)),
        ])
        row.setLeading(dots, gap: Metrics.spaceL)
        let level = Label(
            theme: theme, style: .captionStrong, text: strings.format("stats_level", up.level.number), color: theme.palette.accent)
        level.setContentHuggingPriority(.required, for: .horizontal)
        level.setContentCompressionResistancePriority(.required, for: .horizontal)
        row.setTrailing(level)
        return row
    }

    /// A row that only shows something: it takes no touch and reads as text.
    private static func quiet(_ row: ListRow) {
        row.isUserInteractionEnabled = false
        row.accessibilityTraits = .staticText
    }

    /// A part of the page, a wide gap below the one above it, unseen until the numbers are read.
    private func section() -> UIStackView {
        let section = UIStackView()
        section.axis = .vertical
        section.alpha = 0
        section.isLayoutMarginsRelativeArrangement = true
        section.directionalLayoutMargins = NSDirectionalEdgeInsets(top: CGFloat(Metrics.spaceXXL), leading: 0, bottom: 0, trailing: 0)
        return section
    }

    /// A number of the days card, large in the accent over its `caption`, in a third of `row`;
    /// returns the number and the caption.
    private func dayTile(_ theme: Theme, _ row: UIStackView, _ caption: String) -> (number: Label, caption: Label) {
        let number = Label(theme: theme, style: .display, color: theme.palette.accent)
        number.textAlignment = .center
        let words = Label(theme: theme, style: .caption, text: caption, color: theme.palette.textSecond)
        words.textAlignment = .center
        let tile = UIStackView(arrangedSubviews: [number, words])
        tile.axis = .vertical
        tile.isUserInteractionEnabled = false
        row.addArrangedSubview(tile)
        return (number, words)
    }

    /// A row's value at its end, with `changePercent` beside it when it moved.
    private func value(_ built: Built, _ text: String, _ changePercent: Int?) -> UIView {
        let theme = built.theme
        let row = UIStackView(arrangedSubviews: [Label(theme: theme, style: .bodyStrong, text: text)])
        row.axis = .horizontal
        row.alignment = .center
        row.spacing = CGFloat(Metrics.spaceXS)
        if let changePercent, changePercent != 0 {
            row.addArrangedSubview(
                Label(
                    theme: theme, style: .captionStrong, text: strings.format("stats_percent", signed(changePercent)),
                    color: StatTiles.changeColor(theme, changePercent)))
        }
        // The value keeps its one line at the row's end; the row's title gives way.
        for label in row.arrangedSubviews {
            label.setContentCompressionResistancePriority(.required, for: .horizontal)
            label.setContentHuggingPriority(.required, for: .horizontal)
        }
        return row
    }

    static func scrollY(_ state: JsonObject) -> CGFloat? {
        guard case .decimal(let y)? = state[scrollKey] else { return nil }
        return CGFloat(y)
    }

    private static let scrollKey = "scrollY"

    /// The height of a next milestone's bar, in points.
    private static let goalHeight: Float = 10

    private static let scoreSize: Float = 50
    private static let changeSize: Float = 20

    /// The side of the "i" beside the score's caption, in points.
    private static let hint: Float = 22
    private static let hintMark = "i"

    /// The score with its thousands apart by a space, "1 284".
    static func grouped(_ n: Int) -> String {
        let digits = String(abs(n))
        var out = ""
        for (i, digit) in digits.enumerated() {
            if i > 0 && (digits.count - i) % 3 == 0 { out.append(" ") }
            out.append(digit)
        }
        return n < 0 ? "-" + out : out
    }
}

/// The stats screen's own view: tells `onShown` each time it comes into a window, and while there each time its data changes (`ShownData`).
@MainActor
private final class StatsRoot: UIView {
    var onShown: () -> Void = {}
    private let shown = ShownData()

    override func didMoveToWindow() {
        super.didMoveToWindow()
        shown.moved(self) { [weak self] in self?.onShown() }
    }
}
