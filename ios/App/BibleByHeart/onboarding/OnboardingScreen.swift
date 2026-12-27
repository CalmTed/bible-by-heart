import Core
import UIKit

/// Where a new person chooses what to learn. The translation comes first, because a passage's
/// address and text depend on it: `translationId` starts as the one the phone's language
/// suggests, and every other of `translations` is in a row under the title, a single tap away.
///
/// Under it the suggested passages, from the list `loadSuggestions` hands over (see
/// `PassagePicker`), lie on three pages side by side, swiped between or picked with the switch
/// above them: For you, the recommendations, more of them on request; Topics, each with its most
/// learned passages and "All N ›" that opens it in place to all of them; All, in Bible order. A
/// passage chosen on one page is chosen on every page. At the end of every page, set apart,
/// "Add your own" runs `addOwn`, which leads through the address picker to the passage editor;
/// the editor hands its passage back through `add` instead of saving it. The passages added by
/// hand lie first on For you, chosen until let go with their round button, and are saved with the
/// chosen ones. A passage added by hand shows its address in the interface's language
/// `interfaceLanguage`, or its own text's numbering, as the passage editor does.
///
/// The start button rises from the bottom, in reach of the thumb, once a passage is chosen, and
/// says how many are. Tapping it hands the chosen passages, with the text the picker has for
/// them, and the passages added by hand still chosen, to `save`; once they are saved, `start`
/// goes on. A passage shows its address alone until its text arrives, asked for once its card
/// comes near sight, and which may come only
/// once the phone is online: from `suggestionTexts`, many passages a request, or, for a passage
/// that has none there (every ESV one), from `texts` address by address. `shownIds`,
/// `chosenIds`, `page`, `openedTopics`, `added` and `restoredScrollY` restore the picker as it was left.
/// The bug beside the title runs `report`.
///
/// Opened `adding` to the passages of someone who has some, the button says "Add" instead of
/// "Start learning", and the suggestions wait for the passages `loadHeld` hands over, on the main
/// thread, so a passage saved already is not offered again (`PassagePicker`).
@MainActor
final class OnboardingScreen: Screen {
    /// The pages, in the order they lie side by side.
    static let forYou = 0
    static let topics = 1
    static let all = 2
    private static let pageCount = 3

    /// How many cards or headings of Topics and All are built in one frame.
    private static let stepsPerFrame = 8

    typealias Save = (
        _ translationId: String, _ chosen: [ChosenPassage], _ added: [AddedPassage],
        _ onSaved: @escaping (Result<Void, any Error>) -> Void
    ) -> Void

    private let theme: () -> Theme
    private let clock: FrameClock
    private let strings: Strings
    private let translations: [ShippedTranslation]
    private let interfaceLanguage: BookNameLanguage
    private let loadSuggestions: (@escaping (Result<Suggestions, any Error>) -> Void) -> Void
    private let texts: TextRequests
    private let suggestionTexts: Requests<SuggestionKey, SuggestionText>
    private let saveChosenPassages: Save
    let start: () -> Void
    let addOwn: () -> Void
    let report: () -> Void
    private let shownIds: [String]
    private let chosenIds: [String]
    private let page: Int
    private let openedTopics: [String]
    private let adding: Bool
    private let loadHeld: (@escaping ([PassagePicker.Held]) -> Void) -> Void

    /// The scroll position of the page in sight to restore once its cards are all in.
    private var restoredScrollY: CGFloat?

    /// The chosen translation's id.
    private(set) var translationId: String

    /// The passages added by hand, in the order they were added, chosen or let go.
    private(set) var added: [AddedPassage]

    private var allParts: [UIView] = []
    private var chips: [(id: String, chip: Chip)] = []
    private var picker: PassagePicker?
    private var pages: Pages?

    /// The picker opened and its first cards have not risen in yet.
    private var opens = false
    private var root: PickerView?

    /// The columns of the three pages, and the scrolling views around them, in page order.
    private var columns: [PageColumn] = []
    private var scrolls: [UIScrollView] = []
    private var watch: ScrollWatch?
    private var more: Button?
    private var startButton: Button?
    private var startShown: AnimatedValue?

    /// Every card in sight on any page, by passage id: a passage has a card on more than one page.
    private var cards: [String: [SuggestionCard]] = [:]

    /// The topics on the Topics page, kept while their headings are: a heading's link only names its topic.
    private var headings: [TopicHeading] = []

    /// Cards still without text, asked for once they come near sight.
    private var textless: [Textless] = []

    private struct Textless {
        let page: Int
        let card: SuggestionCard
        let ask: () -> Void
    }

    /// The waits for the text of the cards in sight, let go when the cards are replaced.
    private var waits: [TextWait] = []

    /// The cards and headings of Topics and All still to build, a few a frame so building them
    /// never stalls a frame; `building` runs while the screen is in the window.
    private var steps: [() -> Void] = []
    private lazy var building = FrameClock.Listener { [weak self] _ in self?.buildSome() }
    private var buildingAdded = false

    /// Whether a look for cards in sight is already on its way.
    private var askQueued = false

    /// Names the ESV's owner while some passage here shows its text.
    private var esvFold: Fold?

    /// The chosen passages are being saved: the start button waits, so they are saved once.
    private var saving = false

    init(
        kind: String,
        theme: @escaping () -> Theme,
        clock: FrameClock,
        strings: Strings,
        translations: [ShippedTranslation],
        interfaceLanguage: BookNameLanguage,
        translationId: String,
        loadSuggestions: @escaping (@escaping (Result<Suggestions, any Error>) -> Void) -> Void,
        texts: TextRequests,
        suggestionTexts: Requests<SuggestionKey, SuggestionText>,
        save: @escaping Save,
        start: @escaping () -> Void,
        addOwn: @escaping () -> Void,
        report: @escaping () -> Void,
        shownIds: [String] = [],
        chosenIds: [String] = [],
        page: Int = OnboardingScreen.forYou,
        openedTopics: [String] = [],
        added: [AddedPassage] = [],
        adding: Bool = false,
        loadHeld: @escaping (@escaping ([PassagePicker.Held]) -> Void) -> Void = { $0([]) },
        restoredScrollY: CGFloat? = nil
    ) {
        self.theme = theme
        self.clock = clock
        self.strings = strings
        self.translations = translations
        self.interfaceLanguage = interfaceLanguage
        self.translationId = translationId
        self.loadSuggestions = loadSuggestions
        self.texts = texts
        self.suggestionTexts = suggestionTexts
        self.saveChosenPassages = save
        self.start = start
        self.addOwn = addOwn
        self.report = report
        self.shownIds = shownIds
        self.chosenIds = chosenIds
        self.page = page
        self.openedTopics = openedTopics
        self.added = added
        self.adding = adding
        self.loadHeld = loadHeld
        self.restoredScrollY = restoredScrollY
        super.init(kind: kind)
    }

    /// Chooses the translation `id`, one of `translations`.
    func choose(_ id: String) {
        guard let translation = translations.first(where: { $0.id == id }) else { return }
        translationId = id
        for (chipId, chip) in chips { chip.isSelected = chipId == id }
        esvFold?.show(showsEsv)
        guard let picker else { return }
        picker.switchTo(translation)
        layOut()
    }

    private var showsEsv: Bool { EsvCredit.due(added.map(\.translationId) + [translationId]) }

    override func createView() -> UIView {
        let theme = theme()
        let edge = CGFloat(Metrics.screenEdge)
        let gap = CGFloat(BottomInset.gap)
        let startRoom = CGFloat(Metrics.buttonHeight + Metrics.screenEdge) + gap

        let root = PickerView()
        self.root = root
        root.backgroundColor = theme.color(theme.palette.background)

        let title = Label(theme: theme, style: .title, text: strings("onboarding_title"))
        title.accessibilityTraits = .header
        let titleRow = ReportButton.titleRow(
            theme: theme, clock: clock, strings: strings, title: title,
            open: { [weak self] in self?.report() },
            back: makeBackButton(theme: theme, clock: clock, strings: strings))
        let translationRow = translationRow(theme)
        let credit = UIStackView(arrangedSubviews: [esvCreditLink(theme: theme, clock: clock, strings: strings)])
        credit.axis = .vertical
        credit.alignment = .leading
        let esvFold = Fold(clock: clock, content: credit, open: showsEsv)
        self.esvFold = esvFold
        let pages = Pages(clock: clock, first: min(max(page, Self.forYou), Self.all))
        self.pages = pages
        let names = [strings("onboarding_for_you"), strings("onboarding_topics"), strings("onboarding_all")]
        let pageSwitch = PageSwitch(theme: theme, names: names, pages: pages)
        allParts = [titleRow, translationRow, esvFold, pageSwitch, pages]
        for part in allParts {
            part.translatesAutoresizingMaskIntoConstraints = false
            root.addSubview(part)
        }
        let safe = root.safeAreaLayoutGuide
        NSLayoutConstraint.activate([
            titleRow.topAnchor.constraint(equalTo: safe.topAnchor, constant: CGFloat(TopInset.gap)),
            titleRow.leadingAnchor.constraint(equalTo: root.leadingAnchor, constant: edge),
            titleRow.trailingAnchor.constraint(equalTo: root.trailingAnchor, constant: ReportButton.reach - edge),
            translationRow.topAnchor.constraint(equalTo: titleRow.bottomAnchor, constant: CGFloat(Metrics.spaceL)),
            translationRow.leadingAnchor.constraint(equalTo: root.leadingAnchor),
            translationRow.trailingAnchor.constraint(equalTo: root.trailingAnchor),
            esvFold.topAnchor.constraint(equalTo: translationRow.bottomAnchor),
            esvFold.leadingAnchor.constraint(equalTo: root.leadingAnchor, constant: edge),
            esvFold.trailingAnchor.constraint(equalTo: root.trailingAnchor, constant: -edge),
            pageSwitch.topAnchor.constraint(equalTo: esvFold.bottomAnchor, constant: CGFloat(Metrics.spaceL)),
            pageSwitch.leadingAnchor.constraint(equalTo: root.leadingAnchor, constant: edge),
            pageSwitch.trailingAnchor.constraint(equalTo: root.trailingAnchor, constant: -edge),
            pages.topAnchor.constraint(equalTo: pageSwitch.bottomAnchor, constant: CGFloat(Metrics.spaceS)),
            pages.leadingAnchor.constraint(equalTo: root.leadingAnchor),
            pages.trailingAnchor.constraint(equalTo: root.trailingAnchor),
            pages.bottomAnchor.constraint(equalTo: root.bottomAnchor),
        ])

        let watch = ScrollWatch { [weak self] in self?.askInSight() }
        self.watch = watch
        columns = (0..<Self.pageCount).map { _ in PageColumn(edge: edge, bottom: startRoom) }
        scrolls = columns.map { column in
            let scroll = TouchScroll()
            scroll.contentInsetAdjustmentBehavior = .never
            scroll.alwaysBounceVertical = true
            scroll.delegate = watch
            column.translatesAutoresizingMaskIntoConstraints = false
            scroll.addSubview(column)
            let content = scroll.contentLayoutGuide
            let frame = scroll.frameLayoutGuide
            NSLayoutConstraint.activate([
                column.topAnchor.constraint(equalTo: content.topAnchor),
                column.bottomAnchor.constraint(equalTo: content.bottomAnchor),
                column.leadingAnchor.constraint(equalTo: content.leadingAnchor),
                column.trailingAnchor.constraint(equalTo: content.trailingAnchor),
                column.widthAnchor.constraint(equalTo: frame.widthAnchor),
                column.heightAnchor.constraint(greaterThanOrEqualTo: frame.heightAnchor),
            ])
            // Text that has arrived is shown at once, adding to the card: never during a layout pass.
            column.onLayout = { [weak self] in self?.askInSightSoon() }
            pages.addPage(scroll)
            return scroll
        }
        pages.onMove = { [weak self, weak pageSwitch] position in
            pageSwitch?.follow(position)
            self?.askInSight()
        }

        let more = Button(theme: theme, clock: clock, kind: .secondary, title: strings("onboarding_more")) { [weak self] in
            guard let self, let picker = self.picker else { return }
            self.addRecommendations(picker.showMore())
        }
        more.isHidden = true
        self.more = more
        columns[Self.forYou].insert(more, at: 0, top: Metrics.spaceL)
        columns[Self.forYou].insert(addOwnButton(theme), at: 1, top: Metrics.spaceXXL)
        for i in added.indices { columns[Self.forYou].insert(addedCard(i), at: i, top: Metrics.spaceM) }

        let startButton = Button(theme: theme, clock: clock, title: "") { [weak self] in self?.saveChosen() }
        startButton.isEnabled = false
        startButton.isHidden = true
        self.startButton = startButton
        let backdrop = BottomBackdrop(theme: theme)
        backdrop.isHidden = true
        for view in [backdrop, startButton] as [UIView] {
            view.translatesAutoresizingMaskIntoConstraints = false
            root.addSubview(view)
        }
        NSLayoutConstraint.activate([
            startButton.leadingAnchor.constraint(equalTo: root.leadingAnchor, constant: edge),
            startButton.trailingAnchor.constraint(equalTo: root.trailingAnchor, constant: -edge),
            startButton.bottomAnchor.constraint(equalTo: safe.bottomAnchor, constant: -gap),
            backdrop.topAnchor.constraint(equalTo: startButton.topAnchor, constant: -CGFloat(BottomBackdrop.fade)),
            backdrop.bottomAnchor.constraint(equalTo: root.bottomAnchor),
            backdrop.leadingAnchor.constraint(equalTo: root.leadingAnchor),
            backdrop.trailingAnchor.constraint(equalTo: root.trailingAnchor),
        ])
        // The pages reach under the home indicator: their ends leave room for the start button above it.
        root.onInsets = { [weak self] insets in
            self?.columns.forEach { $0.bottomRoom = startRoom + insets.bottom }
        }
        root.onWindow = { [weak self] inWindow in
            if inWindow { self?.startBuilding() } else { self?.stopBuilding() }
        }
        // Down is the button's height and the room below it under the screen's edge, out of the way of touches.
        startShown = AnimatedValue(clock: clock, initial: 0, threshold: 0.001) { [weak startButton, weak backdrop, weak root] shown in
            guard let startButton, let backdrop, let root else { return }
            let hidden = startButton.bounds.height + gap + root.safeAreaInsets.bottom + edge
            startButton.transform = CGAffineTransform(translationX: 0, y: CGFloat(1 - shown) * (hidden > edge ? hidden : startRoom))
            startButton.isHidden = shown <= 0
            backdrop.alpha = CGFloat(min(max(shown, 0), 1))
            backdrop.isHidden = startButton.isHidden
        }
        // Passages added by hand are chosen before the suggestions arrive.
        followChoices()

        loadSuggestions { [weak self] loaded in
            switch loaded {
            case .success(let suggestions):
                self?.loadHeld { held in self?.showSuggestions(suggestions, held: held) }
            case .failure(let error): self?.showMissing(error)
            }
        }
        return root
    }

    /// The translations in one row that scrolls sideways.
    private func translationRow(_ theme: Theme) -> UIView {
        let edge = CGFloat(Metrics.screenEdge)
        chips = translations.map { translation in
            let chip = Chip(theme: theme, clock: clock, title: translation.name) { [weak self] in self?.choose(translation.id) }
            chip.isSelected = translation.id == translationId
            return (translation.id, chip)
        }
        let row = UIStackView(arrangedSubviews: chips.map(\.chip))
        row.axis = .horizontal
        row.spacing = CGFloat(Metrics.spaceS)
        row.isLayoutMarginsRelativeArrangement = true
        row.directionalLayoutMargins = NSDirectionalEdgeInsets(top: 0, leading: edge, bottom: 0, trailing: edge)
        let scroll = TouchScroll()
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

    private func showSuggestions(_ suggestions: Suggestions, held: [PassagePicker.Held]) {
        guard let translation = translations.first(where: { $0.id == translationId }) else { return }
        picker = PassagePicker(suggestions, translation, shownIds: shownIds, chosenIds: chosenIds, openedCodes: openedTopics, held: held)
        layOut(rise: opens)
        opens = false
    }

    /// The cards in sight rise in, at once or when the suggestions are there.
    override func opened() {
        guard picker != nil else {
            opens = true
            return
        }
        guard let pages, scrolls.indices.contains(pages.current) else { return }
        let scroll = scrolls[pages.current]
        let inSight = columns[pages.current].arrangedSubviews.filter { view in
            !view.isHidden && scroll.bounds.intersects(view.convert(view.bounds, to: scroll))
        }
        for (i, view) in inSight.enumerated() { Entrance.riseIn(view, order: i, clock: clock) }
    }

    /// The suggestions could not be read: a calm line in their place, and nothing to choose.
    private func showMissing(_ error: any Error) {
        print("Onboarding: suggestions could not be read: \(error)")
        guard let forYou = columns.first else { return }
        let theme = theme()
        let note = Label(theme: theme, style: .body, text: strings("onboarding_suggestions_missing"), color: theme.palette.textSecond)
        forYou.insert(note, at: added.count, top: Metrics.spaceM)
    }

    /// Lays out every page again for the picker's translation: the recommendations at once,
    /// Topics and All a few cards a frame after them.
    private func layOut(rise: Bool = true) {
        guard let picker else { return }
        steps.removeAll()
        cards.removeAll()
        headings.removeAll()
        textless.removeAll()
        waits.forEach { $0.cancel() }
        waits.removeAll()
        let forYou = columns[Self.forYou]
        // The added cards stay first, the more and add-own buttons last.
        let firstSuggested = added.count
        while forYou.count > firstSuggested + 2 { forYou.remove(forYou.arrangedSubviews[firstSuggested]) }
        columns[Self.topics].removeAll()
        columns[Self.all].removeAll()
        addRecommendations(picker.shown, rise: rise)

        for topic in picker.topics {
            let heading = TopicHeading(topic, name: topic.theme.name(interfaceLanguage))
            headings.append(heading)
            steps.append { [weak self] in
                guard let self else { return }
                let column = self.columns[Self.topics]
                column.append(self.topicHeading(heading), top: column.count == 0 ? Metrics.spaceS : Metrics.spaceXXL)
            }
            for i in picker.inSight(topic).indices {
                steps.append { [weak self] in self?.fillTopic(heading, count: i + 1, rise: false) }
            }
        }
        steps.append { [weak self] in
            guard let self else { return }
            self.columns[Self.topics].append(self.addOwnButton(self.theme()), top: Metrics.spaceXXL)
        }
        for passage in picker.inBibleOrder {
            steps.append { [weak self] in
                guard let self, let picker = self.picker else { return }
                let column = self.columns[Self.all]
                column.append(self.card(passage, page: Self.all, picker: picker), top: column.count == 0 ? Metrics.spaceS : Metrics.spaceM)
            }
        }
        steps.append { [weak self] in
            guard let self else { return }
            self.columns[Self.all].append(self.addOwnButton(self.theme()), top: Metrics.spaceXXL)
        }
        startBuilding()
    }

    /// A topic on the Topics page: its name, its heading row once built, its "All N ›" link,
    /// and how many of its cards are under it.
    private final class TopicHeading {
        let topic: PassagePicker.Topic
        let name: String
        var row: UIView?
        var link: TextLink?
        var built = 0

        init(_ topic: PassagePicker.Topic, name: String) {
            self.topic = topic
            self.name = name
        }
    }

    /// The heading row of `heading`'s topic: its name, and "All N ›" beside it while opening the
    /// topic would bring more of its passages.
    private func topicHeading(_ heading: TopicHeading) -> UIView {
        let theme = theme()
        let name = Label(theme: theme, style: .overline, text: heading.name, color: theme.palette.accent)
        name.accessibilityTraits = .header
        let row = UIStackView(arrangedSubviews: [name])
        row.axis = .horizontal
        row.alignment = .center
        // The name has the link's room above and below, so a heading is as tall with the link as without.
        row.heightAnchor.constraint(greaterThanOrEqualTo: name.heightAnchor, constant: 2 * CGFloat(TextLink.room)).isActive = true
        if picker?.canOpen(heading.topic) == true {
            let link = TextLink(theme: theme, clock: clock, title: strings.format("onboarding_topic_all", heading.topic.passages.count)) {
                [weak self, weak heading] in
                if let heading { self?.openTopic(heading) }
            }
            link.setContentHuggingPriority(.required, for: .horizontal)
            link.setContentCompressionResistancePriority(.required, for: .horizontal)
            row.addArrangedSubview(link)
            heading.link = link
        }
        heading.row = row
        return row
    }

    /// Opens `heading`'s topic in place: its link fades away and the rest of the topic's
    /// passages rise in under the ones in sight, built ahead of whatever else is waiting.
    private func openTopic(_ heading: TopicHeading) {
        guard let picker else { return }
        let added = picker.open(heading.topic)
        guard !added.isEmpty else { return }
        if let link = heading.link {
            link.isEnabled = false
            let fading = AnimatedValue(clock: clock, initial: 1, threshold: 0.001) { [weak link] shown in
                link?.alpha = CGFloat(min(max(shown, 0), 1))
            }
            fading.animateTo(0, spring: Motion.quick) { _ = fading }
        }
        let count = picker.inSight(heading.topic).count
        for i in stride(from: count - added.count + 1, through: count, by: 1) {
            steps.insert({ [weak self] in self?.fillTopic(heading, count: i, rise: true) }, at: i - (count - added.count + 1))
        }
        startBuilding()
    }

    /// Puts cards under `heading` until `count` of its topic's passages in sight have one; with
    /// `rise` they rise in as the recommendations do.
    private func fillTopic(_ heading: TopicHeading, count: Int, rise: Bool) {
        guard let picker, let row = heading.row else { return }
        let passages = picker.inSight(heading.topic)
        let column = columns[Self.topics]
        while heading.built < min(count, passages.count) {
            let card = card(passages[heading.built], page: Self.topics, picker: picker)
            guard let at = column.arrangedSubviews.firstIndex(of: row) else { return }
            column.insert(card, at: at + 1 + heading.built, top: Metrics.spaceM)
            let opened = heading.built - PassagePicker.topicPassages
            if rise && opened >= 0 { Entrance.riseIn(card, order: opened % Self.stepsPerFrame, clock: clock) }
            heading.built += 1
        }
    }

    private func startBuilding() {
        guard !buildingAdded, !steps.isEmpty, root?.window != nil else { return }
        buildingAdded = true
        clock.add(building)
    }

    private func stopBuilding() {
        buildingAdded = false
        clock.remove(building)
    }

    private func buildSome() {
        for _ in 0..<Self.stepsPerFrame {
            guard !steps.isEmpty else { break }
            steps.removeFirst()()
        }
        guard steps.isEmpty else { return }
        stopBuilding()
        // The page's cards are all in only now, so its saved scroll position is applied here.
        restoreScroll()
    }

    private func restoreScroll() {
        guard let y = restoredScrollY, let pages else { return }
        restoredScrollY = nil
        let scroll = scrolls[pages.current]
        scroll.layoutIfNeeded()
        let end = max(scroll.contentSize.height - scroll.bounds.height, 0)
        scroll.contentOffset = CGPoint(x: 0, y: min(y, end))
    }

    /// Puts cards for `passages` at the end of the recommendations. With `rise` they rise in on the move
    /// spring, each from a little further down than the one above, so they arrive one after another.
    private func addRecommendations(_ passages: [SuggestedPassage], rise: Bool = true) {
        guard let picker else { return }
        let forYou = columns[Self.forYou]
        for (i, passage) in passages.enumerated() {
            let card = card(passage, page: Self.forYou, picker: picker)
            // Before the more and add-own buttons.
            forYou.insert(card, at: forYou.count - 2, top: Metrics.spaceM)
            if rise { Entrance.riseIn(card, order: i, clock: clock) }
        }
        more?.isHidden = !picker.hasMore
        followChoices()
    }

    /// A card for `passage` on the page `page`, chosen and let go together with its cards on the other pages.
    private func card(_ passage: SuggestedPassage, page: Int, picker: PassagePicker) -> SuggestionCard {
        let translation = picker.translation
        let address = passage.addressIn(translation.id)
        let key = address.map { SuggestionKey(translationId: translation.id, passageId: passage.id, address: $0) }
        let text = key.flatMap(textOf)
        let card = SuggestionCard(
            theme: theme(), clock: clock, strings: strings,
            address: address?.format(translation.language) ?? "", text: text
        ) { [weak self] in
            guard let self, let picker = self.picker else { return }
            let chosen = picker.toggle(passage)
            self.cards[passage.id]?.forEach { $0.isSelected = chosen }
            self.followChoices()
        }
        card.isSelected = picker.isChosen(passage)
        cards[passage.id, default: []].append(card)
        if text == nil, let key {
            // The wait outlives the screen when no text comes: it holds the card only weakly.
            textless.append(
                Textless(page: page, card: card) { [weak self, weak card] in
                    self?.askText(key) { card?.showText($0) }
                })
        }
        return card
    }

    /// The text of `key` when it has arrived, from either source.
    private func textOf(_ key: SuggestionKey) -> SuggestionText? {
        suggestionTexts.value(key) ?? texts.text(key.translationId, key.address).map(SuggestionText.plain)
    }

    /// Asks for the text of `key` from `suggestionTexts`, and from `texts` once that is found to
    /// have none; the wait under way is kept in `waits`.
    private func askText(_ key: SuggestionKey, onText: @escaping (SuggestionText) -> Void) {
        let byAddress = { [weak self] in
            guard let self else { return }
            if let wait = self.texts.ask(key.translationId, key.address, onText: { onText(.plain($0)) }) {
                self.waits.append(wait)
            }
        }
        var bundled: TextWait?
        bundled = suggestionTexts.ask(
            key,
            onMissing: { [weak self] in
                self?.waits.removeAll { $0 === bundled }
                byAddress()
            }, onValue: onText)
        if let bundled { waits.append(bundled) } else { byAddress() }
    }

    /// Looks for cards in sight once the layout under way is done.
    private func askInSightSoon() {
        guard !askQueued else { return }
        askQueued = true
        Later.run(afterMs: 0) { [weak self] in
            self?.askQueued = false
            self?.askInSight()
        }
    }

    /// Asks for the text of the cards without it that are laid out on a page in sight, within a
    /// screen's height of the part of the page in sight.
    private func askInSight() {
        guard !textless.isEmpty, let pages else { return }
        let position = pages.position
        var asked: [Textless] = []
        textless.removeAll { entry in
            let scroll = scrolls[entry.page]
            // The card's place without the rise it may still be making.
            let half = entry.card.bounds.height / 2
            let middle = entry.card.center.y
            let y = scroll.contentOffset.y
            let height = scroll.bounds.height
            let near =
                abs(Float(entry.page) - position) < 1 && entry.card.superview != nil && half > 0 && middle + half > y - height
                && middle - half < y + 2 * height
            if near { asked.append(entry) }
            return near
        }
        asked.forEach { $0.ask() }
    }

    /// Saves the chosen passages, then starts. A save that fails leaves the choices as they are,
    /// says so in a short note, and the button can be tapped again.
    private func saveChosen() {
        guard !saving else { return }
        let translationId = picker?.translation.id ?? self.translationId
        let chosen = (picker?.chosen ?? []).compactMap { passage -> ChosenPassage? in
            guard let address = passage.addressIn(translationId) else { return nil }
            return ChosenPassage(
                address, textOf(SuggestionKey(translationId: translationId, passageId: passage.id, address: address))?.text)
        }
        let addedChosen = added.filter(\.chosen)
        guard !chosen.isEmpty || !addedChosen.isEmpty else { return }
        saving = true
        startButton?.isEnabled = false
        saveChosenPassages(translationId, chosen, addedChosen) { [self] saved in
            saving = false
            switch saved {
            case .success:
                start()
            case .failure(let error):
                print("Onboarding: chosen passages not saved: \(error)")
                if let root { Toast.show(strings("onboarding_not_saved"), in: root, theme: theme(), clock: clock) }
                followChoices()
            }
        }
    }

    /// The start button is up, saying how many passages are chosen, while some passage is
    /// chosen, and down while none is.
    private func followChoices() {
        let count = (picker?.chosen.count ?? 0) + added.filter(\.chosen).count
        if let startButton {
            if count > 0 { startButton.title = strings.format(adding ? "suggested_add" : "onboarding_start", count) }
            startButton.isEnabled = count > 0 && !saving
        }
        startShown?.animateTo(count > 0 ? 1 : 0, spring: Motion.move)
    }

    /// Takes `passage`, added by hand, among the chosen ones. When the screen is built, its card
    /// rises in at the top of For you, which comes into sight.
    func add(_ passage: AddedPassage) {
        added.append(passage)
        esvFold?.show(showsEsv)
        guard let forYou = columns.first, let pages else { return }
        let card = addedCard(added.count - 1)
        forYou.insert(card, at: added.count - 1, top: Metrics.spaceM)
        Entrance.riseIn(card, order: 0, clock: clock)
        pages.go(Self.forYou)
        scrolls[Self.forYou].setContentOffset(.zero, animated: true)
        followChoices()
    }

    /// The card of the `index`th passage added by hand: let go and chosen again with its round button.
    private func addedCard(_ index: Int) -> SuggestionCard {
        let passage = added[index]
        weak var shown: SuggestionCard?
        let card = SuggestionCard(
            theme: theme(), clock: clock, strings: strings,
            address: EsvCredit.named(
                TranslationNames.title(passage.passage.address, passage.translationId, interfaceLanguage), passage.translationId),
            text: passage.passage.text.map(SuggestionText.plain)
        ) { [weak self] in
            guard let self, self.added.indices.contains(index) else { return }
            self.added[index].chosen.toggle()
            shown?.isSelected = self.added[index].chosen
            self.followChoices()
        }
        card.isSelected = passage.chosen
        shown = card
        return card
    }

    /// "Add your own", set apart at the end of a page.
    private func addOwnButton(_ theme: Theme) -> UIView {
        Button(theme: theme, clock: clock, kind: .secondary, title: strings("onboarding_add_own")) { [weak self] in self?.addOwn() }
    }

    override func parts() -> [UIView] { allParts }

    override func save(into state: inout JsonObject) {
        state[Self.translationKey] = .string(translationId)
        state[Self.shownKey] = Self.jsonList(picker?.shown.map(\.id) ?? shownIds)
        state[Self.chosenKey] = Self.jsonList(picker?.chosen.map(\.id) ?? chosenIds)
        state[Self.pageKey] = .integer(Int64(pages?.current ?? page))
        state[Self.openedKey] = Self.jsonList(picker.map { $0.opened.map(\.code).sorted() } ?? openedTopics)
        state[Self.addedKey] = .array(added.map { JsonValue.object($0.write()) })
        let scrollY = pages.map { scrolls[$0.current].contentOffset.y } ?? restoredScrollY ?? 0
        state[Self.scrollKey] = .integer(Int64(scrollY.rounded()))
    }

    private static func jsonList(_ items: [String]) -> JsonValue { .array(items.map(JsonValue.string)) }

    private static func stringList(_ value: JsonValue?) -> [String] {
        guard case .array(let items) = value else { return [] }
        return items.compactMap { item in
            if case .string(let text) = item { return text }
            return nil
        }
    }

    private static let translationKey = "translation"
    private static let shownKey = "shown"
    private static let chosenKey = "chosen"
    private static let pageKey = "page"
    private static let openedKey = "opened"
    private static let scrollKey = "scrollY"
    private static let addedKey = "added"

    /// The translation `save` wrote, or nil when it wrote none.
    static func translationId(_ state: JsonObject) -> String? {
        if case .string(let id) = state[translationKey] { return id }
        return nil
    }

    /// The recommendations `save` wrote as in sight, top to bottom.
    static func shownIds(_ state: JsonObject) -> [String] { stringList(state[shownKey]) }

    /// The passages `save` wrote as chosen, in the order they were chosen.
    static func chosenIds(_ state: JsonObject) -> [String] { stringList(state[chosenKey]) }

    /// The page `save` wrote as in sight.
    static func page(_ state: JsonObject) -> Int {
        if case .integer(let page) = state[pageKey] { return Int(page) }
        return forYou
    }

    /// The codes of the topics `save` wrote as opened.
    static func openedTopics(_ state: JsonObject) -> [String] { stringList(state[openedKey]) }

    /// The passages `save` wrote as added by hand, in the order they were added.
    static func added(_ state: JsonObject) -> [AddedPassage] {
        guard case .array(let items) = state[addedKey] else { return [] }
        return items.compactMap { item in
            if case .object(let written) = item { return AddedPassage.read(written) }
            return nil
        }
    }

    /// The scroll position `save` wrote for the page in sight.
    static func scrollY(_ state: JsonObject) -> CGFloat? {
        if case .integer(let y) = state[scrollKey] { return CGFloat(y) }
        return nil
    }
}

/// The picker's root view: it tells when the safe area changes and when it enters or leaves a window.
@MainActor
private final class PickerView: UIView {
    var onInsets: (UIEdgeInsets) -> Void = { _ in }
    var onWindow: (Bool) -> Void = { _ in }

    override func safeAreaInsetsDidChange() {
        super.safeAreaInsetsDidChange()
        onInsets(safeAreaInsets)
    }

    override func didMoveToWindow() {
        super.didMoveToWindow()
        onWindow(window != nil)
    }
}

/// A scroll view that scrolls also when the drag starts on a card or a chip held for a moment:
/// UIKit's own keeps such a touch for the control.
@MainActor
private final class TouchScroll: UIScrollView {
    override func touchesShouldCancel(in view: UIView) -> Bool { true }
}

/// Hears the pages' scrolling.
@MainActor
private final class ScrollWatch: NSObject, UIScrollViewDelegate {
    private let onScroll: () -> Void

    init(onScroll: @escaping () -> Void) {
        self.onScroll = onScroll
    }

    func scrollViewDidScroll(_ scrollView: UIScrollView) { onScroll() }
}

/// One page's column: its parts from top to bottom, each with its own space above it, between
/// the screen's edges, and `bottomRoom` under the last. It tells `onLayout` after each layout.
@MainActor
private final class PageColumn: UIStackView {
    private var tops: [ObjectIdentifier: CGFloat] = [:]
    var onLayout: () -> Void = {}

    var bottomRoom: CGFloat {
        get { directionalLayoutMargins.bottom }
        set { directionalLayoutMargins.bottom = newValue }
    }

    init(edge: CGFloat, bottom: CGFloat) {
        super.init(frame: .zero)
        axis = .vertical
        isLayoutMarginsRelativeArrangement = true
        directionalLayoutMargins = NSDirectionalEdgeInsets(top: 0, leading: edge, bottom: bottom, trailing: edge)
    }

    required init(coder: NSCoder) { fatalError("built in code only") }

    var count: Int { arrangedSubviews.count }

    /// Puts `view` at `index` with `top` points above it.
    func insert(_ view: UIView, at index: Int, top: Float) {
        tops[ObjectIdentifier(view)] = CGFloat(top)
        insertArrangedSubview(view, at: index)
        respace()
    }

    func append(_ view: UIView, top: Float) { insert(view, at: count, top: top) }

    func remove(_ view: UIView) {
        tops[ObjectIdentifier(view)] = nil
        removeArrangedSubview(view)
        view.removeFromSuperview()
        respace()
    }

    func removeAll() {
        for view in arrangedSubviews {
            removeArrangedSubview(view)
            view.removeFromSuperview()
        }
        tops.removeAll()
        respace()
    }

    /// The space above each part is the space after the one before it; the first's is the column's top.
    private func respace() {
        let views = arrangedSubviews
        directionalLayoutMargins.top = views.first.flatMap { tops[ObjectIdentifier($0)] } ?? 0
        for (above, view) in zip(views, views.dropFirst()) {
            setCustomSpacing(tops[ObjectIdentifier(view)] ?? 0, after: above)
        }
    }

    override func layoutSubviews() {
        super.layoutSubviews()
        onLayout()
    }
}
