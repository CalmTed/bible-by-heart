import Core
import UIKit

/// A new passage before it is added: its `address` as the title, in the language of the
/// translation `translationId`, whose name is a chip under it; both open the address picker
/// through `changeAddress`, the title at the address, the chip at the books with the
/// translations. The text comes by itself from `texts` and reads as scripture in a card; while it
/// is on its way, or when the translation has none for the address, the card says so.
/// Edit at the card's corner turns the text into a field, with Done and a button that puts the
/// translation's text back, asking first, once the text was changed by hand; the passage keeps
/// the changed text, and another address or translation asks first before it drops it. An ESV
/// passage keeps no text of its own, so its text is not changed by hand.
/// Own text (`OwnText`) has no text to come: its field opens empty as soon as its address is
/// there, and its book names follow `interfaceLanguage`.
/// Under the text, the saved tags `loadTags` hands over are chips: the passage's filled, with a ×
/// that takes one off, the others plain, put on with a tap; "+ New tag" opens a field for a new
/// one, which is made only when the passage is saved.
/// The button at the bottom, in thumb reach, says what it adds and hands the passage to `save`
/// once the text is there; `done` runs once it is saved. The bug runs `report`.
///
/// With no address yet, the title asks for one.
///
/// A saved passage comes from `load`, which hands over nil when it is no longer there; the editor
/// then `leave`s. Under its tags, the five levels as round steps: one it has earned is picked with
/// a tap, and the level earned and not yet taken is offered beside the heading ("Level 3 is
/// ready"). Its changes are kept only by Save in the header, which hands the passage to `save`
/// too; with nothing changed, Save only leaves. While something is changed, back asks first
/// whether to discard it. Its bottom button runs `train`, once a level picked and not yet saved
/// is kept by `saveLevel`; the other changes wait for Save.
/// Above the levels, how many days it is repeated every, with − and +, and the day it comes next.
/// What its history tells comes from `loadAbout`, read again each time the editor is shown: the
/// words that slip most softly marked in the text, the address it is often mixed up with under
/// it, and "About this passage" after the levels. No count of errors is shown.
/// At the end, Archive puts it in the archive, or takes it out, kept by Save like the other
/// changes; while it is archived, Delete asks first and then hands it to `delete`, and `done` runs
/// once it is deleted.
/// Above them, "Join with…" opens a `JoinSheet` over the other passages `loadJoinChoices` hands
/// over, read again each time the editor is shown; `join` joins the two into a new passage and
/// opens it. It waits while the editor holds changes not yet saved, as joining takes the passages
/// as saved.
@MainActor
final class PassageEditorScreen: Screen {
    /// `opened` is the saved passage as the editor read it, nil for a new one.
    typealias Save = (
        _ opened: Passage?, _ translationId: String, _ chosen: ChosenPassage, _ tags: TagChoice, _ level: PassageLevel?,
        _ repeatEveryDays: Int?,
        _ onSaved: @escaping (Result<Void, any Error>) -> Void
    ) -> Void

    private let theme: () -> Theme
    private let clock: FrameClock
    private let strings: Strings
    private let interfaceLanguage: BookNameLanguage
    private let texts: TextRequests
    private let loadTags: (@escaping (Result<[Tag], any Error>) -> Void) -> Void
    private let changeAddress: (_ translationId: String, _ address: Address?) -> Void
    private let savePassage: Save
    private let done: () -> Void
    let report: () -> Void

    /// The saved passage's id; nil for a new passage.
    let passageId: String?
    private let load: (@escaping (Result<Passage?, any Error>) -> Void) -> Void
    private let loadAbout: (@escaping (Result<PassageAbout?, any Error>) -> Void) -> Void
    let train: () -> Void
    private let saveLevel: (PassageLevel, @escaping (Result<Void, any Error>) -> Void) -> Void
    private let leave: () -> Void
    private let delete: (@escaping () -> Void) -> Void
    private let loadJoinChoices: (@escaping (Result<[ListedPassage], any Error>) -> Void) -> Void
    private let join: (_ otherId: String, _ onJoined: @escaping (Result<Passage?, any Error>) -> Void) -> Void

    /// The scroll position to restore once the view is laid out; nil once restored or when none was saved.
    private var restoredScrollY: CGFloat?

    /// The passage's translation, one of `ShippedTranslations.all` or `OwnText.id`.
    private(set) var translationId: String
    private(set) var address: Address?

    /// The translation's text and the text changed by hand.
    private(set) var edited: EditedText

    /// The tags the passage gets.
    private(set) var tags: TagChoice

    /// The level a saved passage is trained at: the pick it was built again with until the
    /// passage is read, then the level shown. Nil for a new passage.
    private(set) var level: PassageLevel?

    /// How many days a saved passage is repeated every; nil for not repeated.
    private(set) var repeatEveryDays: Int?

    /// The saved passage as it is stored, nil until it is read and for a new passage.
    private var saved: Passage?

    /// What the saved passage's history tells, nil until it is read.
    private var about: PassageAbout?
    private var aboutLoads = 0

    /// The history the About block was last built from.
    private var aboutShown: PassageAbout?

    /// The saved tags, nil until they are read.
    private var savedTags: [Tag]?

    private var waiting: TextWait?

    /// The translation has no text for the address, so none will come.
    private var missing = false
    private var saving = false

    /// The person opened the whole text; until then a long text shows its first `collapsedLines` lines.
    private var textOpen = false

    /// An address and translation the picker handed back, waiting for the view to ask whether to drop the typed text.
    private var pendingPick: (translationId: String, address: Address)?

    /// The passages this one can be joined with, nil until they are read.
    private var joinChoices: [ListedPassage]?
    private var joinLoads = 0

    private var allParts: [UIView] = []
    private var root: EditorRoot?
    private var scroll: ScreenScroll?
    private var column: UIStackView?
    private var title: UILabel?
    private var chip: Chip?
    private var card: Card?
    private var cardTap: UITapGestureRecognizer?
    private var scripture: UILabel?

    /// Under a long text cut short: the whole text opens with a tap on the card.
    private var moreNote: Label?
    private var editLink: TextLink?
    private var field: TextArea?
    private var fieldBlock: UIView?
    private var putBackChip: Chip?
    private var changedNote: Fold?
    private var untypeableNote: Label?
    private var untypeableFold: Fold?
    private var mixedUpNote: Label?
    private var mixedUpFold: Fold?
    private var esvFold: Fold?
    private var putBackDialog: ConfirmDialog?
    private var dropDialog: ConfirmDialog?
    private var discardDialog: ConfirmDialog?
    private var deleteDialog: ConfirmDialog?
    private var saveLink: TextLink?
    private var addButton: Button?
    private var backdrop: BottomBackdrop?
    private var tagsBlock: Fold?
    private var tagFlow: ChipFlow?
    private var tagField: Input?
    private var tagFieldFold: Fold?
    private var repeatBlock: Fold?
    private var repeatShown: Label?
    private var repeatNext: Label?
    private var repeatNextFold: Fold?
    private var aboutBlock: UIStackView?
    private var aboutFold: Fold?
    private var levelBlock: Fold?
    private var levelSteps: LevelSteps?
    private var readyChip: Chip?
    private var archiveBlock: Fold?
    private var archiveButton: Button?
    private var deleteButton: Button?
    private var joinButton: Button?
    private var joinFold: Fold?

    /// The passage is on the page, a saved one once it is read: from then on its parts open and close, moving.
    private var filled: Bool
    private var joinSheet: JoinSheet?
    private var keyboard: KeyboardRoom?

    /// How far the open keyboard reaches up into the screen; 0 while it is closed.
    private var keyboardHeight: CGFloat = 0
    private let delegates = FieldDelegates()

    init(
        kind: String,
        theme: @escaping () -> Theme,
        clock: FrameClock,
        strings: Strings,
        interfaceLanguage: BookNameLanguage,
        translationId: String,
        address: Address?,
        edited: EditedText,
        tags: TagChoice,
        texts: TextRequests,
        loadTags: @escaping (@escaping (Result<[Tag], any Error>) -> Void) -> Void,
        changeAddress: @escaping (_ translationId: String, _ address: Address?) -> Void,
        save: @escaping Save,
        done: @escaping () -> Void,
        report: @escaping () -> Void,
        passageId: String? = nil,
        level: PassageLevel? = nil,
        repeatEveryDays: Int? = nil,
        load: @escaping (@escaping (Result<Passage?, any Error>) -> Void) -> Void = { _ in },
        loadAbout: @escaping (@escaping (Result<PassageAbout?, any Error>) -> Void) -> Void = { _ in },
        train: @escaping () -> Void = {},
        saveLevel: @escaping (PassageLevel, @escaping (Result<Void, any Error>) -> Void) -> Void = { _, onSaved in onSaved(.success(())) },
        leave: @escaping () -> Void = {},
        delete: @escaping (@escaping () -> Void) -> Void = { _ in },
        loadJoinChoices: @escaping (@escaping (Result<[ListedPassage], any Error>) -> Void) -> Void = { _ in },
        join: @escaping (_ otherId: String, _ onJoined: @escaping (Result<Passage?, any Error>) -> Void) -> Void = { _, _ in },
        restoredScrollY: CGFloat? = nil
    ) {
        self.theme = theme
        self.clock = clock
        self.strings = strings
        self.interfaceLanguage = interfaceLanguage
        self.translationId = translationId
        self.address = address
        self.edited = edited
        self.tags = tags
        self.texts = texts
        self.loadTags = loadTags
        self.changeAddress = changeAddress
        self.savePassage = save
        self.done = done
        self.report = report
        self.passageId = passageId
        filled = passageId == nil
        self.level = level
        self.repeatEveryDays = repeatEveryDays
        self.load = load
        self.loadAbout = loadAbout
        self.train = train
        self.saveLevel = saveLevel
        self.leave = leave
        self.delete = delete
        self.loadJoinChoices = loadJoinChoices
        self.join = join
        self.restoredScrollY = restoredScrollY
        super.init(kind: kind)
    }

    private var language: BookNameLanguage { TranslationNames.language(translationId, interfaceLanguage) }

    /// The text is typed, never fetched: own text.
    private var typed: Bool { TranslationNames.typed(translationId) }

    private var ownText: Bool { translationId == OwnText.id }

    override func parts() -> [UIView] { allParts }

    override func createView() -> UIView {
        let theme = theme()
        let p = theme.palette
        let edge = CGFloat(Metrics.screenEdge)
        let root = EditorRoot()
        self.root = root
        root.backgroundColor = theme.color(p.background)

        let column = UIStackView()
        column.axis = .vertical
        column.isLayoutMarginsRelativeArrangement = true
        column.directionalLayoutMargins = NSDirectionalEdgeInsets(top: CGFloat(TopInset.gap), leading: edge, bottom: 0, trailing: edge)
        self.column = column
        let scroll = ScreenScroll(column: column)
        scroll.keyboardDismissMode = .interactive
        self.scroll = scroll
        scroll.pin(in: root)

        let title = UILabel()
        title.numberOfLines = 0
        title.isUserInteractionEnabled = true
        title.accessibilityTraits = [.header, .button]
        title.addGestureRecognizer(UITapGestureRecognizer(target: delegates, action: #selector(FieldDelegates.tappedTitle)))
        delegates.onTitle = { [weak self] in self?.openAddress() }
        self.title = title
        var actions: [UIView] = []
        if passageId != nil {
            let saveLink = TextLink(theme: theme, clock: clock, title: strings("passage_editor_save")) { [weak self] in self?.add() }
            self.saveLink = saveLink
            actions.append(saveLink)
        }
        let titleRow = ReportButton.titleRow(
            theme: theme, clock: clock, strings: strings, title: title,
            open: { [weak self] in
                self?.report()
            }, actions: actions, back: makeBackButton(theme: theme, clock: clock, strings: strings))
        let chip = Chip(theme: theme, clock: clock, title: "") { [weak self] in self?.openTranslations() }
        self.chip = chip

        let card = cardView(theme)
        self.card = card
        let mixedUpNote = Label(theme: theme, style: .caption, color: p.textSecond)
        self.mixedUpNote = mixedUpNote
        let mixedUpFold = fold(mixedUpNote, above: Metrics.spaceS)
        self.mixedUpFold = mixedUpFold
        let esvFold = fold(Self.leading(esvCreditLink(theme: theme, clock: clock, strings: strings)), above: 0)
        self.esvFold = esvFold
        let fieldBlock = fieldBlockView(theme)
        self.fieldBlock = fieldBlock
        let tagsBlock = fold(tagsBlockView(theme), above: Metrics.spaceXXL)
        self.tagsBlock = tagsBlock
        let repeatBlock = fold(repeatBlockView(theme), above: Metrics.spaceXXL)
        self.repeatBlock = repeatBlock
        let levelBlock = fold(levelBlockView(theme), above: Metrics.spaceXXL)
        self.levelBlock = levelBlock
        let aboutBlock = UIStackView()
        aboutBlock.axis = .vertical
        self.aboutBlock = aboutBlock
        let aboutFold = fold(aboutBlock, above: Metrics.spaceXXL)
        self.aboutFold = aboutFold
        let archiveBlock = fold(archiveBlockView(theme), above: Metrics.spaceXXL)
        self.archiveBlock = archiveBlock

        add(Inset.frame(titleRow, leading: 0, trailing: -ReportButton.reach), to: column, gap: 0)
        add(Self.leading(chip), to: column, gap: Metrics.spaceL)
        add(card, to: column, gap: Metrics.spaceXL)
        add(esvFold, to: column, gap: 0)
        add(mixedUpFold, to: column, gap: 0)
        add(fieldBlock, to: column, gap: Metrics.spaceXL)
        for block in [tagsBlock, repeatBlock, levelBlock, aboutFold, archiveBlock] { add(block, to: column, gap: 0) }
        allParts = column.arrangedSubviews

        let addButton = Button(theme: theme, clock: clock, title: "") { [weak self] in
            guard let self else { return }
            if self.passageId == nil { self.add() } else { self.trainPicked() }
        }
        addButton.oneLine()
        self.addButton = addButton
        let backdrop = BottomBackdrop(theme: theme)
        self.backdrop = backdrop
        for view in [backdrop, addButton] as [UIView] {
            view.translatesAutoresizingMaskIntoConstraints = false
            root.addSubview(view)
        }
        NSLayoutConstraint.activate([
            addButton.leadingAnchor.constraint(equalTo: root.leadingAnchor, constant: edge),
            addButton.trailingAnchor.constraint(equalTo: root.trailingAnchor, constant: -edge),
            addButton.bottomAnchor.constraint(equalTo: root.safeAreaLayoutGuide.bottomAnchor, constant: -CGFloat(BottomInset.gap)),
            backdrop.topAnchor.constraint(equalTo: addButton.topAnchor, constant: -CGFloat(BottomBackdrop.fade)),
            backdrop.bottomAnchor.constraint(equalTo: root.bottomAnchor),
            backdrop.leadingAnchor.constraint(equalTo: root.leadingAnchor),
            backdrop.trailingAnchor.constraint(equalTo: root.trailingAnchor),
        ])

        // A screen built again with its field open shows the text it had; own text is typed at once.
        if edited.editing {
            let typeNow = typed && (edited.text ?? "").isEmpty
            fill(edited.text ?? "")
            if typeNow { showKeyboard() }
        }

        root.onLayout = { [weak self] in
            guard let self else { return }
            self.fitBottom()
            if let label = self.scripture { self.refreshCut(label) }
            if let y = self.restoredScrollY, root.bounds.height > 0 {
                self.restoredScrollY = nil
                self.scroll?.restore(y)
            }
        }
        // Training it from here and coming back changes what its history tells: read it each time the screen is shown.
        root.onShown = { [weak self] in
            guard let self else { return }
            // A keyboard that closed while the editor was away left no room behind.
            if self.firstResponder == nil { self.followKeyboard(0) }
            self.reloadAbout()
            self.reloadJoinChoices()
        }
        keyboard = KeyboardRoom(root) { [weak self] height in self?.followKeyboard(height) }

        refresh()
        renderTags()
        askDrop()
        loadTags { [weak self] loaded in
            guard let self else { return }
            switch loaded {
            case .success(let tags): self.savedTags = tags
            case .failure(let error):
                print("PassageEditor: tags not loaded: \(error)")
                self.savedTags = []
            }
            self.renderTags()
            self.refreshArchive()
        }
        askText()
        refresh()
        if passageId != nil { load { [weak self] in self?.opened($0) } }
        return root
    }

    /// The saved passage was read: the editor opens with it, unless it was built again with the
    /// changes it had, which stay. A passage no longer there, or not read, closes the editor.
    private func opened(_ loaded: Result<Passage?, any Error>) {
        let passage: Passage?
        switch loaded {
        case .success(let found): passage = found
        case .failure(let error):
            print("PassageEditor: passage not loaded: \(error)")
            passage = nil
        }
        guard let passage else { return leave() }
        saved = passage
        // A level built again with the screen stays only while the history still allows it.
        level = level.flatMap { $0 <= passage.maxLevel ? $0 : nil } ?? passage.level
        if address == nil {
            let edit = SavedPassageEdit.of(passage)
            translationId = edit.translationId
            address = edit.address
            edited = edit.edited
            tags = edit.tags
            repeatEveryDays = edit.repeatEveryDays
            askText()
            renderTags()
        }
        refresh()
        filled = true
    }

    /// `content` as a part of the page that opens and closes, closed at first, with its room.
    private func fold(_ content: UIView, above: Float = 0, below: Float = 0) -> Fold {
        Fold(clock: clock, content: content, above: above, below: below, open: false)
    }

    /// Opens or closes a part of the page; one that comes with the passage itself stands there at once.
    private func turn(_ part: Fold?, _ open: Bool) { part?.show(open, still: !filled) }

    /// Something differs from the saved passage, a tag typed and not yet put on too, so leaving
    /// without Save loses it.
    var changed: Bool {
        guard let saved, let address else { return false }
        let typingTag = tagFieldFold?.isOpen == true && !(tagField?.text ?? "").allSatisfy(\.isWhitespace)
        return typingTag
            || SavedPassageEdit(
                translationId: translationId, address: address, edited: edited, tags: tags, level: level ?? saved.level,
                repeatEveryDays: repeatEveryDays
            ).differs(from: saved)
    }

    /// The dialogs the editor may show, the last one on top.
    private var dialogs: [ConfirmDialog] {
        [putBackDialog, dropDialog, discardDialog, deleteDialog].compactMap { $0 }.filter { $0.superview != nil && !$0.isClosing }
    }

    /// The join sheet while it is open.
    private var openJoinSheet: JoinSheet? {
        joinSheet.flatMap { $0.superview != nil && !$0.isClosing ? $0 : nil }
    }

    /// Back closes a question or the join sheet that is open, and asks before changes to a saved passage are lost.
    override var stepsBackInside: Bool {
        !saving && (!dialogs.isEmpty || openJoinSheet != nil || (changed && root != nil))
    }

    override func stepBackInside() {
        if let open = dialogs.last { return open.close() }
        if let sheet = openJoinSheet { return sheet.stepBack() }
        guard let root else { return }
        let dialog = ConfirmDialog(
            theme: theme(), clock: clock, strings: strings,
            title: strings("passage_editor_discard_title"), text: strings("passage_editor_discard_text"),
            confirm: strings("passage_editor_discard_confirm"), kind: .primary
        ) { [weak self] in self?.leave() }
        discardDialog = dialog
        dialog.show(in: root)
    }

    // MARK: The text

    /// The card with the text, Edit at its corner, and the note under a text cut short.
    private func cardView(_ theme: Theme) -> Card {
        let card = Card(theme: theme)
        // The link's room for a finger reaches into the card's padding instead of adding to it.
        card.directionalLayoutMargins.top -= CGFloat(TextLink.room)
        let editLink = TextLink(theme: theme, clock: clock, title: strings("passage_editor_edit")) { [weak self] in self?.openField() }
        self.editLink = editLink
        let scripture = UILabel()
        scripture.numberOfLines = 0
        scripture.lineBreakMode = .byTruncatingTail
        scripture.adjustsFontForContentSizeCategory = true
        self.scripture = scripture
        let moreNote = Label(theme: theme, style: .captionStrong, text: strings("passage_editor_whole_text"), color: theme.palette.accent)
        moreNote.isHidden = true
        self.moreNote = moreNote
        card.addArrangedSubview(Self.trailing(editLink))
        card.addArrangedSubview(scripture)
        card.setCustomSpacing(CGFloat(Metrics.spaceS), after: scripture)
        card.addArrangedSubview(moreNote)
        let tap = UITapGestureRecognizer(target: delegates, action: #selector(FieldDelegates.tappedCard))
        tap.delegate = delegates
        tap.isEnabled = false
        delegates.onCard = { [weak self] in self?.toggleText() }
        card.addGestureRecognizer(tap)
        cardTap = tap
        return card
    }

    /// The text as a field, with Done, the button that puts the translation's text back, and a
    /// note that it was changed by hand.
    private func fieldBlockView(_ theme: Theme) -> UIView {
        let field = TextArea(theme: theme, style: .scriptureInput, minLines: Self.fieldLines, hint: strings("passage_editor_text_hint"))
        field.delegate = delegates
        delegates.onTextChange = { [weak self] view in self?.fieldChanged(view) }
        self.field = field
        let untypeableNote = Label(theme: theme, style: .caption, color: theme.palette.textSecond)
        self.untypeableNote = untypeableNote
        let untypeableFold = fold(untypeableNote, below: Metrics.spaceS)
        self.untypeableFold = untypeableFold
        let putBack = Chip(theme: theme, clock: clock, title: "") { [weak self] in self?.askPutBack() }
        self.putBackChip = putBack
        let doneChip = Chip(theme: theme, clock: clock, title: strings("passage_editor_done")) { [weak self] in self?.closeField() }
        doneChip.isSelected = true
        let spacer = UIView()
        spacer.setContentHuggingPriority(.init(1), for: .horizontal)
        let actions = UIStackView(arrangedSubviews: [putBack, spacer, doneChip])
        actions.axis = .horizontal
        actions.alignment = .center
        let changedNote = fold(
            Label(theme: theme, style: .caption, text: strings("passage_editor_changed"), color: theme.palette.textSecond),
            above: Metrics.spaceS)
        self.changedNote = changedNote
        let block = UIStackView(arrangedSubviews: [field, untypeableFold, actions, changedNote])
        block.axis = .vertical
        block.setCustomSpacing(CGFloat(Metrics.spaceS), after: field)
        return block
    }

    /// Whether the text can be changed by hand: an ESV passage keeps no text of its own.
    private var editable: Bool { translationId != TranslationText.esv }

    /// Opens the text as a field, with the keyboard, once the text has come or none will.
    func openField() {
        guard !saving, editable, !edited.editing, edited.fetched != nil || missing || typed else { return }
        edited = edited.open()
        fill(edited.text ?? "")
        showKeyboard()
        refresh()
    }

    /// Puts the cursor in the field and brings up the keyboard, once the field is on the screen.
    private func showKeyboard() {
        DispatchQueue.main.async { [weak self] in _ = self?.field?.becomeFirstResponder() }
    }

    /// Done: the field closes into the card, keeping what it holds.
    func closeField() {
        guard edited.editing else { return }
        field?.resignFirstResponder()
        edited = edited.done()
        refresh()
    }

    /// Turns each character of the field's text that has a typeable twin into it, keeping the
    /// cursor where the person left it, then takes the text.
    private func fieldChanged(_ view: UITextView) {
        let text = view.text ?? ""
        let folded = Typeable.fold(text)
        if folded != text, let field {
            let cursor = view.selectedRange.location
            let before = (text as NSString).substring(to: min(cursor, (text as NSString).length))
            field.fill(folded)
            field.selectedRange = NSRange(location: Typeable.fold(before).utf16.count, length: 0)
        }
        field?.followText()
        typedText(folded)
    }

    private func typedText(_ text: String) {
        guard edited.editing else { return }
        let wasChanged = edited.canPutBack
        edited = edited.typed(text)
        // Only what depends on the text; the field already shows the rest.
        if wasChanged != edited.canPutBack { refresh() } else { showUntypeable() }
        refreshButtons()
    }

    /// Points out, under the open field, the characters of the text no keyboard of its language
    /// types; own text has no language of its own, so the one that types the most of it counts.
    private func showUntypeable() {
        guard let note = untypeableNote else { return }
        let text = edited.text ?? ""
        let untypeable: [String]
        if !edited.editing {
            untypeable = []
        } else if typed {
            untypeable = Typeable.untypeableInAny(text, [language] + BookNameLanguage.allCases)
        } else {
            untypeable = Typeable.untypeable(text, language)
        }
        turn(untypeableFold, !untypeable.isEmpty)
        if !untypeable.isEmpty {
            note.show(strings.format("passage_editor_untypeable", untypeable.map(Typeable.shown).joined(separator: "  ")))
        }
    }

    /// Puts the translation's text back into the field, after asking: a hand change is lost.
    private func askPutBack() {
        guard let root, edited.canPutBack, putBackDialog.map({ $0.superview == nil || $0.isClosing }) ?? true else { return }
        let dialog = ConfirmDialog(
            theme: theme(), clock: clock, strings: strings,
            title: strings("passage_editor_put_back_title"), text: strings("passage_editor_changes_lost"),
            confirm: strings("passage_editor_put_back_confirm"), kind: .primary
        ) { [weak self] in self?.putBack() }
        putBackDialog = dialog
        dialog.show(in: root)
    }

    /// Puts the translation's text back, in the field while it is open.
    func putBack() {
        guard edited.canPutBack else { return }
        edited = edited.putBack()
        if edited.editing { fill(edited.text ?? "") }
        refresh()
    }

    /// Puts `text` into the field, the cursor at its end.
    private func fill(_ text: String) {
        guard let field else { return }
        field.fill(text)
        field.selectedRange = NSRange(location: text.utf16.count, length: 0)
    }

    // MARK: The address

    /// Opens the address picker at the passage's translation and address.
    func openAddress() {
        if !saving { changeAddress(translationId, address) }
    }

    /// Opens the address picker at its books, where the translations are offered: another
    /// translation numbers its verses its own way, so the address is picked again in it.
    func openTranslations() {
        if !saving { changeAddress(translationId, nil) }
    }

    /// Takes the passage to `address` in `translationId`, as the address picker hands them back;
    /// the text comes again. Text typed by hand does not fit another address or translation, so
    /// then it asks first.
    func pick(_ translationId: String, _ address: Address) {
        if translationId == self.translationId && address == self.address {
            pendingPick = nil
            closeDropDialog()
            return
        }
        if !edited.typedByHand { return move(translationId, address) }
        pendingPick = (translationId, address)
        askDrop()
    }

    /// Asks whether to drop the text typed by hand for the pick waiting, once the view is there to ask in.
    private func askDrop() {
        guard let root, let pick = pendingPick else { return }
        // The dialog holds the pick: once it is closed without Delete, nothing waits any more.
        pendingPick = nil
        closeDropDialog()
        let dialog = ConfirmDialog(
            theme: theme(), clock: clock, strings: strings,
            title: strings("passage_editor_drop_title"), text: strings("passage_editor_changes_lost"),
            confirm: strings("passage_editor_drop_confirm"), kind: .primary
        ) { [weak self] in self?.move(pick.translationId, pick.address) }
        dropDialog = dialog
        dialog.show(in: root)
    }

    private func closeDropDialog() {
        if let dialog = dropDialog, dialog.superview != nil, !dialog.isClosing { dialog.close() }
    }

    /// Drops the text typed by hand and takes the passage to the pick waiting for the view to ask.
    func drop() {
        guard let pick = pendingPick else { return }
        pendingPick = nil
        move(pick.translationId, pick.address)
    }

    private func move(_ translationId: String, _ address: Address) {
        self.translationId = translationId
        self.address = address
        // Another address or translation is another text: a hand change to the last one does not fit it.
        if edited.editing { closeField() }
        edited = EditedText()
        textOpen = false
        askText()
        if typed { openField() } else { refresh() }
    }

    /// Asks for the text of the address, once the view is there to show it; the answer to an earlier ask is dropped.
    private func askText() {
        waiting?.cancel()
        waiting = nil
        missing = false
        guard scripture != nil, !typed, let address else { return }
        waiting = texts.ask(
            translationId, address,
            onMissing: { [weak self] in
                self?.missing = true
                self?.refresh()
            }
        ) { [weak self] arrived in
            guard let self else { return }
            self.edited = self.edited.arrived(arrived)
            if self.edited.editing && self.edited.own == nil { self.fill(self.edited.fetched ?? "") }
            self.refresh()
        }
        if waiting == nil { missing = true }
    }

    // MARK: Saving

    /// Hands the passage to `save` once its text is there, a saved one only when it changed; one save at a time.
    func add() {
        guard let address, passageId == nil || saved != nil else { return }
        // An ESV passage's own text is only what the person typed: fetched ESV text is never saved as
        // own text. A saved ESV passage keeps no text, so its other changes are saved while its text has not come.
        let text: String?
        if translationId == TranslationText.esv {
            text = edited.own.flatMap { $0.allSatisfy(\.isWhitespace) ? nil : $0 } ?? (saved != nil || edited.ready ? "" : nil)
        } else {
            text = edited.ready ? edited.text : nil
        }
        guard let text, !saving else { return }
        if edited.editing { closeField() }
        // A tag typed and not yet put on with the keyboard's Done goes with the passage too.
        if tagFieldFold?.isOpen == true { newTag() }
        if saved != nil && !changed { return leave() }
        saving = true
        refresh()
        savePassage(saved, translationId, ChosenPassage(address, text), tags, level, repeatEveryDays) { [weak self] result in
            guard let self else { return }
            self.saving = false
            switch result {
            case .success: self.done()
            case .failure(let error):
                print("PassageEditor: passage not saved: \(error)")
                self.toast(self.strings("passage_editor_not_saved"))
                self.refresh()
            }
        }
    }

    /// Runs `train` for the saved passage, at the level picked: one that differs from the saved
    /// level is kept by `saveLevel` first, as training reads the stored one. One save at a time.
    func trainPicked() {
        guard let saved, !saving else { return }
        guard let picked = level, picked != saved.level else { return train() }
        saving = true
        refresh()
        saveLevel(picked) { [weak self] result in
            guard let self else { return }
            self.saving = false
            switch result {
            case .success:
                self.saved = SavedPassageEdit.leveled(saved, picked)
                self.refresh()
                self.train()
            case .failure(let error):
                print("PassageEditor: level not saved: \(error)")
                self.toast(self.strings("passage_editor_not_saved"))
                self.refresh()
            }
        }
    }

    /// Shows `text` over the window, so it stays when a joined passage takes the editor's place.
    private func toast(_ text: String) {
        guard let root else { return }
        Toast.show(text, in: root.window ?? root, theme: theme(), clock: clock)
    }

    // MARK: Tags

    /// The heading, the tag chips, and the field a new tag is typed in, closed until "+ New tag" opens it.
    private func tagsBlockView(_ theme: Theme) -> UIView {
        let flow = ChipFlow(gap: Metrics.spaceS)
        tagFlow = flow
        let field = Input(theme: theme, hint: strings("passage_editor_new_tag_hint"))
        field.returnKeyType = .done
        field.delegate = delegates
        delegates.maxFieldUnits = TagChoice.maxName
        delegates.onReturn = { [weak self] in self?.newTag() }
        tagField = field
        let fieldFold = fold(field, above: Metrics.spaceM)
        tagFieldFold = fieldFold
        let heading = Self.heading(theme, strings("passage_editor_tags"))
        let block = UIStackView(arrangedSubviews: [heading, flow, fieldFold])
        block.axis = .vertical
        block.setCustomSpacing(CGFloat(Metrics.spaceM), after: heading)
        return block
    }

    /// Builds the tag chips again from `tags`: the order stays, so a tapped chip stays where it is.
    private func renderTags() {
        guard let flow = tagFlow else { return }
        let theme = theme()
        flow.subviews.forEach { $0.removeFromSuperview() }
        for offered in tags.offered(savedTags ?? []) {
            let name = offered.chosen ? strings.format("passage_editor_tag_on", offered.name) : offered.name
            let chip = Chip(theme: theme, clock: clock, title: name) { [weak self] in self?.switchTag(offered) }
            chip.isSelected = offered.chosen
            chip.accessibilityLabel = strings.format(
                offered.chosen ? "passage_editor_tag_take_off" : "passage_editor_tag_put_on", offered.name)
            flow.addSubview(chip)
        }
        if tagFieldFold?.isOpen != true {
            flow.addSubview(
                Chip(theme: theme, clock: clock, title: strings("passage_editor_new_tag")) { [weak self] in self?.openNewTag() })
        }
        flow.invalidateIntrinsicContentSize()
        flow.setNeedsLayout()
    }

    /// Puts the tag `offered` on the passage, or takes it off.
    func switchTag(_ offered: TagChoice.Offered) {
        guard !saving else { return }
        tags = offered.id.map(tags.switched) ?? tags.dropped(offered.name)
        renderTags()
        refreshArchive()
    }

    /// Opens the field for a new tag, with the keyboard.
    func openNewTag() {
        guard let field = tagField, !saving else { return }
        // The keyboard may be up before the field is wholly open.
        tagFieldFold?.show(true) { [weak self] in self?.showTyping() }
        field.becomeFirstResponder()
        renderTags()
    }

    /// Puts the tag typed in the field on the passage and closes the field; an empty field only closes.
    private func newTag() {
        guard let field = tagField else { return }
        tags = tags.typed(field.text ?? "", savedTags ?? [])
        field.text = ""
        field.resignFirstResponder()
        turn(tagFieldFold, false)
        renderTags()
        refreshArchive()
    }

    // MARK: Repeat, levels, about

    /// The heading, the repeat between − and +, and the day it comes next under it.
    private func repeatBlockView(_ theme: Theme) -> UIView {
        let shown = Label(theme: theme, style: .bodyStrong)
        shown.textAlignment = .center
        repeatShown = shown
        let accent = theme.palette.accent
        let fewer = IconButton(
            clock: clock, icon: ArtworkView(MinusIcon.of(accent), theme: theme, height: IconButton.icon),
            description: strings("passage_editor_repeat_fewer")
        ) { [weak self] in self?.changeRepeat(RepeatEvery.fewer(self?.repeatEveryDays)) }
        let more = IconButton(
            clock: clock, icon: ArtworkView(PlusIcon.of(accent), theme: theme, height: IconButton.icon),
            description: strings("passage_editor_repeat_more")
        ) { [weak self] in self?.changeRepeat(RepeatEvery.more(self?.repeatEveryDays)) }
        let row = UIStackView(arrangedSubviews: [fewer, shown, more])
        row.axis = .horizontal
        row.alignment = .center
        let next = Label(theme: theme, style: .caption, color: theme.palette.textSecond)
        next.textAlignment = .center
        repeatNext = next
        let nextFold = fold(next)
        repeatNextFold = nextFold
        let block = UIStackView(arrangedSubviews: [Self.heading(theme, strings("passage_editor_repeat")), row, nextFold])
        block.axis = .vertical
        block.setCustomSpacing(CGFloat(Metrics.spaceS), after: block.arrangedSubviews[0])
        return block
    }

    /// Repeats the saved passage every `days` days once it is saved, or not at all when nil.
    func changeRepeat(_ days: Int?) {
        guard !saving, saved != nil else { return }
        repeatEveryDays = days
        refreshRepeat()
    }

    /// The repeat as the editor has it, and the day it comes next once the history is read.
    private func refreshRepeat() {
        turn(repeatBlock, saved != nil && address != nil)
        let days = repeatEveryDays
        repeatShown?.show(
            days == nil
                ? strings("passage_editor_repeat_off")
                : days == 1 ? strings("passage_editor_repeat_daily") : strings.plural("passage_editor_repeat_every", days ?? 0)
        )
        guard let next = repeatNext else { return }
        turn(repeatNextFold, days != nil && about != nil)
        guard let days, let about else { return }
        let today = Self.today()
        let day = RepeatEvery.nextDay(days, about.lastTrainedDay, today)
        let shown = day == today ? strings("passage_editor_repeat_today") : dayLabel(day, today: today, locale: strings.locale)
        next.show(strings.format("passage_editor_repeat_next", shown))
    }

    /// The heading with the level ready to take, and the five steps under it.
    private func levelBlockView(_ theme: Theme) -> UIView {
        let ready = Chip(theme: theme, clock: clock, title: "") { [weak self] in
            guard let self, let saved = self.saved, let ready = SavedPassageEdit.ready(saved, self.level ?? saved.level) else { return }
            self.pickLevel(ready)
        }
        ready.isSelected = true
        readyChip = ready
        let heading = Self.heading(theme, strings("passage_editor_level"))
        heading.setContentHuggingPriority(.init(1), for: .horizontal)
        let headingRow = UIStackView(arrangedSubviews: [heading, ready])
        headingRow.axis = .horizontal
        headingRow.alignment = .center
        let steps = LevelSteps(theme: theme, clock: clock, strings: strings) { [weak self] in self?.pickLevel($0) }
        levelSteps = steps
        let block = UIStackView(arrangedSubviews: [headingRow, steps])
        block.axis = .vertical
        block.spacing = CGFloat(Metrics.spaceM)
        return block
    }

    /// Trains the saved passage at `picked` once it is saved, when its history has earned that level.
    func pickLevel(_ picked: PassageLevel) {
        guard let saved, !saving, SavedPassageEdit.pickable(saved).contains(picked) else { return }
        level = picked
        refreshLevel()
    }

    /// The steps and the level ready to take, for a saved passage once it is read.
    private func refreshLevel() {
        turn(levelBlock, saved != nil && level != nil && address != nil)
        guard let saved, let level else { return }
        let ready = SavedPassageEdit.ready(saved, level)
        levelSteps?.show(chosen: level, reached: saved.maxLevel, ready: ready)
        guard let chip = readyChip else { return }
        // The chip keeps its room once taken, so the steps under it stay where the finger is.
        chip.alpha = ready == nil ? 0 : 1
        chip.isEnabled = ready != nil
        chip.accessibilityElementsHidden = ready == nil
        if let ready {
            chip.show(
                strings.format("passage_editor_level_ready", ready.number),
                description: strings.format("passage_editor_level_take", ready.number)
            )
        }
    }

    /// Reads again what the saved passage's history tells; an answer to an earlier read is dropped.
    private func reloadAbout() {
        guard passageId != nil else { return }
        aboutLoads += 1
        let loadNumber = aboutLoads
        loadAbout { [weak self] loaded in
            guard let self, loadNumber == self.aboutLoads else { return }
            switch loaded {
            case .success(let about): self.about = about
            case .failure(let error):
                print("PassageEditor: history of the passage not read: \(error)")
                self.about = nil
            }
            self.refresh()
        }
    }

    /// Whether `text` is the one the history's word marks count in: the saved passage's address
    /// and translation, and its stored text unchanged (an ESV passage stores none).
    private func showsSavedText(_ text: String) -> Bool {
        guard let saved else { return false }
        return address == saved.address && OwnText.storedId(translationId) == saved.translationId
            && (saved.text.isEmpty || text == saved.text)
    }

    /// `text` in the scripture style, the words that slip most softly marked while it is the
    /// text they slipped in.
    private func marked(_ text: String) -> NSAttributedString {
        let theme = theme()
        let shown = NSMutableAttributedString(attributedString: theme.text(text, .scripture))
        let slipping = about?.slipping ?? []
        guard !slipping.isEmpty, showsSavedText(text) else { return shown }
        let mark = theme.color(blend(theme.palette.background, theme.palette.accent, Self.mark))
        for (index, range) in PassageText.wordRanges(text).enumerated() where slipping.contains(index) {
            shown.addAttribute(.backgroundColor, value: mark, range: NSRange(location: range.lowerBound, length: range.count))
        }
        return shown
    }

    /// "Often mixed up with …" under the card, while it shows the saved passage's address.
    private func refreshMixedUp() {
        guard let note = mixedUpNote else { return }
        let other = saved?.address == address && !edited.editing ? about?.oftenMixedUpWith : nil
        turn(mixedUpFold, other != nil)
        if let other { note.show(strings.format("passage_editor_mixed_up", other.format(language))) }
    }

    /// About this passage: when it was added and last trained, how often and how long, when each level was reached.
    private func refreshAbout() {
        guard let block = aboutBlock else { return }
        turn(aboutFold, about != nil && saved != nil && address != nil)
        guard let about, about != aboutShown else { return }
        aboutShown = about
        let theme = theme()
        let today = Self.today()
        let shown = { (day: LocalDate) in dayLabel(day, today: today, locale: self.strings.locale) }
        var lines = [strings.format("passage_editor_added", shown(LocalDate.of(about.addedAt, in: .current)))]
        if let last = about.lastTrainedDay {
            lines.append(strings.format("passage_editor_last_trained", shown(last)))
            lines.append(strings.plural("passage_editor_trained", about.sessions, strings.duration(about.timeMs)))
        } else {
            lines.append(strings("passage_editor_not_trained"))
        }
        for reached in about.levelsReached {
            lines.append(strings.format("passage_editor_level_reached", reached.level.number, shown(reached.day)))
        }
        block.arrangedSubviews.forEach { $0.removeFromSuperview() }
        block.addArrangedSubview(Self.heading(theme, strings("passage_editor_about")))
        for line in lines {
            if let last = block.arrangedSubviews.last { block.setCustomSpacing(CGFloat(Metrics.spaceS), after: last) }
            block.addArrangedSubview(Label(theme: theme, style: .body, text: line))
        }
    }

    // MARK: Archive, delete, join

    /// Join, and under it Archive or its way back with Delete beside it while the passage is archived.
    private func archiveBlockView(_ theme: Theme) -> UIView {
        let archive = Button(theme: theme, clock: clock, kind: .secondary, title: strings("passage_swipe_archive")) { [weak self] in
            self?.switchArchive()
        }
        archiveButton = archive
        let delete = Button(theme: theme, clock: clock, kind: .danger, title: strings("passage_swipe_delete")) { [weak self] in
            self?.askDelete()
        }
        deleteButton = delete
        let join = Button(theme: theme, clock: clock, kind: .secondary, title: strings("passage_join")) { [weak self] in
            self?.openJoin()
        }
        joinButton = join
        let joinFold = fold(join, below: Metrics.spaceM)
        self.joinFold = joinFold
        let row = UIStackView(arrangedSubviews: [archive, delete])
        row.axis = .horizontal
        row.distribution = .fillEqually
        row.spacing = CGFloat(Metrics.spaceM)
        let block = UIStackView(arrangedSubviews: [joinFold, row])
        block.axis = .vertical
        return block
    }

    /// Reads again the passages this one can be joined with.
    private func reloadJoinChoices() {
        guard passageId != nil else { return }
        joinLoads += 1
        let loadNumber = joinLoads
        loadJoinChoices { [weak self] loaded in
            guard let self, loadNumber == self.joinLoads else { return }
            switch loaded {
            case .success(let choices): self.joinChoices = choices
            case .failure(let error):
                print("PassageEditor: passages to join with not read: \(error)")
                self.joinChoices = nil
            }
            self.refreshArchive()
        }
    }

    /// Opens the join sheet over the passages this one can be joined with; one at a time.
    func openJoin() {
        guard let root, let saved, let choices = joinChoices, !choices.isEmpty, !saving, !changed, openJoinSheet == nil else { return }
        let first = TranslationNames.title(saved.address, saved.translationId, interfaceLanguage)
        let sheet = JoinSheet(
            theme: theme(), clock: clock, strings: strings, firstTitle: first,
            choices: choices.map { other in
                JoinSheet.Choice(
                    id: other.id, title: other.title, preview: PassageJoin.preview(other.text),
                    joinedTitle: TranslationNames.title(saved.address.span(with: other.address), saved.translationId, interfaceLanguage)
                )
            }
        ) { [weak self] otherId in self?.joinNow(otherId) }
        joinSheet = sheet
        sheet.show(in: root)
    }

    /// Joins this passage and `otherId` through `join`, which opens the passage they become.
    func joinNow(_ otherId: String) {
        guard !saving, saved != nil else { return }
        saving = true
        refresh()
        join(otherId) { [weak self] result in
            guard let self else { return }
            self.saving = false
            let joined: Passage?
            switch result {
            case .success(let passage): joined = passage
            case .failure(let error):
                print("PassageEditor: passages not joined: \(error)")
                joined = nil
            }
            if let joined {
                self.toast(
                    self.strings.format(
                        "passage_joined", TranslationNames.title(joined.address, joined.translationId, self.interfaceLanguage)))
            } else {
                self.toast(self.strings("passage_join_failed"))
            }
            self.refresh()
            self.reloadJoinChoices()
        }
    }

    /// Whether the passage is archived as the editor shows it; false until the tags are read.
    var archived: Bool { savedTags.map(tags.archived) ?? false }

    /// Puts the passage in the archive, or takes it out, once Save keeps it; known only once the tags are read.
    func switchArchive() {
        guard let savedTags, !saving, saved != nil else { return }
        tags = tags.archivedAs(!archived, savedTags)
        refreshArchive()
    }

    /// Asks before deleting the archived passage; one question at a time.
    private func askDelete() {
        guard let root, !saving, archived, deleteDialog.map({ $0.superview == nil || $0.isClosing }) ?? true else { return }
        let dialog = ConfirmDialog(
            theme: theme(), clock: clock, strings: strings,
            title: strings("passage_delete_title"), text: strings("passage_delete_text"),
            confirm: strings("passage_swipe_delete"), kind: .danger
        ) { [weak self] in self?.deleteNow() }
        deleteDialog = dialog
        dialog.show(in: root)
    }

    /// Hands the archived passage to `delete`, and runs `done` once it is gone.
    func deleteNow() {
        guard !saving, archived else { return }
        saving = true
        refresh()
        delete { [weak self] in
            guard let self else { return }
            self.saving = false
            self.done()
        }
    }

    /// Archive or its way back, and Delete while archived, for a saved passage once it and the tags are read.
    private func refreshArchive() {
        turn(archiveBlock, saved != nil && savedTags != nil && address != nil)
        let archived = archived
        if let archiveButton {
            archiveButton.title = strings(archived ? "passage_swipe_unarchive" : "passage_swipe_archive")
            archiveButton.isEnabled = !saving
        }
        if let deleteButton {
            // Delete keeps its room while hidden, so Archive stays where the finger is.
            deleteButton.alpha = archived ? 1 : 0
            deleteButton.accessibilityElementsHidden = !archived
            deleteButton.isEnabled = archived && !saving
        }
        turn(joinFold, joinChoices?.isEmpty == false)
        joinButton?.isEnabled = !saving && !changed
    }

    // MARK: Showing

    private func refresh() {
        guard let title else { return }
        let theme = theme()
        let p = theme.palette
        // A saved passage on its way has an address, so its title does not ask for one meanwhile.
        theme.style(title, address?.format(language) ?? (passageId != nil ? "" : strings("passage_choose_address")), .title)
        title.accessibilityLabel = address.map { strings.format("passage_editor_change_address", $0.format(language)) }
        chip?.show(
            ownText ? strings("own_text") : TranslationNames.of(translationId) ?? "",
            description: strings("passage_editor_change_translation"))
        let text = edited.ready ? edited.text : nil
        if let label = scripture {
            label.numberOfLines = textOpen || text == nil ? 0 : Self.collapsedLines
            if let text {
                label.attributedText = marked(text)
            } else {
                let note: String
                if address == nil {
                    note = ""
                } else if edited.text != nil || typed {
                    note = strings("passage_editor_text_hint")
                } else if missing {
                    note = strings("passage_editor_text_missing")
                } else {
                    note = strings("passage_editor_text_coming")
                }
                theme.style(label, note, .body, color: p.textSecond)
            }
            label.lineBreakMode = .byTruncatingTail
            root?.setNeedsLayout()
        }
        let editing = address != nil && edited.editing
        card?.isHidden = address == nil || editing
        turn(esvFold, text != nil && !editing && EsvCredit.due([translationId]))
        turn(tagsBlock, address != nil)
        fieldBlock?.isHidden = !editing
        editLink?.isHidden = !(editable && (edited.fetched != nil || missing || typed))
        if let putBackChip {
            putBackChip.isHidden = !edited.canPutBack
            putBackChip.show(strings.format("passage_editor_put_back", TranslationNames.of(translationId) ?? ""))
        }
        // Own text has no translation's text it was changed from; a saved text is known to be
        // changed only once the translation's has come.
        turn(changedNote, edited.own != nil && !typed && (passageId == nil || edited.fetched != nil))
        showUntypeable()
        refreshMixedUp()
        refreshRepeat()
        refreshLevel()
        refreshAbout()
        refreshArchive()
        refreshButtons()
    }

    /// The note under a text longer than its first lines, and the tap on the card that opens and
    /// folds it, once the text is laid out.
    private func refreshCut(_ label: UILabel) {
        let width = label.bounds.width
        guard width > 0 else { return }
        let room = CGRect(x: 0, y: 0, width: width, height: .greatestFiniteMagnitude)
        let whole = label.textRect(forBounds: room, limitedToNumberOfLines: 0).height
        let first = label.textRect(forBounds: room, limitedToNumberOfLines: Self.collapsedLines).height
        let long = edited.ready && whole > first + 1
        let note = strings(textOpen ? "passage_editor_collapse_text" : "passage_editor_whole_text")
        if moreNote?.text != note { moreNote?.show(note) }
        if moreNote?.isHidden != !long { moreNote?.isHidden = !long }
        cardTap?.isEnabled = long
        card?.accessibilityTraits = long ? .button : .none
    }

    /// Shows the whole of a long text, or folds it back to its first lines.
    private func toggleText() {
        textOpen.toggle()
        refresh()
    }

    /// The bottom button and Save, which follow the text, the address and whether a save is under way.
    private func refreshButtons() {
        let text = edited.ready ? edited.text : nil
        if let addButton {
            // The button keeps out of the way while it has nothing to do and while the keyboard is open.
            let shown = address != nil && keyboardHeight == 0
            addButton.isHidden = !shown
            backdrop?.isHidden = !shown
            if passageId == nil {
                addButton.title = address.map { strings.format("passage_editor_add", $0.format(language)) } ?? ""
                addButton.isEnabled = text != nil && !saving
            } else {
                addButton.title = strings("passage_train")
                addButton.isEnabled = saved != nil && !saving
            }
        }
        if let saveLink {
            saveLink.isEnabled = saved != nil && !saving && (text != nil || translationId == TranslationText.esv)
            saveLink.alpha = saveLink.isEnabled ? 1 : CGFloat(Metrics.disabledAlpha)
        }
    }

    // MARK: Room at the bottom

    /// The keyboard reaches `height` up into the screen: the content ends above it, the bottom
    /// button hides, and the field being typed in scrolls into sight with a screen edge of room
    /// under it.
    private func followKeyboard(_ height: CGFloat) {
        keyboardHeight = height
        fitBottom()
        refreshButtons()
        showTyping()
    }

    /// Scrolls the field the open keyboard types into wholly into sight.
    private func showTyping() {
        guard keyboardHeight > 0, let scroll, let typing = firstResponder else { return }
        scroll.layoutIfNeeded()
        let edge = CGFloat(Metrics.screenEdge)
        scroll.scrollRectToVisible(typing.convert(typing.bounds, to: scroll).insetBy(dx: 0, dy: -edge), animated: true)
    }

    /// The field the keyboard types into, nil while none is.
    private var firstResponder: UIView? {
        [tagField as UIView?, field].compactMap { $0 }.first { $0.isFirstResponder }
    }

    /// Ends the content above the home indicator and the bottom button, or just above the open keyboard.
    private func fitBottom() {
        guard let root, let scroll, let column else { return }
        let gap = CGFloat(BottomInset.gap)
        let bottom = max(root.safeAreaInsets.bottom, keyboardHeight) + gap
        if scroll.contentInset.bottom != bottom { scroll.contentInset.bottom = bottom }
        let room = keyboardHeight > 0 ? 0 : CGFloat(Metrics.buttonHeight + Metrics.screenEdge)
        if column.directionalLayoutMargins.bottom != room { column.directionalLayoutMargins.bottom = room }
    }

    // MARK: Saved state

    override func save(into state: inout JsonObject) {
        if let passageId { state[Self.passageIdKey] = .string(passageId) }
        state[Self.translationKey] = .string(translationId)
        if let address { state[Self.addressKey] = .array(address.numbers().map { JsonValue.integer(Int64($0)) }) }
        if let own = edited.own { state[Self.ownTextKey] = .string(own) }
        state[Self.editingKey] = .boolean(edited.editing)
        tags.write(into: &state)
        if let level { state[Self.levelKey] = .integer(Int64(level.number)) }
        if let repeatEveryDays { state[Self.repeatKey] = .integer(Int64(repeatEveryDays)) }
        if let scroll { state[Self.scrollKey] = .decimal(Double(scroll.contentOffset.y)) }
    }

    /// The saved passage a saved editor had open; nil for a new passage.
    static func passageId(_ state: JsonObject) -> String? {
        guard case .string(let id)? = state[passageIdKey] else { return nil }
        return id
    }

    /// The translation a saved editor had; nil when none was saved.
    static func translationId(_ state: JsonObject) -> String? {
        guard case .string(let id)? = state[translationKey] else { return nil }
        return id
    }

    /// The address a saved editor had; nil when it had none or what was saved does not make one.
    static func address(_ state: JsonObject) -> Address? {
        guard case .array(let items)? = state[addressKey] else { return nil }
        let numbers = items.compactMap { item -> Int? in
            if case .integer(let number) = item { return Int(exactly: number) }
            return nil
        }
        return numbers.count == items.count ? Address.of(numbers: numbers) : nil
    }

    /// The text a saved editor had changed by hand, and whether its field was open; the
    /// translation's text comes again.
    static func edited(_ state: JsonObject) -> EditedText {
        var own: String?
        if case .string(let text)? = state[ownTextKey] { own = text }
        var editing = false
        if case .boolean(let open)? = state[editingKey] { editing = open }
        return EditedText(own: own, editing: editing)
    }

    /// The tags a saved editor had chosen, the archive among them.
    static func tags(_ state: JsonObject) -> TagChoice { TagChoice.read(state) }

    /// The level a saved editor had picked; nil when it had none.
    static func level(_ state: JsonObject) -> PassageLevel? {
        guard case .integer(let number)? = state[levelKey], let level = Int(exactly: number) else { return nil }
        return PassageLevel.of(level)
    }

    /// How many days a saved editor had the passage repeated every; nil for not repeated.
    static func repeatEveryDays(_ state: JsonObject) -> Int? {
        guard case .integer(let days)? = state[repeatKey], days > 0 else { return nil }
        return Int(exactly: days)
    }

    /// How far the editor was scrolled when `state` was saved; nil when it was not.
    static func scrollY(_ state: JsonObject) -> CGFloat? {
        guard case .decimal(let y)? = state[scrollKey] else { return nil }
        return CGFloat(y)
    }

    private static let passageIdKey = "passageId"
    private static let translationKey = "translation"
    private static let addressKey = "address"
    private static let ownTextKey = "ownText"
    private static let editingKey = "editing"
    private static let levelKey = "level"
    private static let repeatKey = "repeatEveryDays"
    private static let scrollKey = "scrollY"
    private static let mark: Float = 0.3
    private static let fieldLines = 5

    /// The lines a long text shows until it is opened: enough to read it, few enough that what is under it stays in reach.
    private static let collapsedLines = 8

    // MARK: Helpers

    private static func today() -> LocalDate { LocalDate.of(Storage.systemClock(), in: .current) }

    private static func heading(_ theme: Theme, _ text: String) -> Label {
        let label = Label(theme: theme, style: .overline, text: text, color: theme.palette.textSecond)
        label.accessibilityTraits = .header
        return label
    }

    /// `view` at its own size at the start of a full-width row.
    private static func leading(_ view: UIView) -> UIView {
        let spacer = UIView()
        spacer.setContentHuggingPriority(.init(1), for: .horizontal)
        let row = UIStackView(arrangedSubviews: [view, spacer])
        row.axis = .horizontal
        return row
    }

    /// `view` at its own size at the end of a full-width row.
    private static func trailing(_ view: UIView) -> UIView {
        let spacer = UIView()
        spacer.setContentHuggingPriority(.init(1), for: .horizontal)
        let row = UIStackView(arrangedSubviews: [spacer, view])
        row.axis = .horizontal
        return row
    }

    /// Adds `view` to the end of `column`, `gap` points below the view before it.
    private func add(_ view: UIView, to column: UIStackView, gap: Float) {
        if let last = column.arrangedSubviews.last { column.setCustomSpacing(CGFloat(gap), after: last) }
        column.addArrangedSubview(view)
    }
}

/// The editor's own view: tells `onLayout` after each layout and `onShown` each time it comes into a window.
@MainActor
private final class EditorRoot: UIView {
    var onLayout: () -> Void = {}
    var onShown: () -> Void = {}

    override func layoutSubviews() {
        super.layoutSubviews()
        onLayout()
    }

    override func didMoveToWindow() {
        super.didMoveToWindow()
        if window != nil { onShown() }
    }
}

/// The delegate of the editor's fields and the target of its taps, which the screen, not being an
/// object UIKit can call, hands its closures to.
@MainActor
private final class FieldDelegates: NSObject, UITextViewDelegate, UITextFieldDelegate, UIGestureRecognizerDelegate {
    var onTextChange: (UITextView) -> Void = { _ in }
    var onReturn: () -> Void = {}
    var onTitle: () -> Void = {}
    var onCard: () -> Void = {}

    /// The longest text the one-line field takes, in UTF-16 units.
    var maxFieldUnits = Int.max

    func textViewDidChange(_ textView: UITextView) { onTextChange(textView) }

    func textFieldShouldReturn(_ textField: UITextField) -> Bool {
        onReturn()
        return false
    }

    func textField(_ textField: UITextField, shouldChangeCharactersIn range: NSRange, replacementString string: String) -> Bool {
        (textField.text ?? "").utf16.count - range.length + string.utf16.count <= maxFieldUnits
    }

    @objc func tappedTitle() { onTitle() }

    @objc func tappedCard() { onCard() }

    /// A tap on the card's Edit link is the link's, not the card's.
    func gestureRecognizer(_ gestureRecognizer: UIGestureRecognizer, shouldReceive touch: UITouch) -> Bool {
        !(touch.view is UIControl)
    }
}
