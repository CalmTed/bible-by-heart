import Core
import UIKit

/// The days trained in one `month`, as the old app showed them: the month's name between an arrow
/// back and one forward, then its days, each trained one shaded by how long it was trained, and
/// under them what was trained in the month. The arrows and a sideways swipe go to the nearest
/// month before or after with a day trained (`Core.CalendarScreen`), and are quiet when there is
/// none. Under a sideways drag the month and its name follow the finger and the next month slides
/// in beside them, settling on a spring; with no month that way they resist and bounce back. The
/// arrows turn the same way. A tap on a trained day runs `openDay`; the bug runs `report`. `load`
/// hands over the days trained, on the main thread, each time the screen comes into sight.
@MainActor
final class CalendarScreen: Screen {
    private let theme: () -> Theme
    private let clock: FrameClock
    private let strings: Strings
    private let load: (_ onLoaded: @escaping (Result<CalendarDays, any Error>) -> Void) -> Void
    let openDay: (LocalDate) -> Void
    let report: () -> Void

    /// The month shown.
    private(set) var month: YearMonth

    /// The days trained; nil until they are first loaded.
    private(set) var calendar: CalendarDays?

    /// Counts the loads asked for, so only the newest one's answer is shown.
    private var loads = 0

    private var restoredScrollY: CGFloat?
    private var scroll: ScreenScroll?
    private var name: Label?
    private var back: IconButton?
    private var forward: IconButton?
    private var days: MonthPage?

    /// The month beside the one shown, sliding in under a drag, and its name.
    private var besideDays: MonthPage?
    private var besideName: Label?

    /// The month `besideDays` shows; nil until one is shown.
    private var besideMonth: YearMonth?
    private var turn: SideTurn?
    private var names: UIView?
    private var root: TurnFrame?
    private var allParts: [UIView] = []

    init(
        kind: String,
        theme: @escaping () -> Theme,
        clock: FrameClock,
        strings: Strings,
        month: YearMonth,
        load: @escaping (_ onLoaded: @escaping (Result<CalendarDays, any Error>) -> Void) -> Void,
        openDay: @escaping (LocalDate) -> Void,
        report: @escaping () -> Void,
        restoredScrollY: CGFloat? = nil
    ) {
        self.theme = theme
        self.clock = clock
        self.strings = strings
        self.month = month
        self.load = load
        self.openDay = openDay
        self.report = report
        self.restoredScrollY = restoredScrollY
        super.init(kind: kind)
    }

    override func save(into state: inout JsonObject) {
        state[Self.monthKey] = .string(month.description)
        if let y = scroll?.contentOffset.y ?? restoredScrollY { state[Self.scrollKey] = .decimal(Double(y)) }
    }

    override func parts() -> [UIView] { allParts }

    /// Shows `month`.
    func turnTo(_ month: YearMonth) {
        self.month = month
        show()
    }

    /// Goes to the nearest month before (or, `forward`, after) the one shown that has a day trained.
    func step(forward: Bool) {
        guard let next = neighbour(forward: forward) else { return }
        month = next
        show()
    }

    private func neighbour(forward: Bool) -> YearMonth? { Core.CalendarScreen.neighbour(month, calendar?.time, forward: forward) }

    /// Shows the days trained, `calendar`.
    func show(_ calendar: CalendarDays) {
        self.calendar = calendar
        besideMonth = nil
        show()
    }

    private func title(_ month: YearMonth) -> String {
        let format = DateFormatter()
        format.locale = strings.locale
        let monthName = format.standaloneMonthSymbols[month.month - 1].capitalized(with: strings.locale)
        return strings.format("calendar_month", monthName, month.year)
    }

    private func show() {
        guard let name else { return }
        let title = title(month)
        name.show(title)
        guard let calendar else { return }
        days?.show(month, name: title, calendar: calendar)
        if let back { quiet(back, neighbour(forward: false) == nil) }
        if let forward { quiet(forward, neighbour(forward: true) == nil) }
        restoreScroll()
    }

    private func quiet(_ button: UIControl, _ quiet: Bool) {
        button.isEnabled = !quiet
        button.alpha = quiet ? CGFloat(Metrics.disabledAlpha) : 1
    }

    /// Places the month shown `offset` points from its place, its name as far across the name's
    /// own room, and the month the drag goes toward beside them.
    private func place(_ offset: Float) {
        guard let days, let name, let besideDays, let besideName, let root, let names else { return }
        let width = root.bounds.width
        let nameWidth = names.bounds.width
        let shift = CGFloat(offset)
        let nameShift = width > 0 ? shift * nameWidth / width : 0
        days.transform = CGAffineTransform(translationX: shift, y: 0)
        name.transform = CGAffineTransform(translationX: nameShift, y: 0)
        guard offset != 0, let calendar, let beside = neighbour(forward: offset < 0) else {
            besideDays.isHidden = true
            besideName.isHidden = true
            return
        }
        let side: CGFloat = offset < 0 ? 1 : -1
        if beside != besideMonth {
            besideMonth = beside
            let title = title(beside)
            besideDays.show(beside, name: title, calendar: calendar)
            besideName.show(title)
        }
        besideDays.transform = CGAffineTransform(translationX: shift + side * width, y: 0)
        besideName.transform = CGAffineTransform(translationX: nameShift + side * nameWidth, y: 0)
        besideDays.isHidden = false
        besideName.isHidden = false
    }

    override func createView() -> UIView {
        let theme = theme()
        let p = theme.palette
        let edge = CGFloat(Metrics.screenEdge)

        let column = UIStackView()
        column.axis = .vertical
        column.isLayoutMarginsRelativeArrangement = true
        column.directionalLayoutMargins = NSDirectionalEdgeInsets(top: CGFloat(TopInset.gap), leading: edge, bottom: 0, trailing: edge)
        let heading = Label(theme: theme, style: .title, text: strings("calendar_title"))
        heading.accessibilityTraits = .header
        let top = ReportButton.titleRow(
            theme: theme, clock: clock, strings: strings, title: heading, open: { [weak self] in self?.report() },
            back: makeBackButton(theme: theme, clock: clock, strings: strings))
        let topRow = Inset.frame(top, leading: 0, trailing: -ReportButton.reach)
        column.addArrangedSubview(topRow)

        let back = IconButton(
            clock: clock, icon: ArtworkView(ChevronIcon.of(p.text, forward: false), theme: theme, height: IconButton.icon),
            description: strings("calendar_month_before")
        ) { [weak self] in self?.go(forward: false) }
        let forward = IconButton(
            clock: clock, icon: ArtworkView(ChevronIcon.of(p.text, forward: true), theme: theme, height: IconButton.icon),
            description: strings("calendar_month_after")
        ) { [weak self] in self?.go(forward: true) }
        let name = Label(theme: theme, style: .heading)
        name.textAlignment = .center
        name.accessibilityTraits = .header
        let besideName = Label(theme: theme, style: .heading)
        besideName.textAlignment = .center
        besideName.isHidden = true
        besideName.isAccessibilityElement = false
        let names = UIView()
        names.clipsToBounds = true
        for label in [name, besideName] {
            label.translatesAutoresizingMaskIntoConstraints = false
            names.addSubview(label)
            NSLayoutConstraint.activate([
                label.topAnchor.constraint(equalTo: names.topAnchor),
                label.bottomAnchor.constraint(equalTo: names.bottomAnchor),
                label.leadingAnchor.constraint(equalTo: names.leadingAnchor),
                label.trailingAnchor.constraint(equalTo: names.trailingAnchor),
            ])
        }
        let monthRow = UIStackView(arrangedSubviews: [back, names, forward])
        monthRow.axis = .horizontal
        monthRow.alignment = .center
        column.setCustomSpacing(CGFloat(Metrics.spaceXL), after: topRow)
        column.addArrangedSubview(monthRow)

        let days = MonthPage(theme: theme, strings: strings) { [weak self] in self?.openDay($0) }
        let besideDays = MonthPage(theme: theme, strings: strings) { _ in }
        besideDays.isHidden = true
        besideDays.accessibilityElementsHidden = true
        // The two months lie on one another; the one beside is moved a screen's width aside.
        let stage = UIView()
        for page in [days, besideDays] {
            page.translatesAutoresizingMaskIntoConstraints = false
            stage.addSubview(page)
            NSLayoutConstraint.activate([
                page.topAnchor.constraint(equalTo: stage.topAnchor),
                page.leadingAnchor.constraint(equalTo: stage.leadingAnchor),
                page.trailingAnchor.constraint(equalTo: stage.trailingAnchor),
            ])
        }
        days.bottomAnchor.constraint(equalTo: stage.bottomAnchor).isActive = true
        besideDays.bottomAnchor.constraint(lessThanOrEqualTo: stage.bottomAnchor).isActive = true
        column.setCustomSpacing(CGFloat(Metrics.spaceM), after: monthRow)
        column.addArrangedSubview(stage)
        self.name = name
        self.besideName = besideName
        self.besideDays = besideDays
        self.back = back
        self.forward = forward
        self.days = days
        self.names = names

        let root = TurnFrame()
        root.backgroundColor = theme.color(p.background)
        let scroll = ScreenScroll(column: column)
        self.scroll = scroll
        scroll.pin(in: root)
        self.root = root
        let turn = SideTurn(
            clock: clock, width: { [weak root] in Float(root?.bounds.width ?? 0) }, besideShown: true,
            can: { [weak self] forward in self?.neighbour(forward: forward) != nil },
            place: { [weak self] in self?.place($0) },
            turn: { [weak self] in self?.step(forward: $0) }
        )
        root.turn = turn
        self.turn = turn
        root.onShown = { [weak self] in self?.reload() }
        // Until the days are loaded both arrows are quiet: there is nowhere known to go.
        quiet(back, true)
        quiet(forward, true)
        allParts = [topRow, monthRow, stage]
        show()
        return root
    }

    /// Turns to the month before or after with a day trained, sliding as a drag does.
    private func go(forward: Bool) {
        if let turn { turn.go(forward: forward) } else { step(forward: forward) }
    }

    private func reload() {
        loads += 1
        let asked = loads
        load { [weak self] loaded in
            guard let self, asked == self.loads else { return }
            // The calendar stays empty when the days cannot be read; the failure is in the device log.
            if case .success(let calendar) = loaded { self.show(calendar) }
        }
    }

    /// Scrolls to where the screen was when it was saved, once the days are in.
    private func restoreScroll() {
        guard let y = restoredScrollY, let scroll, scroll.bounds.height > 0 else { return }
        restoredScrollY = nil
        scroll.restore(y)
    }

    /// The month a saved calendar showed, this month when none was saved.
    static func month(_ state: JsonObject, now: YearMonth) -> YearMonth {
        guard case .string(let saved)? = state[monthKey] else { return now }
        return Core.CalendarScreen.month(saved: saved, now: now)
    }

    static func scrollY(_ state: JsonObject) -> CGFloat? {
        guard case .decimal(let y)? = state[scrollKey] else { return nil }
        return CGFloat(y)
    }

    private static let monthKey = "month"
    private static let scrollKey = "scrollY"
}
