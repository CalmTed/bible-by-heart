import Core
import UIKit

/// The settings, on one page of groups, each a card of rows with an icon at the start: on/off
/// settings switch in the row, a few choices are chips in the row, a longer list opens a dialog.
///
/// It shows what `loadSettings` hands over, on the main thread. Each change shows at once and goes
/// to `changeSettings`, one at a time and in order, which stores it and calls back on the main
/// thread. A changed language or theme is applied by `relook` once it is stored, which builds the
/// app again in it.
///
/// Under the title, the signed-in account, which opens its screen (`openUser`), or a way to sign in
/// (`openSignIn`). It and what Reset all says of the account follow `accountNews`: each change is
/// read again through `loadAccount`.
///
/// The feedback row and the bug both run `report`.
///
/// Signed in, the sync row under the account follows `sync`: off, it opens the question before the
/// first sync (`openSyncQuestion`); agreed, a tap opens the
/// sync screen (`openSync`). Under it, while the phone does not sync, the switch of anonymous
/// statistics, stored by `turnStatistics`.
@MainActor
final class SettingsScreen: Screen {
    typealias Load = (@escaping (Result<SettingsPage, any Error>) -> Void) -> Void
    typealias Change = (@escaping @Sendable (Settings) -> Settings, @escaping (Result<Settings, any Error>) -> Void) -> Void

    private let theme: () -> Theme
    private let clock: FrameClock
    private let strings: Strings
    private let loadSettings: Load
    private let changeSettings: Change
    private let relook: () -> Void
    private let armReminders: () -> Void
    private let openTrainModes: () -> Void
    private let openTags: () -> Void
    private let openTranslation: () -> Void
    private let openSignIn: () -> Void
    private let openUser: () -> Void
    private let accountNews: AccountNews
    private let loadAccount: UserScreen.Load
    private let tries: [Action]
    private let openLog: () -> Void
    private let saveBackup: (@escaping (Result<URL, any Error>) -> Void) -> Void
    private let restoreBackup: (URL, @escaping (Result<Void, any Error>) -> Void) -> Void
    private let addSwipeTag: (String, @escaping () -> Void) -> Void
    private let sync: SyncDriver
    private let openSyncQuestion: () -> Void
    private let openSync: () -> Void
    private let turnStatistics: (Bool, @escaping (Bool) -> Void) -> Void
    private let reset: (PhoneReset, @escaping (Bool) -> Void) -> Void
    let report: () -> Void

    /// The scroll position to restore once the rows are in; nil once restored or when none was saved.
    private var restoredScrollY: CGFloat?

    private var allParts: [UIView] = []
    private var scroll: ScreenScroll?

    /// Where dialogs open; nil until the view is built.
    private weak var root: UIView?

    /// The page as shown; nil until it is loaded.
    private(set) var page: SettingsPage?

    /// Changes waiting to be stored, in the order they were made.
    private var waiting: [Pending] = []
    private var storing = false

    /// A stored change changed the look; the app is built again once nothing waits.
    private var relookDue = false

    /// Each control with how it shows the page, to show it again after a change.
    private var shows: [(SettingsPage) -> Void] = []

    /// The file picker while it is open.
    private var picker: BackupPicker?

    /// A change to the settings; `relooks` when the app is built again once it is stored.
    private struct Pending {
        let change: @Sendable (Settings) -> Settings
        let relooks: Bool
    }

    init(
        kind: String,
        theme: @escaping () -> Theme,
        clock: FrameClock,
        strings: Strings,
        loadSettings: @escaping Load,
        changeSettings: @escaping Change,
        relook: @escaping () -> Void,
        armReminders: @escaping () -> Void,
        openTrainModes: @escaping () -> Void,
        openTags: @escaping () -> Void,
        openTranslation: @escaping () -> Void,
        openSignIn: @escaping () -> Void,
        openUser: @escaping () -> Void,
        accountNews: AccountNews,
        loadAccount: @escaping UserScreen.Load,
        tries: [Action],
        openLog: @escaping () -> Void,
        saveBackup: @escaping (@escaping (Result<URL, any Error>) -> Void) -> Void,
        restoreBackup: @escaping (URL, @escaping (Result<Void, any Error>) -> Void) -> Void,
        addSwipeTag: @escaping (String, @escaping () -> Void) -> Void,
        sync: SyncDriver,
        openSyncQuestion: @escaping () -> Void,
        openSync: @escaping () -> Void,
        turnStatistics: @escaping (Bool, @escaping (Bool) -> Void) -> Void,
        reset: @escaping (PhoneReset, @escaping (Bool) -> Void) -> Void,
        report: @escaping () -> Void,
        restoredScrollY: CGFloat? = nil
    ) {
        self.theme = theme
        self.clock = clock
        self.strings = strings
        self.loadSettings = loadSettings
        self.changeSettings = changeSettings
        self.relook = relook
        self.armReminders = armReminders
        self.openTrainModes = openTrainModes
        self.openTags = openTags
        self.openTranslation = openTranslation
        self.openSignIn = openSignIn
        self.openUser = openUser
        self.accountNews = accountNews
        self.loadAccount = loadAccount
        self.tries = tries
        self.openLog = openLog
        self.saveBackup = saveBackup
        self.restoreBackup = restoreBackup
        self.addSwipeTag = addSwipeTag
        self.sync = sync
        self.openSyncQuestion = openSyncQuestion
        self.openSync = openSync
        self.turnStatistics = turnStatistics
        self.reset = reset
        self.report = report
        self.restoredScrollY = restoredScrollY
        super.init(kind: kind)
    }

    override func createView() -> UIView {
        let theme = theme()
        let edge = CGFloat(Metrics.screenEdge)
        let root = UIView()
        root.backgroundColor = theme.color(theme.palette.background)
        self.root = root

        let column = UIStackView()
        column.axis = .vertical
        column.isLayoutMarginsRelativeArrangement = true
        column.directionalLayoutMargins = NSDirectionalEdgeInsets(top: CGFloat(TopInset.gap), leading: edge, bottom: 0, trailing: edge)
        let scroll = ScreenScroll(column: column)
        self.scroll = scroll
        scroll.pin(in: root)

        let title = Label(theme: theme, style: .title, text: strings("settings_title"))
        title.accessibilityTraits = .header
        let titleRow = ReportButton.titleRow(
            theme: theme, clock: clock, strings: strings, title: title,
            open: { [weak self] in self?.report() },
            back: makeBackButton(theme: theme, clock: clock, strings: strings))
        column.addArrangedSubview(Inset.frame(titleRow, leading: 0, trailing: -ReportButton.reach))
        allParts = column.arrangedSubviews

        following = accountNews.follow { [weak self] in MainActor.assumeIsolated { self?.readAccount() } }
        // The sync row and what waits for a sync to be off follow each step of a sync.
        syncFollowing = sync.news.follow { [weak self] in
            MainActor.assumeIsolated {
                guard let self, let page = self.page else { return }
                self.showPage(page)
            }
        }
        // Settings a sync brought show once the page is shown.
        dataFollowing = DataNews.shared.follow { [weak self] in MainActor.assumeIsolated { self?.readPage() } }
        loadSettings { [weak self, weak column] loaded in
            guard let self, let column else { return }
            switch loaded {
            case .success(let page):
                self.show(column, page)
                if let y = self.restoredScrollY {
                    self.restoredScrollY = nil
                    self.scroll?.restore(y)
                }
            case .failure:
                // The failure is in the device log already.
                let missing = Label(theme: theme, style: .body, text: self.strings("settings_not_loaded"), color: theme.palette.attention)
                column.setCustomSpacing(CGFloat(Metrics.spaceXL), after: column.arrangedSubviews.last ?? titleRow)
                column.addArrangedSubview(missing)
                self.allParts = column.arrangedSubviews
            }
        }
        return root
    }

    /// Hears of each change of the account while the screen is on the stack.
    private var following: AccountNews.Following?
    private var dataFollowing: News.Following?
    private var syncFollowing: News.Following?

    /// Shows the page with the account signed in now; a page not loaded yet reads it itself.
    private func readPage() {
        loadSettings { [weak self] loaded in
            // A failure is in the device log already.
            guard let self, self.page != nil, case .success(let next) = loaded else { return }
            showPage(next)
        }
    }

    private func readAccount() {
        loadAccount { [weak self] loaded in
            // A failure is in the device log already.
            guard let self, case .success(let account) = loaded, var next = page, next.account != account else { return }
            next.account = account
            showPage(next)
        }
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

    /// The sync row's group and the statistics' card, which bring the room under them themselves.
    private var accountFolds: [Fold] = []

    // MARK: The groups

    /// Builds the groups for `loaded`.
    private func show(_ column: UIStackView, _ loaded: SettingsPage) {
        page = loaded
        let theme = theme()
        let accent = theme.palette.accent
        accountBlock(column, loaded.account)
        syncGroup(column)
        statisticsCard(column)
        group(
            column, "settings_training",
            opens(RowIcons.sessions, "settings_train_modes") { [weak self] in self?.openTrainModes() },
            opens(RowIcons.tag, "settings_tags") { [weak self] in self?.openTags() },
            toggle(RowIcons.level, "settings_auto_level_up", isOn: { $0.autoLevelUp }) { s, on in
                var next = s
                next.autoLevelUp = on
                return next
            },
            opens(
                RowIcons.level, "settings_level_target",
                enabled: { $0.settings.autoLevelUp },
                value: { [strings] page in strings.format("settings_level_target_value", LevelRise.of(page.settings).target.number) }
            ) { [weak self] in self?.chooseLevelTarget() },
            toggle(RowIcons.vibration, "settings_vibration", isOn: { $0.haptics }) { s, on in
                var next = s
                next.haptics = on
                return next
            },
            chips(
                RowIcons.textSize, "settings_scripture_size",
                names: Self.sizes.map { _ in "A" },
                chosen: { s in Self.sizes.firstIndex { $0.size == s.scriptureSize } },
                relooks: true,
                spoken: Self.sizes.map { strings($0.name) },
                styles: Self.sizes.map { Self.sizeStyle($0.size, shownAt: theme.scriptureSize) }
            ) { s, i in
                var next = s
                next.scriptureSize = Self.sizes[i].size
                return next
            }
        )
        group(
            column, "settings_reminders",
            toggle(RowIcons.bell, "settings_remind_me", isOn: { $0.reminders }, line: "settings_remind_me_line") { s, on in
                var next = s
                next.reminders = on
                return next
            },
            toggle(RowIcons.clock, "settings_smart_time", isOn: { $0.smartReminderTime }) { s, on in
                var next = s
                next.smartReminderTime = on
                return next
            },
            opens(
                RowIcons.clock, "settings_reminder_time",
                enabled: { !$0.settings.smartReminderTime },
                value: { page in String(format: "%02d:%02d", page.reminderTime.hour, page.reminderTime.minute) }
            ) { [weak self] in self?.chooseReminderTime() }
        )
        group(
            column, "settings_home",
            chips(
                RowIcons.bars, "settings_chart_shows",
                names: Self.metrics.map { strings($0.name) },
                chosen: { s in Self.metrics.firstIndex { $0.metric == s.weeklyMetric } },
                relooks: false
            ) { s, i in
                var next = s
                next.weeklyMetric = Self.metrics[i].metric
                return next
            }
        )
        group(
            column, "settings_passages",
            opens(
                RowIcons.book, "settings_translation_default",
                value: { [strings] page in
                    page.settings.defaultTranslationId.flatMap { ShippedTranslations.of($0)?.name }
                        ?? strings("settings_translation_automatic")
                }
            ) { [weak self] in self?.openTranslation() },
            opens(
                RowIcons.tag, "settings_swipe_tag",
                value: { [strings] page in page.swipeTag?.name ?? strings("settings_swipe_tag_none") }
            ) { [weak self] in self?.chooseSwipeTag() }
        )
        group(
            column, "settings_look",
            opens(
                RowIcons.globe, "settings_language",
                subtitle: { [strings] page in page.settings.language == nil ? strings("settings_language_phone") : nil },
                value: { [strings] _ in strings("settings_language_current") }
            ) { [weak self] in self?.chooseLanguage() },
            chips(
                RowIcons.moon, "settings_theme",
                names: Self.appearances.map { strings($0.name) },
                chosen: { s in Self.appearances.firstIndex { $0.appearance == s.appearance } },
                relooks: true
            ) { s, i in
                var next = s
                next.appearance = Self.appearances[i].appearance
                return next
            }
        )
        var saveRow: ListRow?
        let save = opens(RowIcons.download, "settings_backup_save", subtitle: { [strings] _ in strings("settings_backup_save_line") }) {
            [weak self] in
            guard let saveRow else { return }
            self?.saveBackupCopy(anchor: saveRow)
        }
        saveRow = save
        group(
            column, "settings_backup",
            save,
            opens(RowIcons.upload, "settings_restore", subtitle: { [strings] _ in strings("settings_restore_line") }) { [weak self] in
                self?.pickRestoreFile()
            }
        )
        group(
            column, "settings_about",
            opens(BugIcon.of(accent), "settings_feedback", subtitle: { [strings] _ in strings("settings_feedback_line") }) { [weak self] in
                self?.report()
            },
            plain(RowIcons.info, "app_name", subtitle: AppVersion.line(strings)),
            opens(RowIcons.shield, "settings_privacy") { [strings] in openWebLink(LegalLinks.privacy(strings)) },
            opens(RowIcons.doc, "settings_terms") { openWebLink(LegalLinks.terms) },
            opens(RowIcons.book, "settings_esv") { [weak self] in self?.showEsvNotice() },
            toggle(
                RowIcons.code, "settings_developer_mode", isOn: { $0.developerMode },
                onTurnOn: { [weak self] in self?.askDeveloperPassword() }
            ) { s, on in
                var next = s
                next.developerMode = on
                return next
            }
        )
        for fold in accountFolds { column.setCustomSpacing(0, after: fold) }
        developerGroup(column)
        allParts = column.arrangedSubviews
    }

    /// The developer rows, shown only while developer mode is on.
    private func developerGroup(_ column: UIStackView) {
        let theme = theme()
        let box = UIStackView()
        box.axis = .vertical
        RowGroup.add(
            to: box, theme: theme, heading: strings("settings_developer"),
            rows: [
                opens(RowIcons.doc, "settings_log") { [weak self] in self?.openLog() },
                resetRow("settings_remove_passages", line: { _ in "settings_remove_passages_line" }, .passages),
                // The account would bring the history back with the next sync.
                resetRow(
                    "settings_remove_history",
                    line: { [weak self] page in
                        self?.syncing(page) == true ? "settings_remove_history_syncing" : "settings_remove_history_line"
                    },
                    .history,
                    enabled: { [weak self] page in self?.syncing(page) != true }
                ),
                resetRow(
                    "settings_reset_all", line: { $0.account == nil ? "settings_reset_all_line" : "settings_reset_all_line_account" }, .all),
            ]
        )
        RowGroup.add(
            to: box, theme: theme, heading: strings("settings_try"),
            rows: tries.map { action in
                RowGroup.row(
                    theme: theme, clock: clock, icon: RowIcons.of(RowIcons.code, theme.palette.accent), title: action.label,
                    onPress: action.run)
            }
                + [
                    opens(RowIcons.code, "settings_try_season", value: { _ in SeasonDay.tried?.description }) { [weak self] in
                        self?.trySeason()
                    },
                    RowGroup.row(
                        theme: theme, clock: clock, icon: RowIcons.of(RowIcons.bell, theme.palette.accent),
                        title: strings("settings_try_reminder")
                    ) { [weak self] in self?.tryReminder() },
                    RowGroup.row(
                        theme: theme, clock: clock, icon: RowIcons.of(RowIcons.code, theme.palette.accent),
                        title: strings("settings_try_sync")
                    ) { [weak self] in self?.trySync() },
                ]
        )
        // The room over the rows folds with them.
        let fold = Fold(clock: clock, content: box, above: Metrics.spaceXXL, open: page?.settings.developerMode == true)
        column.addArrangedSubview(fold)
        shows.append { [weak fold] page in fold?.show(page.settings.developerMode) }
    }

    /// A group: its heading and a card of `rows` with a hairline between them.
    private func group(_ column: UIStackView, _ heading: String, _ rows: UIView...) {
        RowGroup.add(to: column, theme: theme(), heading: strings(heading), rows: rows)
    }

    /// A row with the line icon `icon` at its start, titled by the string `title`; a tap runs `onPress`.
    private func iconRow(_ icon: Artwork, _ title: String, onPress: @escaping () -> Void) -> ListRow {
        RowGroup.row(theme: theme(), clock: clock, icon: icon, title: strings(title), onPress: onPress)
    }

    /// A row that only says something.
    private func plain(_ icon: String, _ title: String, subtitle: String) -> UIView {
        let row = iconRow(RowIcons.of(icon, theme().palette.accent), title) {}
        row.subtitle = subtitle
        row.isUserInteractionEnabled = false
        row.accessibilityTraits = .staticText
        return row
    }

    /// A row with a switch for the setting `isOn` reads and `set` sets. A tap anywhere on the row
    /// switches it; `onTurnOn`, when given, runs in place of turning it on.
    private func toggle(
        _ icon: String,
        _ title: String,
        isOn: @escaping (Settings) -> Bool,
        line: String? = nil,
        onTurnOn: (() -> Void)? = nil,
        set: @escaping @Sendable (Settings, Bool) -> Settings
    ) -> UIView {
        switchRow(icon, title, line: line, isOn: { isOn($0.settings) }) { [weak self] next in
            if next, let onTurnOn { return onTurnOn() }
            self?.change(Pending(change: { set($0, next) }, relooks: false))
        }
    }

    /// A row with a switch that shows what `isOn` reads; a tap anywhere on the row hands `turn` what it turns to.
    private func switchRow(
        _ icon: String,
        _ title: String,
        line: String?,
        isOn: @escaping (SettingsPage) -> Bool,
        turn: @escaping (Bool) -> Void
    ) -> UIView {
        let theme = theme()
        let toggle = Toggle(theme: theme, clock: clock, on: page.map(isOn) ?? false)
        let row = iconRow(RowIcons.of(icon, theme.palette.accent), title) { [weak self] in
            guard let page = self?.page else { return }
            turn(!isOn(page))
        }
        row.setTrailing(toggle)
        if let line { row.subtitle = strings(line) }
        let mark = { [weak row] (on: Bool) in
            // The row is the touch target, so it tells VoiceOver whether its switch is on.
            row?.accessibilityTraits = on ? [.button, .selected] : .button
        }
        mark(toggle.isOn)
        shows.append { [weak toggle] page in
            let on = isOn(page)
            toggle?.isOn = on
            mark(on)
        }
        return row
    }

    /// A row with the chips `names` under it, the one `chosen` gives filled; a tap on a chip
    /// stores what `set` makes of it. `spoken` names the chips for VoiceOver when they show
    /// something else, and `styles` gives each chip's text style.
    private func chips(
        _ icon: String,
        _ title: String,
        names: [String],
        chosen: @escaping (Settings) -> Int?,
        relooks: Bool,
        spoken: [String]? = nil,
        styles: [TextStyle]? = nil,
        set: @escaping @Sendable (Settings, Int) -> Settings
    ) -> UIView {
        let theme = theme()
        let edge = CGFloat(Metrics.screenEdge)
        let heading = iconRow(RowIcons.of(icon, theme.palette.accent), title) {}
        heading.isUserInteractionEnabled = false
        heading.accessibilityTraits = .header
        let line = UIStackView()
        line.axis = .horizontal
        line.distribution = .fillEqually
        line.spacing = CGFloat(Metrics.spaceS)
        let chips = names.enumerated().map { i, name in
            let chip = Chip(theme: theme, clock: clock, title: name, style: styles?[i] ?? .bodyStrong, restColor: theme.palette.background)
            {
                [weak self] in
                guard let self, let settings = self.page?.settings, chosen(settings) != i else { return }
                self.change(Pending(change: { set($0, i) }, relooks: relooks))
            }
            if let spoken { chip.accessibilityLabel = spoken[i] }
            line.addArrangedSubview(chip)
            return chip
        }
        let box = UIStackView(arrangedSubviews: [heading, Inset.frame(line, leading: edge, trailing: edge)])
        box.axis = .vertical
        box.isLayoutMarginsRelativeArrangement = true
        box.directionalLayoutMargins = NSDirectionalEdgeInsets(top: 0, leading: 0, bottom: CGFloat(Metrics.spaceL), trailing: 0)
        let select = { (page: SettingsPage) in
            let index = chosen(page.settings)
            for (i, chip) in chips.enumerated() { chip.isSelected = i == index }
        }
        if let page { select(page) }
        shows.append(select)
        return box
    }

    /// A row that opens a choice, with the `value` chosen and a chevron at its end.
    private func opens(
        _ icon: String,
        _ title: String,
        subtitle: @escaping (SettingsPage) -> String? = { _ in nil },
        enabled: @escaping (SettingsPage) -> Bool = { _ in true },
        value: @escaping (SettingsPage) -> String? = { _ in nil },
        open: @escaping () -> Void
    ) -> ListRow {
        opens(RowIcons.of(icon, theme().palette.accent), title, subtitle: subtitle, enabled: enabled, value: value, open: open)
    }

    private func opens(
        _ icon: Artwork,
        _ title: String,
        subtitle: @escaping (SettingsPage) -> String? = { _ in nil },
        enabled: @escaping (SettingsPage) -> Bool = { _ in true },
        value: @escaping (SettingsPage) -> String? = { _ in nil },
        open: @escaping () -> Void
    ) -> ListRow {
        let theme = theme()
        let valueLabel = Label(theme: theme, style: .body, color: theme.palette.textSecond)
        // The value keeps its own width, whole; the title takes the rest of the row.
        valueLabel.setContentHuggingPriority(.required, for: .horizontal)
        valueLabel.setContentCompressionResistancePriority(.required, for: .horizontal)
        let chevron = ArtworkView(ChevronIcon.of(theme.palette.textSecond, forward: true), theme: theme, height: Self.chevron)
        chevron.isAccessibilityElement = false
        NSLayoutConstraint.activate([chevron.widthAnchor.constraint(equalToConstant: CGFloat(Self.chevron))])
        let end = UIStackView(arrangedSubviews: [valueLabel, chevron])
        end.axis = .horizontal
        end.alignment = .center
        let row = iconRow(icon, title) { [weak self] in
            guard let page = self?.page, enabled(page) else { return }
            open()
        }
        row.setTrailing(end)
        let fill = { [weak row, weak valueLabel] (page: SettingsPage) in
            guard let row, let valueLabel else { return }
            row.subtitle = subtitle(page)
            let text = value(page)
            valueLabel.show(text ?? "")
            valueLabel.isHidden = text == nil
            row.accessibilityValue = text
            row.isEnabled = enabled(page)
        }
        if let page { fill(page) }
        shows.append(fill)
        return row
    }

    /// A developer row that removes `what` once asked, while `enabled`.
    private func resetRow(
        _ title: String,
        line: @escaping (SettingsPage) -> String,
        _ what: PhoneReset,
        enabled: @escaping (SettingsPage) -> Bool = { _ in true }
    ) -> UIView {
        opens(RowIcons.code, title, subtitle: { [strings] page in strings(line(page)) }, enabled: enabled) { [weak self] in
            self?.confirmReset(what)
        }
    }

    /// Whether the phone syncs with the account signed in on `page`.
    private func syncing(_ page: SettingsPage) -> Bool { page.account != nil && sync.state.agreed }

    /// The sync row in a group of its own under the account, shown while signed in.
    private func syncGroup(_ column: UIStackView) {
        let box = UIStackView()
        box.axis = .vertical
        let row = opens(
            RowIcons.sync, "settings_sync", subtitle: { [weak self] _ in self.map { SyncText.line($0.strings, $0.sync.state) } }
        ) { [weak self] in
            guard let self else { return }
            if sync.state.agreed { openSync() } else { openSyncQuestion() }
        }
        RowGroup.add(to: box, theme: theme(), heading: strings("settings_account"), rows: [row])
        if let before = column.arrangedSubviews.last { column.setCustomSpacing(CGFloat(Metrics.spaceXXL), after: before) }
        // The room under the row folds with it.
        let fold = Fold(clock: clock, content: box, below: Metrics.spaceXXL, open: page?.account != nil)
        column.addArrangedSubview(fold)
        shows.append { [weak fold] page in fold?.show(page.account != nil) }
        accountFolds.append(fold)
    }

    /// The switch of anonymous statistics, in a card of its own under the sync row. It goes while the
    /// phone syncs, as nothing is sent then.
    private func statisticsCard(_ column: UIStackView) {
        let card = UIStackView()
        card.axis = .vertical
        RowGroup.asCard(card, theme: theme())
        card.addArrangedSubview(
            switchRow(RowIcons.bars, "settings_statistics", line: "settings_statistics_line", isOn: { $0.statistics }) { [weak self] on in
                self?.switchStatistics(on)
            })
        // The room under the card folds with it.
        let fold = Fold(clock: clock, content: card, below: Metrics.spaceXXL, open: page.map(syncing) == false)
        column.addArrangedSubview(fold)
        shows.append { [weak self, weak fold] page in fold?.show(self?.syncing(page) == false) }
        accountFolds.append(fold)
    }

    /// Shows the statistics switched at once and stores it; the page is read again when that fails.
    private func switchStatistics(_ on: Bool) {
        guard var next = page else { return }
        next.statistics = on
        showPage(next)
        turnStatistics(on) { [weak self] stored in
            if !stored { self?.readPage() }
        }
    }

    // MARK: The choices

    /// Asks once before `what` is removed: none of it can be undone. Reset all names the account
    /// when one is signed in, as it is deleted from the server too. A failure says so, and nothing
    /// changed; a success builds the app again through `reset`'s caller.
    private func confirmReset(_ what: PhoneReset) {
        guard let root else { return }
        let signedIn = page?.account != nil
        let (title, text, confirm) =
            switch what {
            case .passages: ("settings_remove_passages_title", "settings_remove_passages_text", "settings_remove_confirm")
            case .history:
                (
                    "settings_remove_history_title", signedIn ? "settings_remove_history_text_account" : "settings_remove_history_text",
                    "settings_remove_confirm"
                )
            case .all:
                (
                    "settings_reset_all_title", signedIn ? "settings_reset_all_text_account" : "settings_reset_all_text",
                    "settings_reset_confirm"
                )
            }
        ConfirmDialog(
            theme: theme(), clock: clock, strings: strings,
            title: strings(title), text: strings(text), confirm: strings(confirm), kind: .danger
        ) { [weak self] in
            self?.reset(what) { done in
                guard !done, let self else { return }
                self.toast(self.strings(what == .all && signedIn ? "settings_reset_failed" : "settings_remove_failed"))
            }
        }.show(in: root)
    }

    /// The ESV's notice, in its owner's words.
    private func showEsvNotice() {
        guard let root else { return }
        NoteDialog(
            theme: theme(), clock: clock, strings: strings, title: strings("settings_esv"), text: strings("esv_notice")
        ).show(in: root)
    }

    /// Asks the number puzzle before developer mode turns on. A right answer turns it on; a wrong
    /// one says so and leaves it off.
    private func askDeveloperPassword() {
        guard let root else { return }
        var random = SystemRandomNumberGenerator()
        let number = DeveloperPassword.newNumber(&random)
        DeveloperPasswordDialog(theme: theme(), clock: clock, strings: strings, number: number) { [weak self] right in
            guard let self else { return }
            if right {
                self.change(
                    Pending(
                        change: { s in
                            var next = s
                            next.developerMode = true
                            return next
                        }, relooks: false))
            } else {
                self.toast(self.strings("settings_developer_wrong"))
            }
        }.show(in: root)
    }

    /// Opens the picker for the time reminders come at when it is set by hand; it shows 24-hour
    /// time, as the row does.
    private func chooseReminderTime() {
        guard let shown = page, let root else { return }
        let at = shown.settings.reminderTime
        ReminderTimeDialog(theme: theme(), clock: clock, strings: strings, at: at) { [weak self] time in
            guard time != at else { return }
            self?.change(
                Pending(
                    change: { s in
                        var next = s
                        next.reminderTime = time
                        return next
                    }, relooks: false))
        }.show(in: root)
    }

    /// Asks a day and builds the app again in the look of its season.
    private func trySeason() {
        guard let root else { return }
        SeasonDayDialog(
            theme: theme(), clock: clock, strings: strings,
            onWrong: { [weak self] in
                guard let self else { return }
                self.toast(self.strings("settings_try_season_wrong"))
            },
            onDay: { [weak self] day in
                SeasonDay.tried = day
                self?.relook()
            }
        ).show(in: root)
    }

    /// Shows a reminder notification now, or says that notifications are off for the app.
    private func tryReminder() {
        Reminders.tryNow(strings: strings) { [weak self] in
            guard let self else { return }
            self.toast(self.strings("settings_try_reminder_off"))
        }
    }

    /// Syncs with the account now, agreed or not, and says how it ended.
    private func trySync() {
        sync.now { [weak self] outcome in
            MainActor.assumeIsolated { self?.syncTried(outcome) }
        }
    }

    private func syncTried(_ outcome: AccountResult<Bool>) {
        switch outcome {
        case .done(let wrote): toast(strings(wrote ? "settings_try_sync_wrote" : "settings_try_sync_done"))
        case .refused(let status, let message): toast(strings.format("settings_try_sync_stopped", "\(status) \(message)"))
        case .unavailable(let reason): toast(strings.format("settings_try_sync_stopped", reason))
        }
    }

    /// Shows `id` as the translation new passages start in, once its page stored it.
    func translationChosen(_ id: String?) {
        guard var next = page else { return }
        next.settings.defaultTranslationId = id
        showPage(next)
    }

    /// The tags a swipe can put, none, and a new tag typed by hand, which becomes the swipe tag.
    func chooseSwipeTag() {
        guard page != nil else { return }
        // Read again first: the tags may have changed on another screen since the page was built,
        // and a tag no passage carries any longer must not be offered.
        loadSettings { [weak self] loaded in
            guard let self, case .success(let next) = loaded else { return }
            self.showPage(next)
            self.askSwipeTag(next)
        }
    }

    /// The dialog of `chooseSwipeTag`, offering what `shown` holds.
    private func askSwipeTag(_ shown: SettingsPage) {
        guard let root, root.window != nil else { return }
        let options = [strings("settings_swipe_tag_none")] + shown.swipeTags.map(\.name) + [strings("passage_editor_new_tag")]
        let chosen = shown.swipeTag.map { tag in (shown.swipeTags.firstIndex(of: tag) ?? -1) + 1 } ?? 0
        ChoiceDialog(theme: theme(), clock: clock, title: strings("settings_swipe_tag"), options: options, chosen: chosen) {
            [weak self] i in
            guard let self else { return }
            if i == options.count - 1 {
                NewTagDialog(theme: self.theme(), clock: self.clock, strings: self.strings) { [weak self] name in self?.storeSwipeTag(name)
                }
                .show(in: root)
                return
            }
            let id = i == 0 ? nil : shown.swipeTags[i - 1].id
            guard id != shown.swipeTag?.id else { return }
            self.change(
                Pending(
                    change: { s in
                        var next = s
                        next.swipeTagId = id
                        return next
                    }, relooks: false))
        }.show(in: root)
    }

    /// Stores a new swipe tag named `name`, then shows the page again with it.
    private func storeSwipeTag(_ name: String) {
        addSwipeTag(name) { [weak self] in
            self?.loadSettings { [weak self] loaded in
                if case .success(let next) = loaded { self?.showPage(next) }
            }
        }
    }

    /// How far levels rise by themselves, the same choice the finish screen asks for after the first rise.
    func chooseLevelTarget() {
        guard let shown = page, let root else { return }
        let options = LevelTarget.allCases.map { LevelTargetText.choice(strings, $0) }
        let chosen = LevelTarget.allCases.firstIndex(of: shown.settings.levelTarget ?? .unchosen) ?? 0
        ChoiceDialog(theme: theme(), clock: clock, title: strings("level_target_title"), options: options, chosen: chosen) {
            [weak self] i in
            self?.change(
                Pending(
                    change: { s in
                        var next = s
                        next.levelTarget = LevelTarget.allCases[i]
                        return next
                    }, relooks: false))
        }.show(in: root)
    }

    /// The phone's language, and each of the two the app speaks, in its own name.
    func chooseLanguage() {
        guard let shown = page, let root else { return }
        let options = [strings("settings_language_phone")] + Self.languages.map { strings($0.name) }
        let chosen = shown.settings.language.map { language in (Self.languages.firstIndex { $0.language == language } ?? -1) + 1 } ?? 0
        ChoiceDialog(theme: theme(), clock: clock, title: strings("settings_language"), options: options, chosen: chosen) { [weak self] i in
            let language = i == 0 ? nil : Self.languages[i - 1].language
            guard language != shown.settings.language else { return }
            self?.change(
                Pending(
                    change: { s in
                        var next = s
                        next.language = language
                        return next
                    }, relooks: true))
        }.show(in: root)
    }

    // MARK: Backup

    /// Makes the backup file and opens the share sheet with it, pointing at `anchor`. A failure
    /// says so; nothing is shared without the person's choice.
    private func saveBackupCopy(anchor: UIView) {
        saveBackup { [weak self] made in
            guard let self else { return }
            switch made {
            case .success(let file):
                guard let presenter = self.presenter() else { return }
                BackupShare.open(file, from: presenter, anchor: anchor)
            case .failure:
                self.toast(self.strings("settings_backup_failed"))
            }
        }
    }

    /// Opens the file picker; a file chosen is asked about before anything is replaced.
    private func pickRestoreFile() {
        guard let presenter = presenter() else { return }
        let picker = BackupPicker()
        self.picker = picker
        picker.pick(from: presenter) { [weak self] file in
            self?.picker = nil
            if let file { self?.confirmRestore(file) }
        }
    }

    /// Asks before the state is replaced by the backup in `file`: the replace cannot be undone.
    private func confirmRestore(_ file: URL) {
        guard let root else { return }
        ConfirmDialog(
            theme: theme(), clock: clock, strings: strings,
            title: strings("settings_restore_title"), text: strings("settings_restore_text"),
            confirm: strings("settings_restore_confirm"), kind: .danger
        ) { [weak self] in self?.restoreNow(file) }.show(in: root)
    }

    /// Restores the backup in `file`. On success the app is built again, so every screen shows the
    /// restored state; a failure says so, and the state stays as it was.
    private func restoreNow(_ file: URL) {
        restoreBackup(file) { [weak self] restored in
            guard let self else { return }
            switch restored {
            case .success: self.relook()
            case .failure: self.toast(self.strings("settings_restore_failed"))
            }
        }
    }

    // MARK: Storing

    /// Shows `next` in every control.
    private func showPage(_ next: SettingsPage) {
        page = next
        for show in shows { show(next) }
    }

    /// Shows `pending` at once and stores it after the changes before it.
    private func change(_ pending: Pending) {
        guard let shown = page else { return }
        var next = shown
        next.settings = pending.change(shown.settings)
        showPage(next)
        waiting.append(pending)
        store()
    }

    /// Stores the waiting changes one at a time; one that changes the look builds the app again once stored.
    private func store() {
        guard !storing, !waiting.isEmpty else { return }
        let next = waiting.removeFirst()
        storing = true
        changeSettings(next.change) { [weak self] stored in
            guard let self else { return }
            self.storing = false
            if case .success = stored {
                if next.relooks { self.relookDue = true }
                // A reminder setting may have moved the reminders.
                self.armReminders()
            }
            if !self.waiting.isEmpty {
                self.store()
            } else if self.relookDue {
                self.relookDue = false
                self.relook()
            }
        }
    }

    /// The view controller a system sheet opens over: the one on top of the window.
    private func presenter() -> UIViewController? {
        guard var presenter = root?.window?.rootViewController else { return nil }
        while let shown = presenter.presentedViewController { presenter = shown }
        return presenter
    }

    /// What stands under the title: the signed-in account, which opens its screen, or a way to sign
    /// in. It changes with the page's account, `first` shown until then.
    private func accountBlock(_ column: UIStackView, _ first: AccountSummary?) {
        let holder = UIStackView()
        holder.axis = .horizontal
        var shown = first
        let fill = { [weak self, weak holder] in
            guard let self, let holder else { return }
            holder.arrangedSubviews.forEach { $0.removeFromSuperview() }
            if let account = shown {
                holder.addArrangedSubview(
                    AccountHero(theme: theme(), clock: clock, strings: strings, account: account, email: account.hiddenEmail) {
                        [weak self] in self?.openUser()
                    })
            } else {
                holder.addArrangedSubview(
                    Chip(theme: theme(), clock: clock, title: strings("settings_account_login")) { [weak self] in self?.openSignIn() })
                holder.addArrangedSubview(UIView())
            }
        }
        fill()
        shows.append { page in
            guard page.account != shown else { return }
            shown = page.account
            fill()
        }
        if let above = column.arrangedSubviews.last { column.setCustomSpacing(CGFloat(Metrics.spaceM), after: above) }
        column.addArrangedSubview(holder)
    }

    /// Shows `text` over the window, so it stays when the app is built again.
    private func toast(_ text: String) {
        guard let root else { return }
        Toast.show(text, in: root.window ?? root, theme: theme(), clock: clock)
    }

    /// `size`'s own text size, for a chip shown at the person's size `shownAt`, which scales every style.
    private static func sizeStyle(_ size: ScriptureSize, shownAt: ScriptureSize) -> TextStyle {
        TextStyle(font: .sansMedium, size: size.size * ScriptureSize.medium.size / shownAt.size)
    }

    private static let chevron: Float = 20

    nonisolated private static let metrics: [(metric: WeeklyMetric, name: String)] = [
        (.verses, "settings_chart_verses"),
        (.minutes, "settings_chart_minutes"),
        (.sessions, "settings_chart_sessions"),
    ]

    /// The three "A" chips, each with its size name for VoiceOver.
    nonisolated private static let sizes: [(size: ScriptureSize, name: String)] = [
        (.small, "settings_scripture_size_small"),
        (.medium, "settings_scripture_size_medium"),
        (.large, "settings_scripture_size_large"),
    ]

    nonisolated private static let appearances: [(appearance: Appearance, name: String)] = [
        (.system, "settings_theme_system"),
        (.light, "settings_theme_light"),
        (.dark, "settings_theme_dark"),
    ]

    /// Each language in its own name, so a person who cannot read the other one still finds theirs.
    nonisolated private static let languages: [(language: AppLanguage, name: String)] = [
        (.english, "settings_language_english"),
        (.ukrainian, "settings_language_ukrainian"),
    ]
}
