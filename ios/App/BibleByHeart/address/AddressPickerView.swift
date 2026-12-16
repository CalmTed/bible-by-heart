import Core
import UIKit

/// An address being picked, in three steps that each fit in the view: the books, named in the
/// translation's language, then the book's chapters, then the chapter's verses. With
/// `translations` the books have them in a sideways row above them, "My own text" last, starting
/// from `translationId`; with none the translation stays `translationId`. One tap picks a verse
/// and the button rises; a tap on a later verse makes a range; a tap after that starts again. Once
/// a verse is picked the picker can go on into the next chapter, keeping the start. The title and
/// the button, whose text `buttonText` makes from the address, say what is picked so far. A pick
/// too long to learn as one passage keeps the button dim and says so.
///
/// Each step slides in from the side it comes from, and `stepBack` slides it back. The view opens
/// at `pick`, a pick that fits the translation's numbering. Own text names its books and numbers
/// its verses as `OwnText` says for `interfaceLanguage`. `heading` places the title, so a screen
/// can set its own buttons beside it. The button hands the translation and the address to `picked`.
@MainActor
final class AddressPickerView: UIView {
    /// The chosen translation's id, one of `translations` or `OwnText.id`; one not offered goes
    /// back to `fallback`, picked afresh.
    private(set) var translationId: String
    private(set) var pick: AddressPick

    var canStepBack: Bool { pick.step != .book }

    /// The title row, then the steps: the parts that move in one by one with the view's screen.
    private(set) var parts: [UIView] = []

    private let theme: Theme
    private let clock: FrameClock
    private let strings: Strings
    private let translations: [ShippedTranslation]
    private let interfaceLanguage: BookNameLanguage
    private let buttonText: (String) -> String
    private let picked: (String, Address) -> Void

    private let title: Label
    private let subtitle: Label
    private let body = StepBody()
    private let backdrop: BottomBackdrop
    private var addButton: Button?
    private var addShown: AnimatedValue?
    private var slide: AnimatedValue?

    /// The step in sight, and what `refresh` changes in it without building it again.
    private var shown: UIView?
    private var shownStep: AddressPick.Step?
    private var shownChapter: Int?
    private var cells: [PickerCell] = []
    private var chips: [(id: String, chip: Chip)] = []
    private var status: Label?
    private var goOn: Chip?

    private var language: BookNameLanguage { TranslationNames.language(translationId, interfaceLanguage) }

    private var numbering: Numbering { OwnText.numbering(translationId, interfaceLanguage) }

    init(
        theme: Theme,
        clock: FrameClock,
        strings: Strings,
        translations: [ShippedTranslation],
        interfaceLanguage: BookNameLanguage,
        translationId: String,
        pick: AddressPick,
        buttonText: @escaping (String) -> String,
        heading: (UIView) -> UIView,
        picked: @escaping (String, Address) -> Void,
        fallback: String
    ) {
        let offered = PickerTranslations.offers(translationId, translations)
        self.translationId = offered ? translationId : fallback
        self.pick = offered ? pick : AddressPick()
        self.theme = theme
        self.clock = clock
        self.strings = strings
        self.translations = translations
        self.interfaceLanguage = interfaceLanguage
        self.buttonText = buttonText
        self.picked = picked
        title = Label(theme: theme, style: .title)
        subtitle = Label(theme: theme, style: .caption, color: theme.palette.textSecond)
        backdrop = BottomBackdrop(theme: theme)
        super.init(frame: .zero)
        title.accessibilityTraits = .header

        let edge = CGFloat(Metrics.screenEdge)
        let gap = CGFloat(BottomInset.gap)
        let titles = UIStackView(arrangedSubviews: [title, subtitle])
        titles.axis = .vertical
        let titleRow = heading(titles)
        parts = [titleRow, body]
        body.clipsToBounds = true
        for part in parts {
            part.translatesAutoresizingMaskIntoConstraints = false
            addSubview(part)
        }

        let addButton = Button(theme: theme, clock: clock, title: "") { [weak self] in self?.add() }
        addButton.oneLine()
        self.addButton = addButton
        for view in [backdrop, addButton] as [UIView] {
            view.translatesAutoresizingMaskIntoConstraints = false
            addSubview(view)
        }
        let safe = safeAreaLayoutGuide
        NSLayoutConstraint.activate([
            titleRow.topAnchor.constraint(equalTo: safe.topAnchor, constant: CGFloat(TopInset.gap)),
            titleRow.leadingAnchor.constraint(equalTo: leadingAnchor, constant: edge),
            titleRow.trailingAnchor.constraint(equalTo: trailingAnchor, constant: -edge),
            body.topAnchor.constraint(equalTo: titleRow.bottomAnchor, constant: CGFloat(Metrics.spaceL)),
            body.leadingAnchor.constraint(equalTo: leadingAnchor),
            body.trailingAnchor.constraint(equalTo: trailingAnchor),
            body.bottomAnchor.constraint(equalTo: safe.bottomAnchor),
            addButton.leadingAnchor.constraint(equalTo: leadingAnchor, constant: edge),
            addButton.trailingAnchor.constraint(equalTo: trailingAnchor, constant: -edge),
            addButton.bottomAnchor.constraint(equalTo: safe.bottomAnchor, constant: -gap),
            backdrop.topAnchor.constraint(equalTo: addButton.topAnchor, constant: -CGFloat(BottomBackdrop.fade)),
            backdrop.bottomAnchor.constraint(equalTo: bottomAnchor),
            backdrop.leadingAnchor.constraint(equalTo: leadingAnchor),
            backdrop.trailingAnchor.constraint(equalTo: trailingAnchor),
        ])
        // Down is the button's height and the room below it under the view's edge, out of the way of touches.
        let room = CGFloat(Metrics.buttonHeight + Metrics.screenEdge) + gap
        addShown = AnimatedValue(clock: clock, initial: 0, threshold: 0.001) { [weak self, weak addButton] shown in
            guard let self, let addButton else { return }
            let hidden = addButton.bounds.height + gap + self.safeAreaInsets.bottom + edge
            addButton.transform = CGAffineTransform(translationX: 0, y: CGFloat(1 - shown) * (hidden > edge ? hidden : room))
            addButton.isHidden = shown <= 0
            self.backdrop.alpha = CGFloat(min(max(shown, 0), 1))
            self.backdrop.isHidden = addButton.isHidden
        }
        showStep(.still)
        // A picker built again with a verse picked shows its button in place, without rising.
        addShown?.snapTo(self.pick.address != nil ? 1 : 0)
    }

    required init?(coder: NSCoder) { nil }

    /// Goes back one step; at the books it does nothing.
    func stepBack() {
        if let back = pick.back() { move(back, .backward) }
    }

    /// Hands the picked address on, unless nothing is picked or it is too long.
    func add() {
        if let address = AddressPickerAdd.addable(pick, translationId, interfaceLanguage) { picked(translationId, address) }
    }

    /// The side a step comes in from: the right going forward, the left going back, or at once.
    private enum Direction: CGFloat {
        case forward = 1
        case backward = -1
        case still = 0
    }

    /// Goes to `next`; a new step or chapter slides in from the side of `direction`.
    private func move(_ next: AddressPick, _ direction: Direction) {
        pick = next
        if next.step != shownStep || next.chapter != shownChapter { showStep(direction) } else { refresh() }
    }

    private func chooseTranslation(_ id: String) {
        guard id != translationId, shownStep == .book else { return }
        translationId = id
        for (chipId, chip) in chips { chip.isSelected = chipId == id }
        for (book, cell) in cells.enumerated() {
            cell.label = BookTitles.short(book, language)
            cell.accessibilityLabel = BookTitles.long(book, language)
        }
        refresh()
    }

    /// Builds the step of `pick` and brings it in from the side of `direction`, at once when
    /// still. The step it replaces drifts a little the other way and fades.
    private func showStep(_ direction: Direction) {
        slide?.stop()
        let old = shown
        for child in body.subviews where child !== old { child.removeFromSuperview() }
        old?.transform = .identity
        old?.alpha = 1
        let next: UIStackView =
            switch pick.step {
            case .book: books()
            case .chapter: chapters()
            case .verse: verses()
            }
        shown = next
        shownStep = pick.step
        shownChapter = pick.chapter
        let gap = CGFloat(BottomInset.gap)
        let bottom = pick.step == .verse ? CGFloat(Metrics.buttonHeight + Metrics.screenEdge) + gap : gap
        let half = CGFloat(Metrics.screenEdge) / 2
        next.isLayoutMarginsRelativeArrangement = true
        next.directionalLayoutMargins = NSDirectionalEdgeInsets(top: 0, leading: half, bottom: bottom, trailing: half)
        body.addSubview(next)
        body.setNeedsLayout()
        body.layoutIfNeeded()
        if let old, direction != .still {
            let width = max(body.bounds.width, 1)
            let side = direction.rawValue
            next.transform = CGAffineTransform(translationX: side * width, y: 0)
            let slide = AnimatedValue(clock: clock, initial: 0, threshold: 0.001) { [weak old, weak next] v in
                let moved = CGFloat(v)
                old?.transform = CGAffineTransform(translationX: -side * moved * width * Self.drift, y: 0)
                old?.alpha = 1 - min(max(moved, 0), 1)
                next?.transform = CGAffineTransform(translationX: side * (1 - moved) * width, y: 0)
            }
            self.slide = slide
            slide.animateTo(1, spring: Motion.move) { [weak old] in old?.removeFromSuperview() }
        } else {
            old?.removeFromSuperview()
        }
        refresh()
    }

    private func books() -> UIStackView {
        let column = stepColumn()
        if !translations.isEmpty {
            let half = CGFloat(Metrics.screenEdge) / 2
            column.addArrangedSubview(Inset.frame(translationRow(), leading: -half, trailing: -half))
        }
        let grid = PickerGrid(maxCell: Self.maxCell)
        cells = (0..<Address.bookCount).map { book in
            let cell = PickerCell(
                theme: theme, clock: clock, label: BookTitles.short(book, language), description: BookTitles.long(book, language)
            ) { [weak self] in
                guard let self else { return }
                self.move(self.pick.with(book: book), .forward)
            }
            grid.addSubview(cell)
            return cell
        }
        add(grid, to: column, gap: Metrics.spaceL)
        return column
    }

    /// The translations and own text in one row that scrolls sideways; another one renames the books at once.
    private func translationRow() -> UIView {
        let edge = CGFloat(Metrics.screenEdge)
        let names = PickerTranslations.offered(translations) + [(id: OwnText.id, name: strings("own_text"))]
        chips = names.map { option in
            let chip = Chip(theme: theme, clock: clock, title: option.name) { [weak self] in self?.chooseTranslation(option.id) }
            chip.isSelected = option.id == translationId
            return (option.id, chip)
        }
        let row = UIStackView(arrangedSubviews: chips.map(\.chip))
        row.axis = .horizontal
        row.spacing = CGFloat(Metrics.spaceS)
        row.isLayoutMarginsRelativeArrangement = true
        row.directionalLayoutMargins = NSDirectionalEdgeInsets(top: 0, leading: edge, bottom: 0, trailing: edge)
        let scroll = SidewaysScroll()
        // An id keeps the scroll position when the screen is built again.
        scroll.restorationIdentifier = "translations"
        scroll.showsHorizontalScrollIndicator = false
        scroll.alwaysBounceVertical = false
        scroll.contentInsetAdjustmentBehavior = .never
        row.translatesAutoresizingMaskIntoConstraints = false
        scroll.addSubview(row)
        let content = scroll.contentLayoutGuide
        NSLayoutConstraint.activate([
            row.topAnchor.constraint(equalTo: content.topAnchor),
            row.bottomAnchor.constraint(equalTo: content.bottomAnchor),
            row.leadingAnchor.constraint(equalTo: content.leadingAnchor),
            row.trailingAnchor.constraint(equalTo: content.trailingAnchor),
            scroll.frameLayoutGuide.heightAnchor.constraint(equalTo: content.heightAnchor),
        ])
        return scroll
    }

    private func chapters() -> UIStackView {
        let book = pick.book ?? 0
        let column = stepColumn()
        column.addArrangedSubview(edged(overline(strings("address_picker_chapter"))))
        let grid = PickerGrid(maxCell: Self.maxCell)
        cells = (0..<max(numbering.chapterCount(book), 0)).map { i in
            let chapter = i + 1
            let cell = PickerCell(theme: theme, clock: clock, label: "\(chapter)", description: "\(chapter)") { [weak self] in
                guard let self else { return }
                self.move(self.pick.with(chapter: chapter), .forward)
            }
            grid.addSubview(cell)
            return cell
        }
        add(grid, to: column, gap: Metrics.spaceS)
        return column
    }

    private func verses() -> UIStackView {
        let book = pick.book ?? 0
        let chapter = pick.chapter ?? 1
        let column = stepColumn()
        column.addArrangedSubview(edged(overline(strings.format("address_picker_verses_of", chapter))))
        let status = Label(theme: theme, style: .caption, color: theme.palette.textSecond)
        self.status = status
        add(edged(status), to: column, gap: Metrics.spaceXS)
        let grid = PickerGrid(maxCell: Self.maxCell)
        cells = (0..<max(numbering.lastVerse(book, chapter), 0)).map { i in
            let verse = i + 1
            let cell = PickerCell(theme: theme, clock: clock, label: "\(verse)", description: "\(verse)") { [weak self] in
                guard let self else { return }
                self.move(self.pick.tap(verse), .still)
            }
            grid.addSubview(cell)
            return cell
        }
        add(grid, to: column, gap: Metrics.spaceS)
        let goOn = Chip(theme: theme, clock: clock, title: strings.format("address_picker_go_on", chapter + 1)) { [weak self] in
            guard let self, self.pick.canGoOn(self.numbering) else { return }
            self.move(self.pick.goOn(self.numbering), .forward)
        }
        self.goOn = goOn
        add(Self.centered(goOn), to: column, gap: Metrics.spaceS)
        return column
    }

    /// Shows what `pick` is now: the title, the marks, the line under the verses and the button.
    private func refresh() {
        let address = pick.address
        let tooLong = pick.tooLong(numbering)
        title.show(titleText(address))
        let named = translationId == OwnText.id ? strings("own_text") : TranslationNames.of(translationId) ?? ""
        subtitle.show(named)
        subtitle.isHidden = pick.book == nil || named.isEmpty
        if pick.step == .verse {
            for (i, cell) in cells.enumerated() { cell.mark = pick.mark(i + 1) }
            let line =
                if tooLong {
                    "address_picker_too_long"
                } else if pick.start == nil {
                    "address_picker_tap_first"
                } else if pick.end == nil {
                    "address_picker_tap_later"
                } else {
                    "address_picker_tap_again"
                }
            status?.show(strings(line))
            // The chip keeps its room while it cannot go on, so the grid above it stays where it is.
            let canGoOn = pick.canGoOn(numbering)
            goOn?.alpha = canGoOn ? 1 : 0
            goOn?.isUserInteractionEnabled = canGoOn
            goOn?.accessibilityElementsHidden = !canGoOn
        }
        if let address, let addButton { addButton.title = buttonText(address.format(language)) }
        addButton?.isEnabled = address != nil && !tooLong
        let target: Float = address != nil ? 1 : 0
        if let addShown, addShown.target != target { addShown.animateTo(target, spring: Motion.move) }
    }

    /// What is picked so far: the book, its chapter, then the address.
    private func titleText(_ address: Address?) -> String {
        guard let book = pick.book else { return strings("address_picker_title") }
        if let address { return address.format(language) }
        if let chapter = pick.chapter { return "\(BookTitles.long(book, language)) \(chapter)" }
        return BookTitles.long(book, language)
    }

    private func stepColumn() -> UIStackView {
        let column = UIStackView()
        column.axis = .vertical
        return column
    }

    private func overline(_ text: String) -> Label {
        Label(theme: theme, style: .overline, text: text, color: theme.palette.accent)
    }

    /// `view` at the screen's edge: the step's own margins are half of it, so the grid's cells
    /// reach half the edge from the sides.
    private func edged(_ view: UIView) -> UIView {
        let half = CGFloat(Metrics.screenEdge) / 2
        return Inset.frame(view, leading: half, trailing: half)
    }

    /// Adds `view` to the end of `column`, `gap` points below the view before it.
    private func add(_ view: UIView, to column: UIStackView, gap: Float) {
        if let last = column.arrangedSubviews.last { column.setCustomSpacing(CGFloat(gap), after: last) }
        column.addArrangedSubview(view)
    }

    /// `view` at its own width in the middle of a full-width frame.
    private static func centered(_ view: UIView) -> UIView {
        let frame = UIView()
        view.translatesAutoresizingMaskIntoConstraints = false
        frame.addSubview(view)
        NSLayoutConstraint.activate([
            view.topAnchor.constraint(equalTo: frame.topAnchor),
            view.bottomAnchor.constraint(equalTo: frame.bottomAnchor),
            view.centerXAnchor.constraint(equalTo: frame.centerXAnchor),
            view.leadingAnchor.constraint(greaterThanOrEqualTo: frame.leadingAnchor),
        ])
        return frame
    }

    /// The largest a cell grows, in points, when few of them share the room.
    private static let maxCell = 62

    /// How far the leaving step drifts, as a share of the width.
    private static let drift: CGFloat = 0.3
}

/// Where the steps stand: each fills it, and keeps the transform it slides by.
@MainActor
private final class StepBody: UIView {
    override func layoutSubviews() {
        super.layoutSubviews()
        for step in subviews {
            step.bounds = CGRect(origin: .zero, size: bounds.size)
            step.center = CGPoint(x: bounds.midX, y: bounds.midY)
        }
    }
}

/// A row that scrolls sideways also when the drag starts on a chip: UIKit's own keeps such a
/// touch for the control.
@MainActor
private final class SidewaysScroll: UIScrollView {
    override func touchesShouldCancel(in view: UIView) -> Bool { true }
}
