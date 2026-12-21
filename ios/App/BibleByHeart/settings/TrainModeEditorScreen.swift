import Core
import UIKit

/// One train mode's editor: its name, whether it is on, how many tests a session takes, the
/// translation, order and level of its passages, and the tags it includes and leaves out. Each
/// change shows at once and is stored through `saveMode`, one after another in the order made; a
/// deleted mode `leave`s. The mode is read by `loadMode`; a mode that is not there leaves at once.
///
/// Deleting asks first and is not offered for a mode that ships with the app.
@MainActor
final class TrainModeEditorScreen: Screen {
    typealias Load = (String, @escaping (Result<TrainModeEdit.Loaded?, any Error>) -> Void) -> Void

    private let theme: () -> Theme
    private let clock: FrameClock
    private let strings: Strings
    let modeId: String
    private let translations: [ShippedTranslation]
    private let loadMode: Load
    /// Stores what changed from the first mode to the second.
    private let saveMode: (TrainMode, TrainMode, @escaping () -> Void) -> Void
    private let deleteMode: (TrainMode, @escaping (Bool) -> Void) -> Void
    private let leave: () -> Void
    let report: () -> Void
    private let restoredScrollY: CGFloat?

    private var frame: SettingsFrame?

    /// The mode as last read or changed; nil until it is read.
    private var mode: TrainMode?

    /// The reads, saves and deletes, one after another in the order they were asked, so a save
    /// never lands after a later change or after the delete.
    private let edits = SerialQueue()

    private var nameField: Input?
    /// The name field holds its delegate only weakly.
    private lazy var nameDelegate = InputDelegate(maxUnits: TrainModeEdit.nameMax) { [weak self] in
        self?.nameField?.resignFirstResponder()
    }
    private var enabledToggle: Toggle?
    private var enabledRow: ListRow?
    private var lengthRow: ListRow?
    private var translationRow: ListRow?
    private var orderRow: ListRow?
    private var levelRow: ListRow?
    private var deleteButton: Button?

    /// The sections of tag chips, added once the tags are read.
    private let tagsHolder = UIStackView()

    /// Each tag chip with whether the mode shows it chosen, to paint it again after a change.
    private var tagChips: [(chip: Chip, chosen: (TrainMode) -> Bool)] = []

    init(
        kind: String,
        theme: @escaping () -> Theme,
        clock: FrameClock,
        strings: Strings,
        modeId: String,
        translations: [ShippedTranslation],
        loadMode: @escaping Load,
        saveMode: @escaping (TrainMode, TrainMode, @escaping () -> Void) -> Void,
        deleteMode: @escaping (TrainMode, @escaping (Bool) -> Void) -> Void,
        leave: @escaping () -> Void,
        report: @escaping () -> Void,
        restoredScrollY: CGFloat? = nil
    ) {
        self.theme = theme
        self.clock = clock
        self.strings = strings
        self.modeId = modeId
        self.translations = translations
        self.loadMode = loadMode
        self.saveMode = saveMode
        self.deleteMode = deleteMode
        self.leave = leave
        self.report = report
        self.restoredScrollY = restoredScrollY
        super.init(kind: kind)
    }

    override func createView() -> UIView {
        let theme = theme()
        let edge = CGFloat(Metrics.screenEdge)
        let frame = SettingsFrame(
            screen: self, theme: theme, clock: clock, strings: strings, title: strings("settings_train_mode_edit_title"),
            report: { [weak self] in self?.report() }, restoredScrollY: restoredScrollY)
        self.frame = frame
        let column = frame.column

        let nameBox = UIView()
        let name = Input(theme: theme, hint: strings("settings_train_mode_name"))
        nameField = name
        name.accessibilityLabel = strings("settings_train_mode_name")
        name.returnKeyType = .done
        name.delegate = nameDelegate
        name.addAction(
            UIAction { [weak self, weak name] _ in
                guard let typed = name?.text else { return }
                self?.change { mode in
                    var next = mode
                    next.name = typed
                    return next
                }
            }, for: .editingChanged)
        name.translatesAutoresizingMaskIntoConstraints = false
        nameBox.addSubview(name)
        let room = CGFloat(Metrics.spaceM)
        NSLayoutConstraint.activate([
            name.topAnchor.constraint(equalTo: nameBox.topAnchor, constant: room),
            name.bottomAnchor.constraint(equalTo: nameBox.bottomAnchor, constant: -room),
            name.leadingAnchor.constraint(equalTo: nameBox.leadingAnchor, constant: edge),
            name.trailingAnchor.constraint(equalTo: nameBox.trailingAnchor, constant: -edge),
        ])
        let toggle = Toggle(theme: theme, clock: clock, on: false)
        enabledToggle = toggle
        let enabled = ListRow(theme: theme, clock: clock, title: strings("settings_train_mode_enabled")) { [weak self] in
            self?.change { mode in
                var next = mode
                next.enabled = !mode.enabled
                return next
            }
        }
        enabled.setTrailing(toggle)
        enabledRow = enabled
        RowGroup.add(to: column, theme: theme, heading: strings("settings_train_mode_edit_heading"), rows: [nameBox, enabled])

        let length = choiceRow(theme, "settings_train_mode_length") { [weak self] in self?.askLength() }
        let translation = choiceRow(theme, "settings_train_mode_translation") { [weak self] in self?.askTranslation() }
        let order = choiceRow(theme, "settings_train_mode_order") { [weak self] in self?.askOrder() }
        let level = choiceRow(theme, "settings_train_mode_level") { [weak self] in self?.askLevel() }
        lengthRow = length
        translationRow = translation
        orderRow = order
        levelRow = level
        RowGroup.add(
            to: column, theme: theme, heading: strings("settings_train_mode_passages_heading"),
            rows: [length, translation, order, level])

        tagsHolder.axis = .vertical
        column.setCustomSpacing(CGFloat(Metrics.spaceXXL), after: column.arrangedSubviews.last ?? tagsHolder)
        column.addArrangedSubview(tagsHolder)

        let delete = Button(theme: theme, clock: clock, kind: .danger, title: strings("settings_train_mode_delete")) { [weak self] in
            self?.askDelete()
        }
        deleteButton = delete
        column.setCustomSpacing(CGFloat(Metrics.spaceXXL), after: tagsHolder)
        column.addArrangedSubview(delete)

        edits.add { [weak self] onDone in
            guard let self else { return onDone() }
            self.loadMode(self.modeId) { [weak self] loaded in
                defer { onDone() }
                guard let self else { return }
                switch loaded {
                case .success(let found?):
                    self.mode = found.mode
                    self.showTags(found.tags)
                    self.show(found.mode)
                    self.frame?.restoreScroll()
                case .success(nil): self.leave()
                // The failure is in the device log already.
                case .failure: break
                }
            }
        }
        return frame.root
    }

    override func save(into state: inout JsonObject) {
        state[Self.modeIdKey] = .string(modeId)
        frame?.save(into: &state)
    }

    /// The id of the mode a saved editor was open on.
    static func modeId(_ state: JsonObject) -> String? {
        guard case .string(let id)? = state[modeIdKey] else { return nil }
        return id
    }

    private static let modeIdKey = "modeId"

    override func parts() -> [UIView] { frame?.column.arrangedSubviews ?? [] }

    /// A row titled by the string `title` that opens a choice, its value as the line under it.
    private func choiceRow(_ theme: Theme, _ title: String, open: @escaping () -> Void) -> ListRow {
        ListRow(theme: theme, clock: clock, title: strings(title)) { [weak self] in
            guard self?.mode != nil else { return }
            open()
        }
    }

    /// Shows `shown` in the fields; a name already in the field is left alone, so the cursor stays.
    private func show(_ shown: TrainMode) {
        if let field = nameField, field.text != shown.name { field.text = shown.name }
        enabledToggle?.isOn = shown.enabled
        enabledRow?.accessibilityTraits = shown.enabled ? [.button, .selected] : .button
        lengthRow?.subtitle = lengthLabel(shown.sessionLength)
        translationRow?.subtitle = translationName(shown.translationId)
        orderRow?.subtitle = PassageOrders.choices.first { $0.order == shown.order }.map { strings($0.name) }
        levelRow?.subtitle = levelLabel(shown.testAsLevel)
        for (chip, chosen) in tagChips { chip.isSelected = chosen(shown) }
        deleteButton?.isEnabled = TrainModeEdit.canDelete(shown)
    }

    /// Adds the chips of the tags a mode includes and of those it leaves out, or a line saying
    /// there are none. A tag chip is chosen in the section it belongs to; `mode` is set first.
    private func showTags(_ tags: [Tag]) {
        let theme = theme()
        if tags.isEmpty {
            let none = Label(theme: theme, style: .body, text: strings("settings_train_mode_no_tags"), color: theme.palette.textSecond)
            none.numberOfLines = 0
            tagsHolder.addArrangedSubview(none)
        } else {
            tagSection(
                tags, "settings_train_mode_include_tags", chosen: { $0.includeTagIds.contains($1) }, toggled: TrainModeEdit.toggleInclude)
            tagSection(
                tags, "settings_train_mode_exclude_tags", chosen: { $0.excludeTagIds.contains($1) }, toggled: TrainModeEdit.toggleExclude)
        }
    }

    /// One heading with a chip for each of `tags`: `chosen` says whether the mode puts a tag in this
    /// section, and a tap runs `toggled` on the mode for that tag.
    private func tagSection(
        _ tags: [Tag], _ heading: String, chosen: @escaping (TrainMode, String) -> Bool, toggled: @escaping (TrainMode, String) -> TrainMode
    ) {
        let theme = theme()
        let title = Label(theme: theme, style: .overline, text: strings(heading), color: theme.palette.textSecond)
        title.accessibilityTraits = .header
        if let before = tagsHolder.arrangedSubviews.last { tagsHolder.setCustomSpacing(CGFloat(Metrics.spaceXXL), after: before) }
        tagsHolder.addArrangedSubview(title)
        let flow = ChipFlow(gap: Metrics.spaceS)
        for tag in tags {
            let shows: (TrainMode) -> Bool = { chosen($0, tag.id) }
            let chip = Chip(theme: theme, clock: clock, title: tag.name) { [weak self] in
                self?.change { toggled($0, tag.id) }
            }
            chip.isSelected = mode.map(shows) ?? false
            tagChips.append((chip, shows))
            flow.addSubview(chip)
        }
        tagsHolder.setCustomSpacing(CGFloat(Metrics.spaceM), after: title)
        tagsHolder.addArrangedSubview(flow)
    }

    /// A session length as the editor shows it.
    private func lengthLabel(_ length: Int?) -> String {
        length.map(String.init) ?? strings("settings_train_mode_length_all")
    }

    /// A tested level as the editor shows it.
    private func levelLabel(_ level: PassageLevel?) -> String {
        level.map { strings.format("passage_list_level", $0.number) } ?? strings("settings_train_mode_level_own")
    }

    /// The name of the translation `id`; "Any translation" for nil.
    private func translationName(_ id: String?) -> String {
        guard let id else { return strings("settings_train_mode_translation_any") }
        return TranslationNames.of(id) ?? id
    }

    /// Applies `update` to the mode, shows it and stores it; nothing when it is unchanged.
    private func change(_ update: (TrainMode) -> TrainMode) {
        guard let current = mode else { return }
        let next = update(current)
        guard next != current else { return }
        mode = next
        show(next)
        edits.add { [weak self] onDone in
            guard let self else { return onDone() }
            self.saveMode(current, next, onDone)
        }
    }

    /// Opens the session lengths; the chosen one is stored at once.
    private func askLength() {
        guard let current = mode else { return }
        let lengths = TrainModeEdit.lengths
        choose("settings_train_mode_length", lengths.map(lengthLabel), lengths.firstIndex(of: current.sessionLength)) { [weak self] i in
            self?.change { mode in
                var next = mode
                next.sessionLength = lengths[i]
                return next
            }
        }
    }

    /// Opens the translations, "Any translation" first; the chosen one is stored at once.
    private func askTranslation() {
        guard let current = mode else { return }
        let translations = translations
        let options = [strings("settings_train_mode_translation_any")] + translations.map(\.name)
        let chosen = current.translationId.map { id in translations.firstIndex { $0.id == id }.map { $0 + 1 } } ?? 0
        choose("settings_train_mode_translation", options, chosen) { [weak self] i in
            self?.change { mode in
                var next = mode
                next.translationId = i == 0 ? nil : translations[i - 1].id
                return next
            }
        }
    }

    /// Opens the orders a list offers; the chosen one is stored at once.
    private func askOrder() {
        guard let current = mode else { return }
        let choices = PassageOrders.choices
        choose("settings_train_mode_order", choices.map { strings($0.name) }, choices.firstIndex { $0.order == current.order }) {
            [weak self] i in
            self?.change { mode in
                var next = mode
                next.order = choices[i].order
                return next
            }
        }
    }

    /// Opens the levels a mode can test at, each passage's own first; the chosen one is stored at once.
    private func askLevel() {
        guard let current = mode else { return }
        let levels = TrainModeEdit.levels
        choose("settings_train_mode_level", levels.map(levelLabel), levels.firstIndex(of: current.testAsLevel)) { [weak self] i in
            self?.change { mode in
                var next = mode
                next.testAsLevel = levels[i]
                return next
            }
        }
    }

    /// The choice dialog titled by the string `title`, `options` with `chosen` marked.
    private func choose(_ title: String, _ options: [String], _ chosen: Int?, onChoose: @escaping (Int) -> Void) {
        guard let root = frame?.root else { return }
        ChoiceDialog(theme: theme(), clock: clock, title: strings(title), options: options, chosen: chosen, onChoose: onChoose).show(
            in: root)
    }

    /// Asks before the mode is deleted, as nothing brings it back.
    private func askDelete() {
        guard let root = frame?.root, let current = mode, TrainModeEdit.canDelete(current) else { return }
        ConfirmDialog(
            theme: theme(), clock: clock, strings: strings,
            title: strings("settings_train_mode_delete_title"), text: strings("settings_train_mode_delete_text"),
            confirm: strings("settings_train_mode_delete"), kind: .danger
        ) { [weak self] in self?.deleteNow() }.show(in: root)
    }

    private func deleteNow() {
        edits.add { [weak self] onDone in
            guard let self, let current = self.mode else { return onDone() }
            self.deleteMode(current) { [weak self] deleted in
                if deleted { self?.leave() }
                onDone()
            }
        }
    }
}
