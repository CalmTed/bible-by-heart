import Core
import UIKit

/// The end of a training session, `sessionId`: "Well done", how long it took and how many passages,
/// the days trained in a row in amber, and a block celebrating the milestone the session reached,
/// if any, which bursts confetti with a happy vibration as often as it is tapped; then a row for
/// each passage trained, with its level as five small steps and its minutes. A passage that
/// slipped says it is worth repeating soon, with the words that slipped. No count of slips
/// anywhere. Continue, in thumb reach, runs `continueOn`; above it, only when some passage is worth
/// repeating, Repeat … now runs `repeatPassages` with those passages' ids. A tap on a row runs
/// `open` with its passage's id, and the bug `report`.
///
/// A level earned in the session is offered at once in a card with a gradient outline, one card for
/// all such passages: its choice runs `takeLevels` with their ids, which calls back once they are
/// stored, and the card settles into a quiet one saying they are at their new levels; Not yet puts
/// the card away for this screen, `declined`, and leaves each level offered on its passage. A level
/// taken by itself is only said, in the quiet card. After the first one, a card under it asks how far
/// levels rise by themselves; a choice runs `chooseTarget`, which calls back once it is stored, and the
/// card goes.
///
/// `load` hands over the summary, on the main thread, each time the screen comes into sight, so a
/// level changed in a passage opened from here shows on the way back.
@MainActor
final class FinishScreen: Screen {
    private let theme: () -> Theme
    private let clock: FrameClock
    private let strings: Strings
    let sessionId: String
    private let load: (_ onLoaded: @escaping (Result<FinishSummary, any Error>) -> Void) -> Void
    let continueOn: () -> Void
    let repeatPassages: (_ passageIds: [String]) -> Void
    let open: (_ passageId: String) -> Void
    let takeLevels: (_ passageIds: [String], _ onStored: @escaping () -> Void) -> Void
    let chooseTarget: (_ target: LevelTarget, _ onStored: @escaping () -> Void) -> Void
    /// Allow or Later was chosen for the request to allow notifications; the answer is stored by the caller.
    let notifications: (_ allow: Bool) -> Void
    let report: () -> Void

    /// Not yet was chosen for the levels offered: they are no longer offered on this screen.
    private(set) var declined: Bool

    /// Allow or Later was chosen on this screen: the request is no longer shown here.
    private var notificationsAnswered = false

    /// What the screen shows; nil until it is first loaded.
    private(set) var summary: FinishSummary?

    /// Counts the loads asked for, so only the newest one's answer is shown.
    private var loads = 0

    /// How far the screen was scrolled when it was saved, until the passages are in to scroll to.
    private var restoredScrollY: CGFloat?

    private var builtTheme: Theme?
    private var scroll: ScreenScroll?
    private var column: UIStackView?
    private var line: Label?
    private var days: Label?
    private var celebration: Button?
    private var confetti: Confetti?
    private var levels: UIStackView?
    private var trained: UIStackView?
    private var repeatButton: Button?
    private var allParts: [UIView] = []

    /// The levels' height while it settles after a choice, and the constraint it moves; nil when it is not settling.
    private var levelsHeight: AnimatedValue?
    private var levelsConstraint: NSLayoutConstraint?

    /// The next summary shown settles the levels into their new height instead of jumping.
    private var settleNext = false

    init(
        kind: String,
        theme: @escaping () -> Theme,
        clock: FrameClock,
        strings: Strings,
        sessionId: String,
        declined: Bool,
        load: @escaping (_ onLoaded: @escaping (Result<FinishSummary, any Error>) -> Void) -> Void,
        continueOn: @escaping () -> Void,
        repeatPassages: @escaping (_ passageIds: [String]) -> Void,
        open: @escaping (_ passageId: String) -> Void,
        takeLevels: @escaping (_ passageIds: [String], _ onStored: @escaping () -> Void) -> Void,
        chooseTarget: @escaping (_ target: LevelTarget, _ onStored: @escaping () -> Void) -> Void,
        notifications: @escaping (_ allow: Bool) -> Void,
        report: @escaping () -> Void,
        restoredScrollY: CGFloat? = nil
    ) {
        self.theme = theme
        self.clock = clock
        self.strings = strings
        self.sessionId = sessionId
        self.declined = declined
        self.load = load
        self.continueOn = continueOn
        self.repeatPassages = repeatPassages
        self.open = open
        self.takeLevels = takeLevels
        self.chooseTarget = chooseTarget
        self.notifications = notifications
        self.report = report
        self.restoredScrollY = restoredScrollY
        super.init(kind: kind)
    }

    override func save(into state: inout JsonObject) {
        state[Self.sessionIdKey] = .string(sessionId)
        state[Self.declinedKey] = .boolean(declined)
        if let y = scroll?.contentOffset.y ?? restoredScrollY { state[Self.scrollKey] = .decimal(Double(y)) }
    }

    override func parts() -> [UIView] { allParts }

    /// Shows `summary`: the line about the session, the days in a row and the passages.
    func show(_ summary: FinishSummary) {
        self.summary = summary
        guard let theme = builtTheme, let trained else { return }
        if let line {
            line.show(
                strings.format(
                    "finish_time_and_passages",
                    strings.duration(summary.timeMs),
                    strings.plural("finish_passages", summary.passages.count)
                ))
            // A session with no passage left to show has nothing to sum up.
            line.alpha = summary.passages.isEmpty ? 0 : 1
        }
        if let days {
            days.show(DaysInARow.text(strings, summary.streak.days))
            days.isHidden = summary.streak.days <= 0
        }
        if let celebration {
            celebration.title = summary.milestone.map { MilestoneText.celebration(strings, $0) } ?? ""
            celebration.isHidden = summary.milestone == nil
        }
        showRepeat(summary)
        if settleNext {
            settleNext = false
            settleLevels { self.showLevels(theme, summary) }
        } else {
            showLevels(theme, summary)
        }
        trained.arrangedSubviews.forEach { $0.removeFromSuperview() }
        if !summary.passages.isEmpty {
            let heading = Label(theme: theme, style: .overline, text: strings("finish_trained"), color: theme.palette.textSecond)
            heading.accessibilityTraits = .header
            trained.addArrangedSubview(heading)
            for passage in summary.passages {
                trained.setCustomSpacing(CGFloat(Metrics.spaceS), after: trained.arrangedSubviews[trained.arrangedSubviews.count - 1])
                trained.addArrangedSubview(row(theme, passage))
            }
        }
        restoreScroll()
    }

    override func createView() -> UIView {
        let theme = theme()
        builtTheme = theme
        let p = theme.palette
        let edge = CGFloat(Metrics.screenEdge)

        let column = UIStackView()
        column.axis = .vertical
        column.isLayoutMarginsRelativeArrangement = true
        column.directionalLayoutMargins = NSDirectionalEdgeInsets(
            top: CGFloat(TopInset.gap), leading: edge, bottom: CGFloat(Metrics.spaceXL), trailing: edge
        )
        self.column = column
        func add(_ view: UIView, after gap: Float) {
            if let last = column.arrangedSubviews.last { column.setCustomSpacing(CGFloat(gap), after: last) }
            column.addArrangedSubview(view)
        }

        let top = ReportButton.titleRow(
            theme: theme, clock: clock, strings: strings, title: UIView(),
            open: { [weak self] in
                self?.report()
            }, back: makeBackButton(theme: theme, clock: clock, strings: strings))
        add(Inset.frame(top, leading: 0, trailing: -ReportButton.reach), after: 0)
        let cup = ArtworkView(TrophyCup.of(p.trophy), theme: theme, height: Self.cupSize)
        let cupRow = UIView()
        cup.translatesAutoresizingMaskIntoConstraints = false
        cupRow.addSubview(cup)
        NSLayoutConstraint.activate([
            cup.topAnchor.constraint(equalTo: cupRow.topAnchor),
            cup.bottomAnchor.constraint(equalTo: cupRow.bottomAnchor),
            cup.centerXAnchor.constraint(equalTo: cupRow.centerXAnchor),
            cup.widthAnchor.constraint(equalToConstant: CGFloat(Self.cupSize)),
            cup.heightAnchor.constraint(equalToConstant: CGFloat(Self.cupSize)),
        ])
        add(cupRow, after: 0)
        let title = Label(theme: theme, style: Self.titleStyle, text: strings("finish_title"))
        title.textAlignment = .center
        title.accessibilityTraits = .header
        add(title, after: Metrics.spaceM)
        let line = Label(theme: theme, style: .body, color: p.textSecond)
        line.textAlignment = .center
        line.alpha = 0
        self.line = line
        add(line, after: Metrics.spaceS)
        let days = Label(theme: theme, style: .overline, color: p.accent)
        days.textAlignment = .center
        days.isHidden = true
        self.days = days
        add(days, after: Metrics.spaceXS)
        let celebration = Button(theme: theme, clock: clock, kind: .secondary, title: "") { [weak self] in self?.celebrate() }
        celebration.isHidden = true
        self.celebration = celebration
        add(celebration, after: Metrics.spaceL)
        let levels = UIStackView()
        levels.axis = .vertical
        // Each card stands a wide gap below what is above it.
        levels.spacing = CGFloat(Metrics.spaceXXL)
        levels.isLayoutMarginsRelativeArrangement = true
        levels.directionalLayoutMargins = NSDirectionalEdgeInsets(top: CGFloat(Metrics.spaceXXL), leading: 0, bottom: 0, trailing: 0)
        levels.isHidden = true
        levels.clipsToBounds = true
        self.levels = levels
        add(levels, after: 0)
        let trained = UIStackView()
        trained.axis = .vertical
        self.trained = trained
        add(trained, after: Metrics.spaceXXL)

        let root = FinishRoot()
        root.backgroundColor = theme.color(p.background)
        let scroll = ScreenScroll(column: column)
        self.scroll = scroll
        scroll.translatesAutoresizingMaskIntoConstraints = false
        root.addSubview(scroll)

        let repeatButton = Button(theme: theme, clock: clock, kind: .secondary, title: "") { [weak self] in
            guard let self, let shown = self.summary else { return }
            self.repeatPassages(shown.toRepeat.map(\.id))
        }
        repeatButton.isHidden = true
        self.repeatButton = repeatButton
        let continueButton = Button(theme: theme, clock: clock, title: strings("finish_continue")) { [weak self] in self?.continueOn() }
        // Hidden, the repeat button takes no room, its gap above Continue neither.
        let footer = UIStackView(arrangedSubviews: [repeatButton, continueButton])
        footer.axis = .vertical
        footer.spacing = CGFloat(Metrics.spaceS)
        footer.isLayoutMarginsRelativeArrangement = true
        footer.backgroundColor = theme.color(p.background)
        footer.translatesAutoresizingMaskIntoConstraints = false
        root.addSubview(footer)
        // The footer reaches the screen's bottom: Continue stays one gap above the home indicator.
        let placeFooter = { [weak root, weak footer] in
            guard let root, let footer else { return }
            footer.directionalLayoutMargins = NSDirectionalEdgeInsets(
                top: CGFloat(Metrics.spaceM), leading: edge,
                bottom: CGFloat(BottomInset.gap) + root.safeAreaInsets.bottom, trailing: edge
            )
        }
        placeFooter()
        root.onInsets = placeFooter
        let confetti = Confetti(theme: theme, clock: clock)
        self.confetti = confetti
        confetti.translatesAutoresizingMaskIntoConstraints = false
        root.addSubview(confetti)
        NSLayoutConstraint.activate([
            scroll.topAnchor.constraint(equalTo: root.safeAreaLayoutGuide.topAnchor),
            scroll.leadingAnchor.constraint(equalTo: root.leadingAnchor),
            scroll.trailingAnchor.constraint(equalTo: root.trailingAnchor),
            scroll.bottomAnchor.constraint(equalTo: footer.topAnchor),
            footer.leadingAnchor.constraint(equalTo: root.leadingAnchor),
            footer.trailingAnchor.constraint(equalTo: root.trailingAnchor),
            footer.bottomAnchor.constraint(equalTo: root.bottomAnchor),
            confetti.topAnchor.constraint(equalTo: root.topAnchor),
            confetti.bottomAnchor.constraint(equalTo: root.bottomAnchor),
            confetti.leadingAnchor.constraint(equalTo: root.leadingAnchor),
            confetti.trailingAnchor.constraint(equalTo: root.trailingAnchor),
        ])
        root.onShown = { [weak self] in self?.reload() }

        allParts = [column.arrangedSubviews[0], cupRow, title, line, days, celebration, levels, trained, footer]
        if let summary { show(summary) }
        return root
    }

    /// Bursts confetti from the celebration block, with a happy vibration when the person lets the app vibrate.
    func celebrate() {
        guard let celebration, let confetti else { return }
        confetti.burst(from: celebration)
        if summary?.haptics != false { HappyVibration.play() }
    }

    private func reload() {
        loads += 1
        let asked = loads
        load { [weak self] loaded in
            guard let self, asked == self.loads else { return }
            switch loaded {
            case .success(let summary): self.show(summary)
            // The failure is in the device log; the screen keeps what it showed.
            case .failure: self.settleNext = false
            }
        }
    }

    /// Scrolls to where the screen was when it was saved, once the passages are in.
    private func restoreScroll() {
        guard let y = restoredScrollY, let scroll, scroll.bounds.height > 0 else { return }
        restoredScrollY = nil
        scroll.restore(y)
    }

    /// Repeat … again above Continue, only when some passage is worth repeating: named by its
    /// address when it is one, else by how many there are.
    private func showRepeat(_ summary: FinishSummary) {
        guard let repeatButton else { return }
        let toRepeat = summary.toRepeat
        repeatButton.title =
            switch toRepeat.count {
            case 0: ""
            case 1: strings.format("finish_repeat_one", toRepeat[0].address)
            default: strings.plural("finish_repeat_these", toRepeat.count)
            }
        repeatButton.isHidden = toRepeat.isEmpty
    }

    /// The levels earned in the session: the card offering them, unless `declined`, and the quiet
    /// one saying those taken; before them, the request to allow notifications.
    private func showLevels(_ theme: Theme, _ summary: FinishSummary) {
        guard let levels else { return }
        levels.arrangedSubviews.forEach { $0.removeFromSuperview() }
        var cards: [UIView] = []
        if summary.askNotifications && !notificationsAnswered { cards.append(notificationsCard(theme)) }
        let offered = declined ? [] : summary.offered
        if !offered.isEmpty { cards.append(offerCard(theme, offered)) }
        if !summary.risen.isEmpty { cards.append(risenCard(theme, summary.risen)) }
        if summary.askLevelTarget { cards.append(targetCard(theme)) }
        cards.forEach(levels.addArrangedSubview)
        levels.isHidden = cards.isEmpty
    }

    /// The request to allow notifications, with the reason for it: reminders need them to show.
    private func notificationsCard(_ theme: Theme) -> UIView {
        let card = Card(theme: theme)
        card.addArrangedSubview(Label(theme: theme, style: .heading, text: strings("finish_notifications_title")))
        add(
            Label(theme: theme, style: .body, text: strings("finish_notifications_line"), color: theme.palette.textSecond), to: card,
            after: Metrics.spaceXS)
        let allow = Button(theme: theme, clock: clock, title: strings("finish_notifications_allow")) { [weak self] in
            self?.answerNotifications(true, theme)
        }
        let later = Button(theme: theme, clock: clock, kind: .secondary, title: strings("finish_notifications_later")) { [weak self] in
            self?.answerNotifications(false, theme)
        }
        add(Self.choice(later, allow), to: card, after: Metrics.spaceL)
        return card
    }

    private func answerNotifications(_ allow: Bool, _ theme: Theme) {
        notificationsAnswered = true
        notifications(allow)
        if let shown = summary { settleLevels { self.showLevels(theme, shown) } }
    }

    /// The levels earned and not yet taken, in a card with a gradient outline: for one passage the
    /// steps, why it is ready and Train at level N beside Not yet; for several a row each and one
    /// choice for all of them.
    private func offerCard(_ theme: Theme, _ offered: [FinishedPassage]) -> UIView {
        let p = theme.palette
        let card = OutlinedCard(theme: theme)
        let one = offered.count == 1 ? offered[0] : nil
        card.addArrangedSubview(
            Label(theme: theme, style: .overline, text: strings(one != nil ? "finish_new_level" : "finish_new_levels"), color: p.accent))
        let heading = one.map { strings.format("finish_ready_for_level", $0.address, $0.maxLevel) } ?? strings("finish_ready_for_levels")
        add(Label(theme: theme, style: .heading, text: heading), to: card, after: Metrics.spaceXS)
        let ids = offered.map(\.id)
        let takeTitle = one.map { strings.format("finish_train_at_level", $0.maxLevel) } ?? strings("finish_train_at_levels")
        weak var pressed: Button?
        let take = Button(theme: theme, clock: clock, title: takeTitle) { [weak self] in
            pressed?.isEnabled = false
            self?.takeLevels(ids) { [weak self] in
                self?.settleNext = true
                self?.reload()
            }
        }
        let notYet = Button(theme: theme, clock: clock, kind: .secondary, title: strings("finish_not_yet")) { [weak self] in
            guard let self else { return }
            self.declined = true
            if let shown = self.summary { self.settleLevels { self.showLevels(theme, shown) } }
        }
        pressed = take
        if let one {
            add(Self.leading(FinishSteps(theme: theme, strings: strings, passage: one, big: true)), to: card, after: Metrics.spaceM)
            let runs = TestRules.perfectRunToLevelUp
            add(
                Label(theme: theme, style: .body, text: strings.plural("finish_level_why", runs, one.maxLevel), color: p.textSecond),
                to: card, after: Metrics.spaceM)
            add(Self.choice(notYet, take), to: card, after: Metrics.spaceL)
        } else {
            for passage in offered { add(levelRow(theme, passage), to: card, after: Metrics.spaceM) }
            add(take, to: card, after: Metrics.spaceL)
            add(notYet, to: card, after: Metrics.spaceS)
        }
        return card
    }

    /// The levels earned and taken, only said in a quiet card: the steps for one passage, a row each for several.
    private func risenCard(_ theme: Theme, _ risen: [FinishedPassage]) -> UIView {
        let card = Card(theme: theme)
        let one = risen.count == 1 ? risen[0] : nil
        card.addArrangedSubview(
            Label(
                theme: theme, style: .overline, text: strings(one != nil ? "finish_new_level" : "finish_new_levels"),
                color: theme.palette.accent))
        let heading = one.map { strings.format("finish_at_level_now", $0.address, $0.level) } ?? strings("finish_at_levels_now")
        add(Label(theme: theme, style: .heading, text: heading), to: card, after: Metrics.spaceXS)
        if let one {
            add(Self.leading(FinishSteps(theme: theme, strings: strings, passage: one, big: true)), to: card, after: Metrics.spaceM)
        } else {
            for passage in risen { add(levelRow(theme, passage), to: card, after: Metrics.spaceM) }
        }
        return card
    }

    /// The question how far levels rise by themselves, in a card with a gradient outline: one button a target.
    private func targetCard(_ theme: Theme) -> UIView {
        let card = OutlinedCard(theme: theme)
        card.addArrangedSubview(Label(theme: theme, style: .heading, text: strings("level_target_title")))
        add(
            Label(theme: theme, style: .body, text: strings("level_target_line"), color: theme.palette.textSecond), to: card,
            after: Metrics.spaceXS)
        for (index, target) in LevelTarget.allCases.enumerated() {
            let button = Button(theme: theme, clock: clock, kind: .secondary, title: LevelTargetText.choice(strings, target)) {
                [weak self, weak card] in
                // One choice is stored: the others are off until the card goes.
                card?.isUserInteractionEnabled = false
                self?.chooseTarget(target) { [weak self] in
                    self?.settleNext = true
                    self?.reload()
                }
            }
            add(button, to: card, after: index == 0 ? Metrics.spaceL : Metrics.spaceS)
        }
        return card
    }

    /// One passage in a card of several: its address, its level as small steps, and the level it earned.
    private func levelRow(_ theme: Theme, _ passage: FinishedPassage) -> UIView {
        let address = Label(theme: theme, style: .bodyStrong, text: passage.address)
        let level = Label(
            theme: theme, style: .captionStrong, text: strings.format("finish_row_level", passage.maxLevel), color: theme.palette.accent)
        level.textAlignment = .right
        return Self.rowLine(
            address, FinishSteps(theme: theme, strings: strings, passage: passage, big: false), level, endWidth: Self.levelWidth)
    }

    /// Runs `change` on the levels and moves their height from what it was to what `change`
    /// leaves, on the move spring, so the passages below slide instead of jumping.
    private func settleLevels(_ change: @escaping () -> Void) {
        guard let levels, let column, levels.window != nil, column.bounds.width > 0 else { return change() }
        let from = levels.isHidden ? 0 : levels.bounds.height
        levelsHeight?.stop()
        levelsHeight = nil
        levelsConstraint?.isActive = false
        levelsConstraint = nil
        change()
        let width = column.bounds.width - column.directionalLayoutMargins.leading - column.directionalLayoutMargins.trailing
        let to =
            levels.isHidden
            ? 0
            : levels.systemLayoutSizeFitting(
                CGSize(width: width, height: UIView.layoutFittingCompressedSize.height),
                withHorizontalFittingPriority: .required, verticalFittingPriority: .fittingSizeLevel
            ).height
        if from == to { return }
        let shown = !levels.isHidden
        levels.isHidden = false
        let constraint = levels.heightAnchor.constraint(equalToConstant: from)
        constraint.isActive = true
        levelsConstraint = constraint
        let height = AnimatedValue(clock: clock, initial: Float(from), threshold: 0.5) { [weak column] value in
            constraint.constant = CGFloat(value)
            column?.layoutIfNeeded()
        }
        levelsHeight = height
        height.animateTo(Float(to), spring: Motion.move) { [weak self, weak levels] in
            constraint.isActive = false
            levels?.isHidden = !shown
            self?.levelsHeight = nil
            self?.levelsConstraint = nil
        }
    }

    /// One trained passage: its address, its level as small steps and its minutes; when its rest
    /// lengthened, when it comes next; a red line if worth repeating.
    private func row(_ theme: Theme, _ passage: FinishedPassage) -> UIView {
        let p = theme.palette
        let row = PassageRow(clock: clock) { [weak self] in self?.open(passage.id) }
        theme.rounded(row.layer, color: p.surface, radius: Metrics.corner)
        let content = UIStackView()
        content.axis = .vertical
        content.isUserInteractionEnabled = false
        content.isLayoutMarginsRelativeArrangement = true
        let pad = CGFloat(Metrics.spaceL)
        content.directionalLayoutMargins = NSDirectionalEdgeInsets(
            top: CGFloat(Metrics.spaceM), leading: pad, bottom: CGFloat(Metrics.spaceM), trailing: pad)
        let address = Label(theme: theme, style: .bodyStrong, text: passage.address)
        let time = Label(theme: theme, style: .caption, text: strings.duration(passage.timeMs), color: p.textSecond)
        time.textAlignment = .right
        let steps = FinishSteps(theme: theme, strings: strings, passage: passage, big: false)
        content.addArrangedSubview(Self.rowLine(address, steps, time, endWidth: Self.timeWidth))
        var said = [passage.address, steps.accessibilityLabel ?? "", time.text ?? ""]
        if let again = passage.againInDays {
            let next = Label(theme: theme, style: .caption, text: strings.plural("finish_again_in", again), color: p.textSecond)
            add(next, to: content, after: Metrics.spaceXS)
            said.append(next.text ?? "")
        }
        if passage.worthRepeating {
            let worth = Label(theme: theme, style: .captionStrong, text: strings("finish_worth_repeating"), color: p.attention)
            add(worth, to: content, after: Metrics.spaceXS)
            said.append(worth.text ?? "")
            if !passage.slippedWords.isEmpty {
                let words = Label(
                    theme: theme, style: Self.slipped,
                    text: strings.format("finish_slipped_words", passage.slippedWords.joined(separator: ", ")), color: p.textSecond
                )
                content.addArrangedSubview(words)
                said.append(words.text ?? "")
            }
        }
        row.accessibilityLabel = said.filter { !$0.isEmpty }.joined(separator: ", ")
        content.translatesAutoresizingMaskIntoConstraints = false
        row.addSubview(content)
        NSLayoutConstraint.activate([
            content.topAnchor.constraint(equalTo: row.topAnchor),
            content.bottomAnchor.constraint(equalTo: row.bottomAnchor),
            content.leadingAnchor.constraint(equalTo: row.leadingAnchor),
            content.trailingAnchor.constraint(equalTo: row.trailingAnchor),
        ])
        return row
    }

    /// Adds `view` to `stack`, `gap` points below what is there already.
    private func add(_ view: UIView, to stack: UIStackView, after gap: Float) {
        if let last = stack.arrangedSubviews.last { stack.setCustomSpacing(CGFloat(gap), after: last) }
        stack.addArrangedSubview(view)
    }

    /// `address` taking the room left, then `steps`, then `end` in a column `endWidth` wide.
    private static func rowLine(_ address: UIView, _ steps: UIView, _ end: UIView, endWidth: Float) -> UIView {
        address.setContentHuggingPriority(.defaultLow, for: .horizontal)
        address.setContentCompressionResistancePriority(.defaultLow, for: .horizontal)
        steps.setContentHuggingPriority(.required, for: .horizontal)
        steps.setContentCompressionResistancePriority(.required, for: .horizontal)
        let line = UIStackView(arrangedSubviews: [address, steps, end])
        line.axis = .horizontal
        line.alignment = .center
        end.widthAnchor.constraint(equalToConstant: CGFloat(endWidth)).isActive = true
        return line
    }

    /// `view` at the start of a row as wide as the card, its own size.
    private static func leading(_ view: UIView) -> UIView {
        let row = UIStackView(arrangedSubviews: [view, UIView()])
        row.axis = .horizontal
        return row
    }

    /// The row of a choice: `quiet` on the start, `main` beside it with a larger share of the width.
    private static func choice(_ quiet: UIView, _ main: UIView) -> UIView {
        let row = UIStackView(arrangedSubviews: [quiet, main])
        row.axis = .horizontal
        row.spacing = CGFloat(Metrics.spaceS)
        row.alignment = .fill
        main.widthAnchor.constraint(equalTo: quiet.widthAnchor, multiplier: CGFloat(takeShare / notYetShare)).isActive = true
        return row
    }

    /// The session id saved in `state`; empty when there is none.
    static func sessionId(_ state: JsonObject) -> String {
        guard case .string(let id)? = state[sessionIdKey] else { return "" }
        return id
    }

    /// Whether Not yet was chosen, as saved in `state`.
    static func declined(_ state: JsonObject) -> Bool {
        guard case .boolean(let declined)? = state[declinedKey] else { return false }
        return declined
    }

    /// How far the screen was scrolled when `state` was saved; nil when it was not.
    static func scrollY(_ state: JsonObject) -> CGFloat? {
        guard case .decimal(let y)? = state[scrollKey] else { return nil }
        return CGFloat(y)
    }

    private static let sessionIdKey = "sessionId"
    private static let declinedKey = "declined"
    private static let scrollKey = "scrollY"

    /// The cup's side, in points: big enough to anchor the eye, small enough to leave the content in sight.
    private static let cupSize: Float = 140

    /// The heading's style, larger than a screen title's: the session is done.
    private static let titleStyle = TextStyle(font: .sansBold, size: 32, allCaps: true)

    /// The slipped words' style: scripture, but quieter than a passage read in full.
    private static let slipped = TextStyle(font: .sans, size: 15, lineSpacing: 1.4)

    /// The column of a time, in points.
    private static let timeWidth: Float = 80

    /// The earned level's column in a card of several, in points.
    private static let levelWidth: Float = 64

    /// How the row of one passage's choice shares its width: Train at level N gets more.
    private static let notYetShare: Float = 1
    private static let takeShare: Float = 1.4
}

/// The screen's own view: tells `onInsets` when the safe area changes and `onShown` each time it
/// comes into a window.
@MainActor
private final class FinishRoot: UIView {
    var onInsets: () -> Void = {}
    var onShown: () -> Void = {}

    override func safeAreaInsetsDidChange() {
        super.safeAreaInsetsDidChange()
        onInsets()
    }

    override func didMoveToWindow() {
        super.didMoveToWindow()
        if window != nil { onShown() }
    }
}

/// A card with the accent gradient as its outline, for what is offered to take.
@MainActor
private final class OutlinedCard: UIStackView {
    private let ring: CAGradientLayer
    private let inside: CALayer

    init(theme: Theme) {
        let outline = theme.gradientOutline(radius: Metrics.corner)
        ring = outline.ring
        inside = outline.inside
        super.init(frame: .zero)
        axis = .vertical
        let edge = CGFloat(Metrics.screenEdge)
        isLayoutMarginsRelativeArrangement = true
        directionalLayoutMargins = NSDirectionalEdgeInsets(top: edge, leading: edge, bottom: edge, trailing: edge)
        layer.insertSublayer(ring, at: 0)
    }

    required init(coder: NSCoder) { fatalError("built in code only") }

    override func layoutSubviews() {
        super.layoutSubviews()
        CATransaction.begin()
        CATransaction.setDisableActions(true)
        ring.frame = bounds
        let outline = CGFloat(Metrics.outline)
        inside.frame = bounds.insetBy(dx: outline, dy: outline)
        CATransaction.commit()
    }
}

/// A trained passage's row, which sinks under the finger and opens the passage.
@MainActor
private final class PassageRow: PressControl {}

/// Five round steps: up to the passage's level filled, up to its highest earned ringed, the rest
/// empty; small dots in a row, or `big` ones with their numbers in a card.
@MainActor
private final class FinishSteps: UIView {
    private let big: Bool
    private let side: CGFloat
    private let gap: CGFloat
    private var steps: [CALayer] = []
    private var numbers: [Label] = []

    init(theme: Theme, strings: Strings, passage: FinishedPassage, big: Bool) {
        self.big = big
        let side = big ? Self.bigStep : Self.step
        self.side = CGFloat(side)
        gap = CGFloat(big ? Self.bigStepGap : Self.stepGap)
        super.init(frame: .zero)
        isAccessibilityElement = true
        accessibilityLabel = strings.format("passage_editor_level_step", passage.level)
        let radius = side / 2
        for step in 1...PassageLevel.allCases.count {
            let filled = step <= passage.level
            let shape: CALayer
            if filled {
                shape = theme.gradient(radius: radius)
            } else if step <= passage.maxLevel {
                shape = theme.gradientOutline(radius: radius).ring
            } else {
                shape = CALayer()
                theme.rounded(shape, color: theme.palette.emptyMark, radius: radius)
            }
            layer.addSublayer(shape)
            steps.append(shape)
            if big {
                let number = Label(
                    theme: theme, style: .captionStrong, text: String(step),
                    color: filled ? theme.palette.onAccent : theme.palette.textSecond)
                number.textAlignment = .center
                addSubview(number)
                numbers.append(number)
            }
        }
    }

    required init?(coder: NSCoder) { nil }

    override var intrinsicContentSize: CGSize {
        let count = CGFloat(steps.count)
        // Small dots keep a gap before the first one too, apart from the address.
        let gaps = big ? count - 1 : count
        return CGSize(width: side * count + gap * gaps, height: side)
    }

    override func layoutSubviews() {
        super.layoutSubviews()
        CATransaction.begin()
        CATransaction.setDisableActions(true)
        var x: CGFloat = big ? 0 : gap
        let y = (bounds.height - side) / 2
        for (i, step) in steps.enumerated() {
            let frame = CGRect(x: x, y: y, width: side, height: side)
            step.frame = frame
            if let inside = step.sublayers?.first {
                let outline = CGFloat(Metrics.outline)
                inside.frame = CGRect(origin: .zero, size: frame.size).insetBy(dx: outline, dy: outline)
            }
            if numbers.indices.contains(i) { numbers[i].frame = frame }
            x += side + gap
        }
        CATransaction.commit()
    }

    /// A small step's side and the room before it, in points.
    private static let step: Float = 8
    private static let stepGap: Float = 3

    /// A step's side and the room between two in a level card, in points.
    private static let bigStep: Float = 26
    private static let bigStepGap: Float = 8
}
