import Core
import UIKit

/// The person's saved passages, which `loadPassages` hands over with the chosen order each time
/// the list comes into view (see `PassageList.refreshed`), as cards (see `PassageList`), with a
/// search field above them and a button beside it that opens the choice of order;
/// `chooseOrder` stores a new order and calls back on the main thread once it is stored. A tap
/// on a card runs `open` with its passage's id; a long press shows its whole text, or only its
/// first line again, and `showWholeText` stores that and calls back on the main thread once it
/// is stored.
/// The funnel beside the search runs `filters`; the passages the stored filter hides, or the one
/// `filterBy` hands over, are left out, and a line under the cards says how many and why.
/// A card swiped right uncovers the action that puts the chosen tag on its passage or takes it
/// off, or archives it or takes it out of the archive when no tag is chosen; swiped left, the
/// action that archives it, or deletes an archived one after asking. `change` stores each
/// change, one at a time in the order they are made, and calls back on the main thread once it
/// is stored.
/// The plus at the bottom offers the two ways to add a passage: from the suggestions, which runs
/// `suggested`, and by hand, which runs `byHand`. The bug runs `report`.
@MainActor
final class PassageListScreen: Screen {
    typealias Load = (@escaping (Result<SavedPassages, any Error>) -> Void) -> Void

    private let theme: () -> Theme
    private let clock: FrameClock
    private let strings: Strings
    private let loadPassages: Load
    private let chooseOrder: (PassageOrder, @escaping () -> Void) -> Void
    private let showWholeText: (String, Bool, @escaping () -> Void) -> Void
    private let change: (String, PassageChange, @escaping () -> Void) -> Void
    let open: (String) -> Void
    let filters: () -> Void
    let suggested: () -> Void
    let byHand: () -> Void
    let report: () -> Void

    private var allParts: [UIView] = []

    /// Every saved passage, in `order`; nil until they are loaded.
    private var all: [ListedPassage]?
    private var order: PassageOrder = .address

    /// What the list hides.
    private(set) var filter = PassageFilter()

    /// The filter the list shows, once it is known: loaded from the store or handed over; nil before.
    var knownFilter: PassageFilter? { all != nil || filterHandedOver ? filter : nil }

    /// The filter was handed over by `filterBy`, so the stored one, still loading, does not replace it.
    private var filterHandedOver = false

    /// The order being stored, while a write is under way; one write at a time, so they land in order.
    private var storingOrder: PassageOrder?

    /// The dialogs while they are on the screen: each takes itself away once it has faded out.
    private weak var sortDialog: Dialog?
    private weak var addDialog: Dialog?
    private weak var removeDialog: Dialog?

    private var root: ListRoot?
    private var search: Input?
    private var empty: Label?
    private var emptyRoom: UIView?
    private var table: CardTable?
    private var add: RoundButton?
    private var cards: CardSource?
    private var rows: MovingRows?
    private var keyboard: KeyboardRoom?

    /// How far the open keyboard reaches up into the screen; 0 while it is closed.
    private var keyboardHeight: CGFloat = 0

    /// Passages whose whole-text choice is being stored; one write each at a time, so they land in order.
    private var storing = Set<String>()

    /// The tag a swipe puts on a passage; nil for the archive.
    private var swipeTag: Tag?

    /// Changes shown and not yet confirmed stored, oldest first; one is stored at a time, so they land in order.
    private var pendingChanges: [(id: String, change: PassageChange)] = []
    private var storingChange = false

    /// Whether the order and the filter were read from the store; they are read once.
    private var settingsRead = false

    /// How many reads were started; a read that is not the latest one is dropped.
    private var loads = 0

    /// The scroll position to restore once the cards are in; nil once restored or when none was saved.
    private var restoredScrollY: CGFloat?

    /// The levels the list shows, in place of the stored filter's; nil keeps the stored ones.
    private let levels: LevelRange?

    init(
        kind: String,
        theme: @escaping () -> Theme,
        clock: FrameClock,
        strings: Strings,
        loadPassages: @escaping Load,
        chooseOrder: @escaping (PassageOrder, @escaping () -> Void) -> Void,
        showWholeText: @escaping (String, Bool, @escaping () -> Void) -> Void,
        change: @escaping (String, PassageChange, @escaping () -> Void) -> Void,
        open: @escaping (String) -> Void,
        filters: @escaping () -> Void,
        suggested: @escaping () -> Void,
        byHand: @escaping () -> Void,
        report: @escaping () -> Void,
        levels: LevelRange? = nil,
        restoredScrollY: CGFloat? = nil
    ) {
        self.restoredScrollY = restoredScrollY
        self.levels = levels
        self.theme = theme
        self.clock = clock
        self.strings = strings
        self.loadPassages = loadPassages
        self.chooseOrder = chooseOrder
        self.showWholeText = showWholeText
        self.change = change
        self.open = open
        self.filters = filters
        self.suggested = suggested
        self.byHand = byHand
        self.report = report
        super.init(kind: kind)
    }

    override func createView() -> UIView {
        let theme = theme()
        let edge = CGFloat(Metrics.screenEdge)
        let root = ListRoot()
        self.root = root
        root.backgroundColor = theme.color(theme.palette.background)

        let title = Label(theme: theme, style: .title, text: strings("passage_list_title"))
        title.accessibilityTraits = .header
        let titleRow = ReportButton.titleRow(
            theme: theme, clock: clock, strings: strings, title: title,
            open: { [weak self] in self?.report() },
            back: makeBackButton(theme: theme, clock: clock, strings: strings))

        let search = Input(theme: theme, hint: strings("passage_list_search"))
        // An id lets the typed search come back when the screen is built again.
        search.restorationIdentifier = "search"
        search.returnKeyType = .search
        search.accessibilityLabel = strings("passage_list_search")
        search.addAction(UIAction { [weak self] _ in self?.showFound() }, for: .editingChanged)
        // Return closes the keyboard.
        search.addAction(UIAction { _ in }, for: .editingDidEndOnExit)
        self.search = search
        let sort = IconButton(
            clock: clock, icon: ArtworkView(SortIcon.of(theme.palette.text), theme: theme, height: IconButton.icon),
            description: strings("passage_list_sort")
        ) { [weak self] in self?.openSort() }
        let funnel = IconButton(
            clock: clock, icon: ArtworkView(FilterIcon.of(theme.palette.text), theme: theme, height: IconButton.icon),
            description: strings("passage_filters_title")
        ) { [weak self] in self?.filters() }
        let searchRow = UIStackView(arrangedSubviews: [search, sort, funnel])
        searchRow.axis = .horizontal
        searchRow.alignment = .center
        searchRow.setCustomSpacing(CGFloat(Metrics.spaceS), after: search)
        search.setContentHuggingPriority(.defaultLow, for: .horizontal)

        let empty = Label(theme: theme, style: .body, color: theme.palette.textSecond)
        self.empty = empty
        // The label sits in a frame of its own, which is what hides, so a hidden line leaves no room.
        let emptyRoom = Inset.frame(empty, leading: edge, trailing: edge)
        emptyRoom.isHidden = true
        self.emptyRoom = emptyRoom

        let cards = CardSource(theme: theme, clock: clock, strings: strings)
        self.cards = cards
        cards.fill = { [weak self] cell, item in self?.fill(cell, item) }
        let table = CardTable(frame: .zero, style: .plain)
        self.table = table
        rows = MovingRows(table: table, clock: clock) { cell in
            if let cell = cell as? PassageCell {
                guard let row = cell.row, let id = cell.card?.passage?.id else { return nil }
                return (id, row)
            }
            return (cell is EsvCell ? Self.esvUnderCards : Self.underCards, cell.contentView)
        }
        table.dataSource = cards
        table.register(PassageCell.self, forCellReuseIdentifier: PassageCell.id)
        table.register(HiddenCell.self, forCellReuseIdentifier: HiddenCell.id)
        table.register(EsvCell.self, forCellReuseIdentifier: EsvCell.id)
        table.backgroundColor = .clear
        table.separatorStyle = .none
        table.showsVerticalScrollIndicator = false
        table.rowHeight = UITableView.automaticDimension
        table.estimatedRowHeight = 96
        table.contentInsetAdjustmentBehavior = .never
        // The gap above the first card scrolls away with it.
        table.tableHeaderView = UIView(frame: CGRect(x: 0, y: 0, width: 0, height: CGFloat(Metrics.spaceL)))

        let add = RoundButton(
            theme: theme, clock: clock, icon: ArtworkView(PlusIcon.of(theme.palette.onAccent), theme: theme, height: RoundButton.icon),
            description: strings("passage_list_add")
        ) { [weak self] in self?.openAdd() }
        self.add = add

        let column = UIStackView(arrangedSubviews: [
            Inset.frame(titleRow, leading: edge, trailing: edge - ReportButton.reach),
            Inset.frame(searchRow, leading: edge, trailing: edge),
            emptyRoom,
            table,
        ])
        column.axis = .vertical
        column.setCustomSpacing(CGFloat(Metrics.spaceL), after: column.arrangedSubviews[0])
        column.setCustomSpacing(CGFloat(Metrics.spaceL), after: column.arrangedSubviews[1])
        for part in [column, add] as [UIView] {
            part.translatesAutoresizingMaskIntoConstraints = false
            root.addSubview(part)
        }
        let safe = root.safeAreaLayoutGuide
        NSLayoutConstraint.activate([
            column.topAnchor.constraint(equalTo: safe.topAnchor, constant: CGFloat(TopInset.gap)),
            column.leadingAnchor.constraint(equalTo: root.leadingAnchor),
            column.trailingAnchor.constraint(equalTo: root.trailingAnchor),
            column.bottomAnchor.constraint(equalTo: root.bottomAnchor),
            add.trailingAnchor.constraint(equalTo: root.trailingAnchor, constant: -edge),
            add.bottomAnchor.constraint(equalTo: safe.bottomAnchor, constant: -CGFloat(BottomInset.gap)),
            add.widthAnchor.constraint(equalToConstant: CGFloat(RoundButton.size)),
            add.heightAnchor.constraint(equalToConstant: CGFloat(RoundButton.size)),
        ])
        allParts = [titleRow, searchRow, table]

        root.onInsets = { [weak self] in self?.fitBottom() }
        // Read each time the list comes back into view, the first time too, so a passage trained or
        // changed on another screen shows its new level and last training.
        root.onShown = { [weak self] in
            guard let self else { return }
            // A keyboard that closed while the list was away left no room behind.
            self.keyboardHeight = 0
            self.add?.isHidden = false
            self.fitBottom()
            // A filter chosen over the list: the cards start from where they stood.
            if let rows = self.rows, rows.isAway, let table = self.table {
                table.layoutIfNeeded()
                rows.changed()
            }
            self.reload()
        }
        keyboard = KeyboardRoom(root) { [weak self] height in
            guard let self else { return }
            self.keyboardHeight = height
            // A bottom button not for the typing hides while the keyboard is open.
            self.add?.isHidden = height > 0
            self.fitBottom()
        }
        fitBottom()
        return root
    }

    /// Ends the list above the home indicator or the open keyboard: it scrolls under the add
    /// button, so its last card stays clear of the button.
    private func fitBottom() {
        guard let root, let table else { return }
        let bottom = CGFloat(Metrics.spaceXXXL + RoundButton.size + BottomInset.gap) + max(root.safeAreaInsets.bottom, keyboardHeight)
        table.contentInset = UIEdgeInsets(top: 0, left: 0, bottom: bottom, right: 0)
    }

    /// Scrolls the list to where it was when the screen was saved, once its cards are in.
    private func restoreScroll() {
        guard let y = restoredScrollY, let table, let all, !all.isEmpty, table.bounds.height > 0 else { return }
        restoredScrollY = nil
        table.layoutIfNeeded()
        let end = max(table.contentSize.height + table.contentInset.bottom - table.bounds.height, 0)
        table.contentOffset = CGPoint(x: 0, y: min(y, end))
    }

    override func save(into state: inout JsonObject) {
        guard let table else { return }
        state[Self.scrollKey] = .decimal(Double(table.contentOffset.y))
    }

    /// How far the list was scrolled when `state` was saved; nil when it was not.
    static func scrollY(_ state: JsonObject) -> CGFloat? {
        guard case .decimal(let y)? = state[scrollKey] else { return nil }
        return CGFloat(y)
    }

    private static let scrollKey = "scrollY"

    override func restorePendingViews() {
        super.restorePendingViews()
        // The restored search finds what it found before.
        showFound()
    }

    /// Reads the passages again. The order and the filter come from the store only the first
    /// time; after that the filter, the search and the order the person chose stay as they are.
    /// A read that is overtaken by a later one is dropped.
    private func reload() {
        loads += 1
        let attempt = loads
        loadPassages { [weak self] loaded in
            guard let self, attempt == self.loads else { return }
            switch loaded {
            case .success(let saved):
                if !self.settingsRead {
                    self.order = saved.order
                    if !self.filterHandedOver {
                        var filter = saved.filter
                        if let levels = self.levels { filter.levels = levels }
                        self.filter = filter
                    }
                    self.settingsRead = true
                }
                self.swipeTag = saved.swipeTag
                self.all = PassageList.sorted(
                    PassageList.refreshed(
                        saved.passages, shown: self.all ?? [], pending: self.pendingChanges,
                        storingWholeText: self.storing, tag: self.swipeTag
                    ),
                    self.order
                )
            case .failure:
                // The failure is in the device log already.
                if self.all == nil { self.all = [] }
            }
            self.showFound()
        }
    }

    /// Opens the choice of order over the screen, once the passages and their stored order are
    /// loaded, so the loaded order never replaces a choice; one at a time.
    private func openSort() {
        guard all != nil, sortDialog == nil, let root else { return }
        let choices = PassageOrders.choices
        let dialog = ChoiceDialog(
            theme: theme(), clock: clock, title: strings("passage_list_sort"),
            options: choices.map { strings($0.name) },
            chosen: choices.firstIndex { $0.order == order }
        ) { [weak self] index in self?.sortBy(choices[index].order) }
        sortDialog = dialog
        dialog.show(in: root)
    }

    /// Opens the choice of how to add a passage over the screen; one at a time.
    private func openAdd() {
        guard addDialog == nil, let root else { return }
        let dialog = ChoiceDialog(
            theme: theme(), clock: clock, title: strings("passage_list_add"),
            options: [strings("passage_list_add_suggested"), strings("passage_list_add_by_hand")],
            chosen: nil
        ) { [weak self] index in
            if index == 0 { self?.suggested() } else { self?.byHand() }
        }
        addDialog = dialog
        dialog.show(in: root)
    }

    /// Shows the passages in `chosen` order and stores it.
    private func sortBy(_ chosen: PassageOrder) {
        guard chosen != order else { return }
        order = chosen
        all = all.map { PassageList.sorted($0, chosen) }
        showFound()
        storeOrder()
    }

    /// Stores the shown order, and again if it changed while being stored.
    private func storeOrder() {
        guard storingOrder == nil else { return }
        let stored = order
        storingOrder = stored
        chooseOrder(stored) { [weak self] in
            guard let self else { return }
            self.storingOrder = nil
            if self.order != stored { self.storeOrder() }
        }
    }

    /// Leaves out the passages `chosen` hides from now on.
    func filterBy(_ chosen: PassageFilter) {
        filterHandedOver = true
        guard chosen != filter else { return }
        filter = chosen
        showFound()
    }

    /// Shows the passages the search finds and the filter does not hide, a line saying why there
    /// is none, and a line under them naming how many are hidden and why.
    private func showFound() {
        guard let all, let cards, let table, let empty, let emptyRoom else { return }
        let query = search?.text ?? ""
        let found = PassageList.show(all, filter, query)
        rows?.changing(found.shown.map(\.id) + [Self.underCards, Self.esvUnderCards], still: cards.isOpening)
        cards.show(
            found.shown, hiddenLine: found.hidden > 0 ? hiddenLine(found) : nil,
            namesEsv: EsvCredit.due(found.shown.filter { !$0.text.isEmpty }.map(\.translationId)))
        empty.show(strings(all.isEmpty ? "passage_list_empty" : "passage_list_nothing_found"))
        // With no search typed, the line under the cards says why the list is empty.
        emptyRoom.isHidden = !found.shown.isEmpty || (!all.isEmpty && query.isEmpty)
        handOut(cards, table)
        restoreScroll()
        if table.window != nil && table.bounds.height > 0 {
            table.layoutIfNeeded()
            rows?.changed()
        }
    }

    /// What the line under the cards goes by among the rows that move.
    private static let underCards = "under-cards"
    private static let esvUnderCards = "esv-under-cards"

    /// The cards in sight rise in, at once or when the list first has some.
    override func opened() {
        guard let cards, let table, rows?.takeAway() != true else { return }
        cards.open()
        if cards.arriving { handOut(cards, table) }
    }

    /// Hands out the cards in sight again, rising in when they are `arriving`.
    private func handOut(_ cards: CardSource, _ table: UITableView) {
        table.reloadData()
        if cards.arriving && table.bounds.height > 0 {
            // The cards in sight are built now, rising in; the ones scrolled to later only appear.
            table.layoutIfNeeded()
            cards.arrived()
        } else if cards.arriving {
            // Not laid out yet: the first layout, coming before this, builds the cards in sight.
            Later.run(afterMs: 0) { [weak self] in self?.cards?.arrived() }
        }
    }

    /// "3 passages hidden: archived, level", in the interface language.
    private func hiddenLine(_ found: ShownPassages) -> String {
        let count = strings.plural("passage_list_hidden", found.hidden)
        let reasons = found.reasons.map { strings(Self.reasonKey($0)) }.joined(separator: ", ")
        return strings.format("passage_list_hidden_by", count, reasons)
    }

    /// Fills `cell` with `item`: its card, and the actions its swipes uncover.
    private func fill(_ cell: PassageCell, _ item: ListedPassage) {
        guard let row = cell.row, let card = cell.card else { return }
        if card.passage?.id != item.id {
            row.closeNow()
            rows?.placed(row)
        }
        card.show(item, order: order)
        card.onOpen = { [weak self] passage in self?.open(passage.id) }
        card.onLongPress = { [weak self] passage in self?.toggleWholeText(passage.id) }
        card.onResize = { [weak table] in
            // The list makes room for the card as it grows or shrinks.
            UIView.performWithoutAnimation { table?.performBatchUpdates(nil) }
        }
        let left = leftChange(item)
        var tagged = false
        if case .tagged = left { tagged = true }
        row.setLeftAction(label(left), kind: tagged ? .secondary : .primary) { [weak self] in
            self?.swiped(item.id) { self?.leftChange($0) }
        }
        row.setRightAction(label(Self.rightChange(item)), kind: item.archived ? .danger : .primary) { [weak self] in
            self?.swiped(item.id, Self.rightChange)
        }
    }

    /// Shows the whole text of the passage `id`, or only its first line again, and stores it.
    private func toggleWholeText(_ id: String) {
        guard let all, let at = all.firstIndex(where: { $0.id == id }) else { return }
        var changed = all
        changed[at].wholeText.toggle()
        self.all = changed
        showChanged(changed[at])
        store(id)
    }

    /// Shows `item` on its card where it is, so the card grows or shrinks in place: the whole
    /// text changes neither what is found nor the order, and a reload could hand the row another card.
    private func showChanged(_ item: ListedPassage) {
        guard let cards, let table else { return }
        cards.replace(item)
        for case let cell as PassageCell in table.visibleCells where cell.card?.passage?.id == item.id {
            fill(cell, item)
        }
    }

    /// Stores the shown whole-text choice of the passage `id`, and again if it changed while being stored.
    private func store(_ id: String) {
        guard !storing.contains(id), let whole = all?.first(where: { $0.id == id })?.wholeText else { return }
        storing.insert(id)
        showWholeText(id, whole) { [weak self] in
            guard let self else { return }
            self.storing.remove(id)
            if let shown = self.all?.first(where: { $0.id == id })?.wholeText, shown != whole { self.store(id) }
        }
    }

    /// What a swipe right does to `item`: the chosen tag on or off, or the archive when none is chosen.
    private func leftChange(_ item: ListedPassage) -> PassageChange {
        guard let swipeTag else { return .archived(on: !item.archived) }
        return .tagged(tagId: swipeTag.id, on: !item.tagIds.contains(swipeTag.id))
    }

    /// What a swipe left does to `item`: archives it, or deletes it once it is archived.
    private static func rightChange(_ item: ListedPassage) -> PassageChange {
        item.archived ? .removed : .archived(on: true)
    }

    private func label(_ change: PassageChange) -> String {
        switch change {
        case .tagged(_, let on):
            strings.format(on ? "passage_swipe_tag_add" : "passage_swipe_tag_remove", swipeTag?.name ?? "")
        case .archived(let on):
            strings(on ? "passage_swipe_archive" : "passage_swipe_unarchive")
        case .removed:
            strings("passage_swipe_delete")
        }
    }

    /// Runs a swipe's action on the passage `id` as it is now: `of` tells what it does to it.
    private func swiped(_ id: String, _ of: (ListedPassage) -> PassageChange?) {
        guard let item = all?.first(where: { $0.id == id }), let change = of(item) else { return }
        if change == .removed { confirmRemove(id) } else { make(id, change) }
    }

    /// Asks before deleting the passage `id`; one question at a time.
    private func confirmRemove(_ id: String) {
        guard let root, removeDialog.map({ $0.isClosing }) ?? true else { return }
        let dialog = ConfirmDialog(
            theme: theme(), clock: clock, strings: strings,
            title: strings("passage_delete_title"), text: strings("passage_delete_text"),
            confirm: strings("passage_swipe_delete"), kind: .danger
        ) { [weak self] in self?.make(id, .removed) }
        removeDialog = dialog
        dialog.show(in: root)
    }

    /// Shows `change` of the passage `id` at once and stores it.
    private func make(_ id: String, _ change: PassageChange) {
        guard let all else { return }
        let swipeTag = swipeTag
        self.all =
            change == .removed
            ? all.filter { $0.id != id }
            : all.map { $0.id == id ? PassageList.changed($0, change, swipeTag) : $0 }
        showFound()
        pendingChanges.append((id, change))
        storeChanges()
    }

    /// Stores the oldest change not yet stored, then the next one. A change stays pending until it is stored.
    private func storeChanges() {
        guard !storingChange, let next = pendingChanges.first else { return }
        storingChange = true
        change(next.id, next.change) { [weak self] in
            guard let self else { return }
            if !self.pendingChanges.isEmpty { self.pendingChanges.removeFirst() }
            self.storingChange = false
            self.storeChanges()
        }
    }

    override func parts() -> [UIView] { allParts }

    /// How the line under the cards names each reason.
    private static func reasonKey(_ reason: HideReason) -> String {
        switch reason {
        case .search: "passage_list_hidden_search"
        case .archived: "passage_list_hidden_archived"
        case .untagged: "passage_list_hidden_untagged"
        case .tags: "passage_list_hidden_tags"
        case .level: "passage_list_hidden_level"
        case .translation: "passage_list_hidden_translation"
        }
    }
}

/// The cards of the passages found, reusing the ones that scroll out of sight, and under them the
/// line naming how many are hidden and why, and the ESV's owner when a card shows its text. Each time the list opens the cards in sight rise in one
/// after another, as the suggestions do (see `open`); a change made while it is open, or on the
/// filters over it, slides them to their new places (`MovingRows`).
@MainActor
private final class CardSource: NSObject, UITableViewDataSource {
    private let theme: Theme
    private let clock: FrameClock
    private let strings: Strings
    private var shown: [ListedPassage] = []
    private var hiddenLine: String?
    private var namesEsv = false

    /// Fills a card's cell with its passage; set by the screen.
    var fill: (PassageCell, ListedPassage) -> Void = { _, _ in }

    /// The list opened and no card has risen in yet; while they are built to, `arriving`.
    private var opens = false
    private(set) var arriving = false

    /// Until when the cards are still rising in, in the clock's time.
    private var risingUntil: Int64 = 0

    /// The cards are to rise in, or still do.
    var isOpening: Bool { opens || clock.nowNanos() < risingUntil }

    /// The rows that rose in while arriving: a row handed out again in the same pass rises once.
    private var risen = Set<ObjectIdentifier>()

    init(theme: Theme, clock: FrameClock, strings: Strings) {
        self.theme = theme
        self.clock = clock
        self.strings = strings
    }

    func show(_ passages: [ListedPassage], hiddenLine: String?, namesEsv: Bool) {
        shown = passages
        self.hiddenLine = hiddenLine
        self.namesEsv = namesEsv
        if opens && !passages.isEmpty { arrive() }
    }

    /// The next cards handed out rise in, at once or when the list first has some.
    func open() {
        opens = true
        if !shown.isEmpty { arrive() }
    }

    private func arrive() {
        opens = false
        arriving = true
        risingUntil = clock.nowNanos() + Motion.afterEnterMs * 1_000_000
    }

    /// Puts `item` in place of the passage of the same id.
    func replace(_ item: ListedPassage) {
        shown = shown.map { $0.id == item.id ? item : $0 }
    }

    /// The first cards are built: the next ones only appear.
    func arrived() {
        arriving = false
        risen.removeAll()
    }

    func numberOfSections(in tableView: UITableView) -> Int { 3 }

    func tableView(_ tableView: UITableView, numberOfRowsInSection section: Int) -> Int {
        switch section {
        case 0: shown.count
        case 1: hiddenLine == nil ? 0 : 1
        default: namesEsv ? 1 : 0
        }
    }

    func tableView(_ tableView: UITableView, cellForRowAt indexPath: IndexPath) -> UITableViewCell {
        if indexPath.section == 2 {
            let cell = tableView.dequeueReusableCell(withIdentifier: EsvCell.id, for: indexPath)
            (cell as? EsvCell)?.build(theme: theme, clock: clock, strings: strings)
            return cell
        }
        if indexPath.section == 1 {
            let cell = tableView.dequeueReusableCell(withIdentifier: HiddenCell.id, for: indexPath)
            (cell as? HiddenCell)?.show(hiddenLine ?? "", theme: theme)
            return cell
        }
        let cell = tableView.dequeueReusableCell(withIdentifier: PassageCell.id, for: indexPath)
        guard let passageCell = cell as? PassageCell else { return cell }
        passageCell.build(theme: theme, clock: clock, strings: strings)
        passageCell.spaceAbove(indexPath.row > 0)
        fill(passageCell, shown[indexPath.row])
        if arriving, let row = passageCell.row, risen.insert(ObjectIdentifier(row)).inserted {
            // Built from the top one in sight down, so the list scrolled far rises as one at its top.
            Entrance.riseIn(row, order: risen.count - 1, clock: clock)
        }
        return passageCell
    }
}

/// The list itself: a finger that lands on a card and then drags scrolls it.
@MainActor
private final class CardTable: UITableView {
    override func touchesShouldCancel(in view: UIView) -> Bool { true }
}

/// A row of the list holding one card in a `SwipeRow`, `Metrics.spaceM` below the card above it.
/// Its views are built the first time it is handed out, when the theme is known.
@MainActor
private final class PassageCell: UITableViewCell {
    static let id = "passage"

    private(set) var row: SwipeRow?
    private(set) var card: PassageCard?
    private var top: NSLayoutConstraint?

    override init(style: UITableViewCell.CellStyle, reuseIdentifier: String?) {
        super.init(style: style, reuseIdentifier: reuseIdentifier)
        backgroundColor = .clear
        selectionStyle = .none
        // A swiped card slides past the list's side room, up to the screen's edges.
        clipsToBounds = false
        contentView.clipsToBounds = false
    }

    required init?(coder: NSCoder) { nil }

    func build(theme: Theme, clock: FrameClock, strings: Strings) {
        guard row == nil else { return }
        let card = PassageCard(theme: theme, clock: clock, strings: strings)
        let row = SwipeRow(theme: theme, clock: clock, content: card)
        self.card = card
        self.row = row
        row.translatesAutoresizingMaskIntoConstraints = false
        contentView.addSubview(row)
        let edge = CGFloat(Metrics.screenEdge)
        let top = row.topAnchor.constraint(equalTo: contentView.topAnchor)
        self.top = top
        NSLayoutConstraint.activate([
            top,
            row.bottomAnchor.constraint(equalTo: contentView.bottomAnchor),
            row.leadingAnchor.constraint(equalTo: contentView.leadingAnchor, constant: edge),
            row.trailingAnchor.constraint(equalTo: contentView.trailingAnchor, constant: -edge),
        ])
    }

    /// Keeps the gap between cards above this one, unless it is the first.
    func spaceAbove(_ spaced: Bool) {
        top?.constant = spaced ? CGFloat(Metrics.spaceM) : 0
    }
}

/// The line under the cards naming how many passages are hidden and why.
@MainActor
private final class HiddenCell: UITableViewCell {
    static let id = "hidden"
    private var label: Label?

    override init(style: UITableViewCell.CellStyle, reuseIdentifier: String?) {
        super.init(style: style, reuseIdentifier: reuseIdentifier)
        backgroundColor = .clear
        selectionStyle = .none
    }

    required init?(coder: NSCoder) { nil }

    func show(_ line: String, theme: Theme) {
        let label = self.label ?? makeLabel(theme)
        label.show(line)
        label.textAlignment = .center
    }

    private func makeLabel(_ theme: Theme) -> Label {
        let label = Label(theme: theme, style: .caption, color: theme.palette.textSecond)
        label.translatesAutoresizingMaskIntoConstraints = false
        contentView.addSubview(label)
        let edge = CGFloat(Metrics.screenEdge)
        NSLayoutConstraint.activate([
            label.topAnchor.constraint(equalTo: contentView.topAnchor, constant: CGFloat(Metrics.spaceS)),
            label.bottomAnchor.constraint(equalTo: contentView.bottomAnchor),
            label.leadingAnchor.constraint(equalTo: contentView.leadingAnchor, constant: edge),
            label.trailingAnchor.constraint(equalTo: contentView.trailingAnchor, constant: -edge),
        ])
        self.label = label
        return label
    }
}

/// The line under the cards naming the ESV's owner.
@MainActor
private final class EsvCell: UITableViewCell {
    static let id = "esv"
    private var link: TextLink?

    override init(style: UITableViewCell.CellStyle, reuseIdentifier: String?) {
        super.init(style: style, reuseIdentifier: reuseIdentifier)
        backgroundColor = .clear
        selectionStyle = .none
    }

    required init?(coder: NSCoder) { nil }

    func build(theme: Theme, clock: FrameClock, strings: Strings) {
        guard link == nil else { return }
        let link = esvCreditLink(theme: theme, clock: clock, strings: strings)
        self.link = link
        link.translatesAutoresizingMaskIntoConstraints = false
        contentView.addSubview(link)
        NSLayoutConstraint.activate([
            link.topAnchor.constraint(equalTo: contentView.topAnchor),
            link.bottomAnchor.constraint(equalTo: contentView.bottomAnchor),
            link.centerXAnchor.constraint(equalTo: contentView.centerXAnchor),
        ])
    }
}

/// The screen's own view: tells `onInsets` when the safe area changes and `onShown` each time it
/// comes into a window, and while there each time its data changes (`ShownData`).
@MainActor
private final class ListRoot: UIView {
    var onInsets: () -> Void = {}
    var onShown: () -> Void = {}
    private let shown = ShownData()

    override func safeAreaInsetsDidChange() {
        super.safeAreaInsetsDidChange()
        onInsets()
    }

    override func didMoveToWindow() {
        super.didMoveToWindow()
        shown.moved(self) { [weak self] in self?.onShown() }
    }
}
