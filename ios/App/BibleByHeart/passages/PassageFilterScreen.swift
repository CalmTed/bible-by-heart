import Core
import UIKit

/// What the passage list hides: the run of levels it shows, and a chip for each tag and
/// translation the saved passages, which `loadPassages` hands over with the stored filter, have;
/// the archive and the passages without a tag are rows with a switch of their own. A filled chip
/// or a switch that is on is shown, a plain one or a switch that is off hidden; a tap switches
/// it. Each change goes to `changed` at once and to `chooseFilter`, which stores it and calls
/// back on the main thread once it is stored. The screen starts from the filter `shown` gives,
/// when it gives one, rather than the stored one, which may still be on its way to the store.
/// The bug runs `report`.
@MainActor
final class PassageFilterScreen: Screen {
    private let theme: () -> Theme
    private let clock: FrameClock
    private let strings: Strings
    private let loadPassages: PassageListScreen.Load
    private let chooseFilter: (PassageFilter, @escaping () -> Void) -> Void
    let changed: (PassageFilter) -> Void
    private let shown: () -> PassageFilter?
    let report: () -> Void

    /// The scroll position to restore once the choices are in; nil once restored or when none was saved.
    private var restoredScrollY: CGFloat?

    private var allParts: [UIView] = []
    private var scroll: ScreenScroll?

    /// The shown filter; nil until it is loaded.
    private(set) var filter: PassageFilter?

    /// The filter being stored, while a write is under way; one write at a time, so they land in order.
    private var storing: PassageFilter?

    /// Each chip with whether a filter shows what it stands for, to paint it again after a change.
    private var chips: [(chip: Chip, shows: (PassageFilter) -> Bool)] = []
    private var toggles: [(toggle: Toggle, row: ListRow, shows: (PassageFilter) -> Bool)] = []

    /// The run of levels the filter shows; nil until the filter is loaded.
    private var levels: RangeSwitch?

    init(
        kind: String,
        theme: @escaping () -> Theme,
        clock: FrameClock,
        strings: Strings,
        loadPassages: @escaping PassageListScreen.Load,
        chooseFilter: @escaping (PassageFilter, @escaping () -> Void) -> Void,
        changed: @escaping (PassageFilter) -> Void,
        shown: @escaping () -> PassageFilter?,
        report: @escaping () -> Void,
        restoredScrollY: CGFloat? = nil
    ) {
        self.theme = theme
        self.clock = clock
        self.strings = strings
        self.loadPassages = loadPassages
        self.chooseFilter = chooseFilter
        self.changed = changed
        self.shown = shown
        self.report = report
        self.restoredScrollY = restoredScrollY
        super.init(kind: kind)
    }

    override func createView() -> UIView {
        let theme = theme()
        let edge = CGFloat(Metrics.screenEdge)
        let root = UIView()
        root.backgroundColor = theme.color(theme.palette.background)

        let column = UIStackView()
        column.axis = .vertical
        column.isLayoutMarginsRelativeArrangement = true
        column.directionalLayoutMargins = NSDirectionalEdgeInsets(top: CGFloat(TopInset.gap), leading: edge, bottom: 0, trailing: edge)
        let scroll = ScreenScroll(column: column)
        self.scroll = scroll
        scroll.pin(in: root)

        let title = Label(theme: theme, style: .title, text: strings("passage_filters_title"))
        title.accessibilityTraits = .header
        let titleRow = ReportButton.titleRow(
            theme: theme, clock: clock, strings: strings, title: title,
            open: { [weak self] in self?.report() },
            back: makeBackButton(theme: theme, clock: clock, strings: strings))
        column.addArrangedSubview(Inset.frame(titleRow, leading: 0, trailing: -ReportButton.reach))
        allParts = column.arrangedSubviews

        loadPassages { [weak self, weak column] loaded in
            guard let self, let column else { return }
            switch loaded {
            case .success(let saved):
                self.filter = self.shown() ?? saved.filter
                self.showChoices(column, saved.choices)
                if let y = self.restoredScrollY {
                    self.restoredScrollY = nil
                    self.scroll?.restore(y)
                }
            case .failure:
                // The failure is in the device log already.
                let missing = Label(
                    theme: theme, style: .body, text: self.strings("passage_filters_not_loaded"), color: theme.palette.attention)
                self.add(missing, to: column, gap: Metrics.spaceXL)
                self.allParts = column.arrangedSubviews
            }
        }
        return root
    }

    override func save(into state: inout JsonObject) {
        guard let scroll else { return }
        state[Self.scrollKey] = .decimal(Double(scroll.contentOffset.y))
    }

    /// How far the screen was scrolled when `state` was saved; nil when it was not.
    static func scrollY(_ state: JsonObject) -> CGFloat? {
        guard case .decimal(let y)? = state[scrollKey] else { return nil }
        return CGFloat(y)
    }

    private static let scrollKey = "scrollY"

    override func parts() -> [UIView] { allParts }

    /// A choice's `name`, whether a filter `shows` what it stands for, and the filter a tap makes of one.
    private struct Option {
        let name: String
        let shows: (PassageFilter) -> Bool
        let switched: (PassageFilter) -> PassageFilter
    }

    /// Adds the sections of the filter: the level run, the tags as chips, the archive and the
    /// passages without a tag as rows of their own, then the translations.
    private func showChoices(_ column: UIStackView, _ choices: FilterChoices) {
        let theme = theme()
        levelSection(column, theme)
        let tags = choices.tags.map { tag in
            Option(name: tag.name, shows: { !$0.hiddenTagIds.contains(tag.id) }) { filter in
                var next = filter
                next.hiddenTagIds = Self.switched(filter.hiddenTagIds, tag.id)
                return next
            }
        }
        var other: [Option] = []
        if choices.archived {
            other.append(
                Option(name: strings("passage_filters_archived"), shows: { !$0.hideArchived }) { filter in
                    var next = filter
                    next.hideArchived.toggle()
                    return next
                })
        }
        if choices.untagged {
            other.append(
                Option(name: strings("passage_filters_untagged"), shows: { !$0.hideUntagged }) { filter in
                    var next = filter
                    next.hideUntagged.toggle()
                    return next
                })
        }
        if tags.isEmpty {
            add(RowGroup.heading(theme: theme, text: strings("passage_filters_tags")), to: column, gap: Metrics.spaceXXL)
            let none = Label(theme: theme, style: .body, text: strings("passage_filters_no_tags"), color: theme.palette.textSecond)
            add(none, to: column, gap: Metrics.spaceS)
        } else {
            chipSection(column, theme, heading: strings("passage_filters_tags"), options: tags)
        }
        if !other.isEmpty { rowSection(column, theme, heading: strings("passage_filters_other"), options: other) }
        let hiddenTranslations = filter?.hiddenTranslationIds ?? []
        if choices.translations.count > 1 || choices.translations.contains(where: { hiddenTranslations.contains($0.id) }) {
            chipSection(
                column, theme, heading: strings("passage_filters_translations"),
                options: choices.translations.map { translation in
                    Option(name: translation.name, shows: { !$0.hiddenTranslationIds.contains(translation.id) }) { filter in
                        var next = filter
                        next.hiddenTranslationIds = Self.switched(filter.hiddenTranslationIds, translation.id)
                        return next
                    }
                })
        }
        allParts = column.arrangedSubviews
    }

    /// A section of rows, each with a switch that shows or hides its kind of passage.
    private func rowSection(_ column: UIStackView, _ theme: Theme, heading: String, options: [Option]) {
        let rows = options.map { option -> ListRow in
            let on = filter.map(option.shows) ?? true
            let row = ListRow(theme: theme, clock: clock, title: option.name) { [weak self] in self?.change(option.switched) }
            let toggle = Toggle(theme: theme, clock: clock, on: on)
            row.setTrailing(toggle)
            Self.mark(row, on: on)
            toggles.append((toggle, row, option.shows))
            return row
        }
        RowGroup.add(to: column, theme: theme, heading: heading, rows: rows)
    }

    private func chipSection(_ column: UIStackView, _ theme: Theme, heading: String, options: [Option]) {
        add(RowGroup.heading(theme: theme, text: heading), to: column, gap: Metrics.spaceXXL)
        let flow = ChipFlow(gap: Metrics.spaceS)
        for option in options {
            let chip = Chip(theme: theme, clock: clock, title: option.name) { [weak self] in self?.change(option.switched) }
            chip.isSelected = filter.map(option.shows) ?? true
            chips.append((chip, option.shows))
            flow.addSubview(chip)
        }
        add(flow, to: column, gap: Metrics.spaceM)
    }

    /// A section with a switch over the five levels showing the filter's run, which a tap or a drag changes.
    private func levelSection(_ column: UIStackView, _ theme: Theme) {
        add(RowGroup.heading(theme: theme, text: strings("passage_list_sort_level")), to: column, gap: Metrics.spaceXXL)
        let all = PassageLevel.allCases
        let range = RangeSwitch(
            theme: theme, clock: clock, names: all.map { String($0.number) },
            onTap: { [weak self] i in
                self?.change { filter in
                    var next = filter
                    next.levels = filter.levels.tapped(all[i])
                    return next
                }
            },
            onDrag: { [weak self] from, to in
                self?.change { filter in
                    var next = filter
                    next.levels = (try? LevelRange(all[from], all[to])) ?? filter.levels
                    return next
                }
            }
        )
        if let levels = filter?.levels { range.show(from: levels.from.rawValue - 1, to: levels.to.rawValue - 1) }
        levels = range
        add(range, to: column, gap: Metrics.spaceM)
    }

    /// Shows the filter `switched` makes of the shown one, hands it on and stores it.
    private func change(_ switched: (PassageFilter) -> PassageFilter) {
        guard let current = filter else { return }
        let next = switched(current)
        guard next != current else { return }
        filter = next
        for (chip, shows) in chips { chip.isSelected = shows(next) }
        for (toggle, row, shows) in toggles {
            toggle.isOn = shows(next)
            Self.mark(row, on: toggle.isOn)
        }
        levels?.show(from: next.levels.from.rawValue - 1, to: next.levels.to.rawValue - 1)
        changed(next)
        store()
    }

    /// Stores the shown filter, and again if it changed while being stored.
    private func store() {
        guard storing == nil, let current = filter else { return }
        storing = current
        chooseFilter(current) { [weak self] in
            guard let self else { return }
            self.storing = nil
            if self.filter != current { self.store() }
        }
    }

    /// Adds `view` to the end of `column`, `gap` points below the view before it.
    private func add(_ view: UIView, to column: UIStackView, gap: Float) {
        if let last = column.arrangedSubviews.last { column.setCustomSpacing(CGFloat(gap), after: last) }
        column.addArrangedSubview(view)
    }

    /// Tells VoiceOver whether the row's switch is on.
    private static func mark(_ row: ListRow, on: Bool) {
        row.accessibilityTraits = on ? [.button, .selected] : .button
    }

    nonisolated private static func switched(_ ids: Set<String>, _ id: String) -> Set<String> {
        ids.contains(id) ? ids.subtracting([id]) : ids.union([id])
    }
}
