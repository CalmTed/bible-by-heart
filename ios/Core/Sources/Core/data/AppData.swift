import Foundation

/// Every disk and network call a screen asks for: each runs on a worker and calls back on the
/// main thread. Built by the app with the interface language and the built-in tag's name in it;
/// the workers, the open database and the API client are one per process. The calls of each feature are added with that
/// feature.
public final class AppData: Sendable {
    /// The language the interface is in, which lists and names follow.
    public let interfaceLanguage: BookNameLanguage

    /// The built-in tag's name in the interface's language, as `TagNames` shows it.
    private let selectedTagName: String

    /// The app's version and the phone system's, which a report carries.
    private let appVersion: String
    private let systemVersion: String

    private let storage: Storage

    /// The workers of the calls that only reach the network.
    private let executor: TaskExecutor
    private let api: ApiClient
    private let reports: ReportQueue

    /// The app's caches folder, where the backup file is made and a picked file copied.
    private let caches: URL

    /// Where the old app may have left its data (see `OldAppStorage.folders`).
    private let oldFolders: [URL]

    /// The server this build talks to, the key that seals the account's tokens, and where the old
    /// app kept its sign-in.
    private let server: ApiHost.Server
    private let vault: any SessionStore.Vault
    private let oldSession: any OldAppSession.Keychain
    private let accounts: AccountFlows

    /// Tells the screens that show the account each time it changes. One per process, since a call
    /// outlives the app data that made it when the app is built again in another language.
    public let accountNews = AppData.sharedNews
    private static let sharedNews = AccountNews()

    /// The sync of the process; see `sync`.
    private static let syncHolder = SyncHolder()

    public init(
        interfaceLanguage: BookNameLanguage,
        selectedTagName: String,
        appVersion: String,
        systemVersion: String,
        storage: Storage,
        executor: TaskExecutor,
        api: ApiClient,
        caches: URL,
        oldFolders: [URL],
        server: ApiHost.Server,
        vault: any SessionStore.Vault,
        oldSession: any OldAppSession.Keychain
    ) {
        self.interfaceLanguage = interfaceLanguage
        self.selectedTagName = selectedTagName
        self.appVersion = appVersion
        self.systemVersion = systemVersion
        self.storage = storage
        self.executor = executor
        self.api = api
        reports = ReportQueue(send: ReportSender(api: api).send)
        self.caches = caches
        self.oldFolders = oldFolders
        self.server = server
        self.vault = vault
        self.oldSession = oldSession
        accounts = AccountFlows(api: api, executor: executor, storage: storage, vault: vault, server: server, news: accountNews)
    }

    /// Reads the settings stored in `storage`, then calls `onRead` on the main thread: before
    /// the first frame, while the interface language that builds the app's data is not known yet.
    @discardableResult
    public static func readSettings(
        _ storage: Storage,
        _ onRead: @escaping @Sendable (Result<Settings, any Error>) -> Void
    ) -> TaskExecutor.Task {
        storage.runFor(Storage.settingsTag, { try $0.settings.read() }, onResult: onRead)
    }

    /// Finds where a fresh start opens (see `StartRoute`), moving the old app's data, and reads
    /// the settings after it, since the move can bring the old app's; calls `onFound` on the
    /// main thread.
    @discardableResult
    public func findStart(
        _ onFound: @escaping @Sendable (Result<(route: StartRoute.Route, settings: Settings), any Error>) -> Void
    ) -> TaskExecutor.Task {
        let start = startRoute
        return storage.run({ parts in (route: try start(parts), settings: try parts.settings.read()) }, onResult: onFound)
    }

    /// Moves the old app's data, then hands `onFound` what it found, on the main thread.
    @discardableResult
    public func findRoute(_ onFound: @escaping @Sendable (Result<StartRoute.Route, any Error>) -> Void) -> TaskExecutor.Task {
        storage.run(startRoute, onResult: onFound)
    }

    /// Where the app opens, on a worker: the old app's data is moved, its sign-in too
    /// (`OldAppSession`), and «Selected» is made on the first start. A sign-in that cannot be
    /// moved is kept in the log and never stops the start.
    private var startRoute: @Sendable (Storage.Parts) throws -> StartRoute.Route {
        let oldFolders = oldFolders
        let selectedTagName = selectedTagName
        let now = Storage.systemClock()
        let storage = storage
        let oldSession = oldSession
        let vault = vault
        let server = server
        return { parts in
            let route = try StartRoute.find(parts, oldFolders: oldFolders, now: now)
            do {
                try OldAppSession.move(from: oldSession, into: SessionStore(parts.device, vault: vault, server: server), server: server)
            } catch {
                storage.logError(Storage.oldAppTag, error)
            }
            try SelectedTag.ensure(parts, name: selectedTagName, now: now)
            return route
        }
    }

    /// Remembers that the person went on from the note about the old app's daily copy, so a later
    /// start does not show it again. A failed write only means the note comes back once more.
    public func copyNoteSeen() {
        let now = Storage.systemClock()
        storage.run({ try $0.device.setCopyNoteSeenAt(now) }) { _ in }
    }

    /// Saves the passages chosen in onboarding in `translationId` and those added there by hand
    /// (see `OnboardingStart.saveAll`), then calls `onSaved` on the main thread.
    public func savePassages(
        _ translationId: String,
        _ chosen: [ChosenPassage],
        _ added: [AddedPassage],
        onSaved: @escaping @Sendable (Result<Void, any Error>) -> Void
    ) {
        let now = Storage.systemClock()
        let selectedTagName = selectedTagName
        storage.runFor(
            Storage.passagesTag,
            { parts in
                try OnboardingStart.saveAll(parts, translationId, chosen, added, now: now, selectedName: selectedTagName)
            }, onResult: onSaved)
    }

    /// The suggestions bbh-api serves, handed to `onAnswer` on the main thread (see `SuggestionList`).
    public func serveSuggestions(_ onAnswer: @escaping @Sendable (Result<Suggestions, any Error>) -> Void) {
        let api = api
        executor.run({ try SuggestionList.fetch(api) }, onResult: onAnswer)
    }

    /// The suggestions the app ships in the file `shipped`, handed to `onRead` on the main thread.
    public func shippedSuggestions(_ shipped: URL, onRead: @escaping @Sendable (Result<Suggestions, any Error>) -> Void) {
        executor.run({ try Suggestions.load(shipped) }, onResult: onRead)
    }

    /// The text of each of `passageIds` in `translationId` from bbh-api (see `SuggestionTexts`),
    /// handed to `onFetched` on the main thread.
    public func fetchSuggestionTexts(
        _ translationId: String,
        _ passageIds: [String],
        onFetched: @escaping @Sendable ([String: SuggestionTexts.Fetched]) -> Void
    ) {
        let source = SuggestionTexts(api: api)
        executor.run({ source.fetch(translationId, passageIds) }) { result in
            onFetched((try? result.get()) ?? [:])
        }
    }

    /// The text of `address` in `translationId`: kept on the device as `PassageTextCache` allows
    /// and taken from there when kept, else fetched from bbh-api; handed to `onAnswer` on the
    /// main thread.
    public func fetchText(
        _ translationId: String,
        _ address: Address,
        onAnswer: @escaping @Sendable (TranslationText.Answer) -> Void
    ) {
        let source = TranslationText(api: api)
        storage.runFor(
            Storage.translationsTag,
            { parts in
                let cache = PassageTextCache(parts)
                return try source.text(translationId, address, cached: cache.get, keep: cache.keep)
            }
        ) { result in
            switch result {
            case .success(let answer): onAnswer(answer)
            case .failure(let error): onAnswer(.unavailable(String(describing: error)))
            }
        }
    }

    /// Reads the live tags (`LiveTags`), then calls `onLoaded` on the main thread.
    public func loadTags(_ onLoaded: @escaping @Sendable (Result<[Tag], any Error>) -> Void) {
        let selectedTagName = selectedTagName
        storage.runFor(Storage.passagesTag, { try LiveTags.of($0, selectedName: selectedTagName) }, onResult: onLoaded)
    }

    /// Reads the saved passages as the passage list shows them (see `PassageList.load`), then
    /// calls `onLoaded` on the main thread.
    public func loadPassages(_ onLoaded: @escaping @Sendable (Result<SavedPassages, any Error>) -> Void) {
        let interfaceLanguage = interfaceLanguage
        let selectedTagName = selectedTagName
        storage.runFor(
            Storage.passagesTag,
            {
                try PassageList.load($0, interfaceLanguage: interfaceLanguage, selectedName: selectedTagName, zone: .current)
            }, onResult: onLoaded)
    }

    /// Stores `order` as the passage list's order, then calls `onStored` on the main thread; a
    /// failed write is only kept in the log.
    public func chooseOrder(_ order: PassageOrder, onStored: @escaping @Sendable () -> Void) {
        storage.runFor(Storage.passagesTag, { try PassageList.chooseOrder($0, order) }) { _ in onStored() }
    }

    /// Stores `filter` as what the passage list hides, then calls `onStored` on the main thread;
    /// a failed write is only kept in the log.
    public func chooseFilter(_ filter: PassageFilter, onStored: @escaping @Sendable () -> Void) {
        storage.runFor(Storage.passagesTag, { try PassageList.chooseFilter($0, filter) }) { _ in onStored() }
    }

    /// Stores whether the card of the passage `id` shows its whole text, then calls `onStored` on
    /// the main thread; a failed write is only kept in the log.
    public func showWholeText(_ id: String, _ whole: Bool, onStored: @escaping @Sendable () -> Void) {
        storage.runFor(Storage.passagesTag, { try PassageList.showWholeText($0, id, whole) }) { _ in onStored() }
    }

    /// Stores a swipe's `change` to the passage `id`, then calls `onStored` on the main thread; a
    /// failed write is only kept in the log.
    public func changePassage(_ id: String, _ change: PassageChange, onStored: @escaping @Sendable () -> Void) {
        let storage = storage
        storage.runFor(Storage.passagesTag, { try PassageList.change($0, id, change) }) { stored in
            if case .success = stored { storage.logEvent(Storage.passagesTag, "passage changed") }
            onStored()
        }
    }

    /// Reads the saved passage `id`, nil when it is not there, then calls `onLoaded` on the main thread.
    public func loadPassage(_ id: String, onLoaded: @escaping @Sendable (Result<Passage?, any Error>) -> Void) {
        storage.runFor(Storage.passagesTag, { try $0.passages.get(id).map(LevelRise.of(try $0.settings.read()).shown) }, onResult: onLoaded)
    }

    /// Saves a passage made in the passage editor, with the tags `tags` (see
    /// `OnboardingStart.saveAdded`), then calls `onSaved` on the main thread.
    public func saveNewPassage(
        _ translationId: String,
        _ chosen: ChosenPassage,
        _ tags: TagChoice,
        onSaved: @escaping @Sendable (Result<Void, any Error>) -> Void
    ) {
        let now = Storage.systemClock()
        let selectedTagName = selectedTagName
        let storage = storage
        storage.runFor(
            Storage.passagesTag,
            { parts in
                try OnboardingStart.saveAdded(parts, AddedPassage(translationId, chosen, tags), now: now, selectedName: selectedTagName)
            }
        ) { saved in
            if case .success = saved { storage.logEvent(Storage.passagesTag, "passage added") }
            onSaved(saved)
        }
    }

    /// Reads what the saved passage `id`'s history tells, nil when it is gone, then calls
    /// `onLoaded` on the main thread.
    public func loadPassageAbout(_ id: String, onLoaded: @escaping @Sendable (Result<PassageAbout?, any Error>) -> Void) {
        let zone = TimeZone.current
        storage.runFor(Storage.passagesTag, { try PassageAbout.load($0, id, zone: zone) }, onResult: onLoaded)
    }

    /// Saves the passage editor's changes since it `opened` the saved passage `id`, with the tags
    /// `tags`, its new tags made with it, whole or not at all; then calls `onSaved` on the main
    /// thread. What changed meanwhile elsewhere, a sync too, stays. A passage deleted meanwhile stays deleted. It is trained at `level` from then on, when its
    /// history has earned that level, and repeated every `repeatEveryDays` days, or not repeated
    /// when nil. An ESV passage's text is kept on the device as when it is added.
    public func saveChangedPassage(
        _ id: String,
        opened: Passage,
        _ translationId: String,
        _ chosen: ChosenPassage,
        _ tags: TagChoice,
        level: PassageLevel?,
        repeatEveryDays: Int?,
        onSaved: @escaping @Sendable (Result<Void, any Error>) -> Void
    ) {
        let selectedTagName = selectedTagName
        let storage = storage
        storage.runFor(
            Storage.passagesTag,
            { parts in
                try parts.inTransaction {
                    guard let saved = try parts.passages.get(id) else { return false }
                    let text = chosen.text ?? ""
                    let ownText =
                        try translationId == TranslationText.esv && !text.isEmpty
                        && PassageTextCache(parts).keepOwnText(id, chosen.address)
                    let tagIds = try tags.save(parts, selectedName: selectedTagName)
                    try parts.passages.save(
                        try SavedPassageEdit.changed(
                            saved, opened: opened, translationId: translationId, address: chosen.address, text: text, tagIds: tagIds,
                            level: level, repeatEveryDays: repeatEveryDays, ownText: ownText
                        )
                    )
                    return true
                }
            }
        ) { saved in
            if case .success(true) = saved { storage.logEvent(Storage.passagesTag, "passage saved") }
            onSaved(saved.map { _ in })
        }
    }

    /// Stores that the saved passage `id` is trained at `level`, when its history has earned it,
    /// and nothing else; then calls `onSaved` on the main thread. A passage deleted meanwhile
    /// stays deleted.
    public func saveLevel(_ id: String, _ level: PassageLevel, onSaved: @escaping @Sendable (Result<Void, any Error>) -> Void) {
        storage.runFor(
            Storage.passagesTag,
            { parts in
                try parts.inTransaction {
                    guard let saved = try parts.passages.get(id) else { return }
                    try parts.passages.save(SavedPassageEdit.leveled(saved, level))
                }
            }, onResult: onSaved)
    }

    /// Joins the passages `firstId` and `otherId` into a new one (`PassageJoin`), then calls
    /// `onJoined` on the main thread with it, or nil when they can no longer be joined.
    public func joinPassages(_ firstId: String, _ otherId: String, onJoined: @escaping @Sendable (Result<Passage?, any Error>) -> Void) {
        let now = Storage.systemClock()
        let storage = storage
        storage.runFor(Storage.passagesTag, { try PassageJoin.join($0, firstId, otherId, now: now) }) { joined in
            if case .success(.some) = joined { storage.logEvent(Storage.passagesTag, "passages joined") }
            onJoined(joined)
        }
    }

    /// Plans a training session's tests (see `TrainingPlan.load`), of the passages `passageIds`
    /// alone when any are given, or the `saved` one again, then calls `onPlanned` on the main thread.
    public func planTraining(
        _ passageIds: [String],
        _ saved: SavedTraining?,
        onPlanned: @escaping @Sendable (Result<TrainingPlan.Session, any Error>) -> Void
    ) {
        let interfaceLanguage = interfaceLanguage
        let now = Storage.systemClock()
        let zone = TimeZone.current
        storage.runFor(
            Storage.trainingTag,
            { parts in
                try TrainingPlan.load(
                    parts, interfaceLanguage: interfaceLanguage, now: now, zone: zone, passageIds: passageIds, saved: saved)
            }, onResult: onPlanned)
    }

    /// Stores one thing training records (see `TrainingResults.store`), then calls `onStored` on
    /// the main thread; a failed write is only kept in the log. The screens hand results over
    /// through one `TrainingResults.Queue`, so each is stored after those before it.
    public func storeTraining(_ result: TrainingResults, onStored: @escaping @Sendable () -> Void) {
        let storage = storage
        storage.runFor(result.logTag, { try TrainingResults.store($0, result) }) { stored in
            if case .success = stored { storage.logEvent(result.logTag, result.logMessage) }
            onStored()
        }
    }

    /// Reads the summary of the training session `sessionId` (see `FinishSummary.load`), then
    /// calls `onLoaded` on the main thread. The screens ask for it once every result the session
    /// recorded is stored (`TrainingResults.Queue.whenStored`).
    public func loadFinish(_ sessionId: String, onLoaded: @escaping @Sendable (Result<FinishSummary, any Error>) -> Void) {
        sync.ask()
        let interfaceLanguage = interfaceLanguage
        let now = Storage.systemClock()
        let zone = TimeZone.current
        storage.runFor(
            Storage.trainingTag,
            { parts in
                try FinishSummary.load(parts, sessionId, interfaceLanguage, now: now, zone: zone)
            }, onResult: onLoaded)
    }

    /// Reads what the stats screen shows, as of now in the phone's time zone, then calls
    /// `onLoaded` on the main thread.
    public func loadStats(_ onLoaded: @escaping @Sendable (Result<StatsSummary, any Error>) -> Void) {
        let interfaceLanguage = interfaceLanguage
        let now = Storage.systemClock()
        let zone = TimeZone.current
        storage.run({ try StatsSummary.load($0, interfaceLanguage, now: now, zone: zone) }, onResult: onLoaded)
    }

    /// Reads the calendar's days in the phone's time zone, then calls `onLoaded` on the main thread.
    public func loadCalendar(_ onLoaded: @escaping @Sendable (Result<CalendarDays, any Error>) -> Void) {
        let zone = TimeZone.current
        storage.run({ try CalendarDays.load($0, zone: zone) }, onResult: onLoaded)
    }

    /// Reads what the day screen shows of `day`, as of now in the phone's time zone, then calls
    /// `onLoaded` on the main thread.
    public func loadDay(_ day: LocalDate, _ onLoaded: @escaping @Sendable (Result<DaySummary, any Error>) -> Void) {
        let interfaceLanguage = interfaceLanguage
        let now = Storage.systemClock()
        let zone = TimeZone.current
        storage.run({ try DaySummary.load($0, day, interfaceLanguage, now: now, zone: zone) }, onResult: onLoaded)
    }

    /// Reads what home shows, as of now in the phone's time zone, then calls `onLoaded` on the main thread.
    public func loadHome(_ onLoaded: @escaping @Sendable (Result<HomeSummary, any Error>) -> Void) {
        let now = Storage.systemClock()
        let zone = TimeZone.current
        storage.run({ try HomeSummary.load($0, now: now, zone: zone) }, onResult: onLoaded)
    }

    /// Hands `onLoaded` the messages for home the phone keeps, on the main thread, then asks bbh-api
    /// for the current ones and hands those over too once kept. Offline, or with a server that has
    /// none to give, the kept ones stay.
    public func loadHomeMessages(_ onLoaded: @escaping @Sendable (KeptMessages) -> Void) {
        let api = api
        let executor = executor
        let storage = storage
        storage.run({ try HomeMessages.kept($0.device) }) { kept in
            if case .success(let messages) = kept { onLoaded(messages) }
            executor.run({ try HomeMessages.fetch(api) }) { fetched in
                guard case .success(let served) = fetched else { return }
                storage.run({ try HomeMessages.keepServed($0.device, served) }) { result in
                    if case .success(let messages) = result { onLoaded(messages) }
                }
            }
        }
    }

    /// Closes the message for home `id` on this phone for good.
    public func closeHomeMessage(_ id: String) {
        storage.run({ try HomeMessages.close($0.device, id) }) { _ in }
    }

    /// Stores the train mode `id` as the one a session starts with, then calls `onStored` on the
    /// main thread; a failed write is only kept in the log.
    public func chooseTrainMode(_ id: String, onStored: @escaping @Sendable () -> Void) {
        storage.runFor(Storage.trainingTag, { try HomeSummary.chooseTrainMode($0, id) }) { _ in onStored() }
    }

    /// Stores the levels taken on the finish screen for the passages `passageIds`, then calls
    /// `onStored` on the main thread; a failed write is only kept in the log.
    public func takeLevels(_ passageIds: [String], onStored: @escaping @Sendable () -> Void) {
        let storage = storage
        storage.runFor(Storage.trainingTag, { try FinishSummary.takeLevels($0, passageIds) }) { stored in
            if case .success = stored { storage.logEvent(Storage.trainingTag, "levels taken") }
            onStored()
        }
    }

    /// Stores that the request to allow notifications was answered; a failed write is kept in the log.
    public func notificationsAsked() {
        let now = Storage.systemClock()
        storage.run({ try $0.device.setNotificationsAskedAt(now) }) { _ in }
    }

    /// Reads what the settings page shows (`SettingsPage.load`), then calls `onLoaded` on the main thread.
    public func loadSettings(_ onLoaded: @escaping @Sendable (Result<SettingsPage, any Error>) -> Void) {
        let selectedTagName = selectedTagName
        let vault = vault
        let server = server
        let now = Storage.systemClock()
        let zone = TimeZone.current
        storage.runFor(
            Storage.settingsTag,
            { parts in
                var page = try SettingsPage.load(parts, selectedName: selectedTagName, now: now, zone: zone)
                page.account = try SessionStore(parts.device, vault: vault, server: server).load()?.summary
                return page
            }, onResult: onLoaded)
    }

    /// Turns anonymous statistics `on` or off, then calls `onStored` on the main thread with whether that is stored.
    public func turnStatistics(_ on: Bool, onStored: @escaping @Sendable (Bool) -> Void) {
        let now = Storage.systemClock()
        let storage = storage
        storage.runFor(Storage.settingsTag, { try AnonymousStatistics.turn($0, on: on, now: now) }) { stored in
            guard case .success = stored else { return onStored(false) }
            storage.logEvent(Storage.settingsTag, on ? "statistics on" : "statistics off")
            onStored(true)
        }
    }

    /// Sends the days of anonymous statistics that are due, when they are on (see
    /// `AnonymousStatistics`), on a worker; those that could not go wait for the next try.
    public func sendStatistics() { Self.sendStatistics(api: api, executor: executor, storage: storage) }

    private static func sendStatistics(api: ApiClient, executor: TaskExecutor, storage: Storage) {
        let now = Storage.systemClock()
        storage.run({ try AnonymousStatistics.take($0, now: now) }) { taken in
            guard case .success(let due?) = taken else { return }
            executor.run({ AnonymousStatistics.send(api, due.days) }) { sent in
                if case .success(true) = sent { return }
                storage.run({ try AnonymousStatistics.giveBack($0, due) }) { _ in }
            }
        }
    }

    /// Reads the signed-in account, nil when there is none, then calls `onLoaded` on the main thread.
    public func loadAccount(_ onLoaded: @escaping @Sendable (Result<AccountSummary?, any Error>) -> Void) {
        let vault = vault
        let server = server
        storage.runFor(
            Storage.settingsTag, { try SessionStore($0.device, vault: vault, server: server).load()?.summary }, onResult: onLoaded)
    }

    /// Asks for a sign-in code to be sent to `email`, written in the interface's language; `onResult`
    /// hears of it on the main thread.
    public func requestEmailCode(_ email: String, onResult: @escaping AccountFlows.Done) {
        accounts.requestEmailCode(email, interfaceAppLanguage, onResult: onResult)
    }

    /// Signs in with the `code` sent to `email`, making the account when there is none; `onResult`
    /// hears on the main thread, once the session is kept.
    public func logInWithEmailCode(_ email: String, _ code: String, onResult: @escaping AccountFlows.Done) {
        accounts.logInWithEmailCode(email, code, interfaceAppLanguage, onResult: onResult)
    }

    /// Signs in with the ID token `idToken` a provider made for this app (with Apple's `nonce` and
    /// `authorizationCode`), making the account when there is none; `onResult` hears on the main
    /// thread, once the session is kept.
    public func logInWithProvider(
        _ provider: OauthProvider, idToken: String, nonce: String? = nil, authorizationCode: String? = nil,
        onResult: @escaping AccountFlows.Done
    ) {
        let request = OauthLoginRequest(
            provider: provider, idToken: idToken, appLanguage: interfaceAppLanguage, nonce: nonce, authorizationCode: authorizationCode)
        accounts.logInWithProvider(request, onResult: onResult)
    }

    /// Trades the `code` Google's sheet gave `google` for its ID token, then signs in with it;
    /// `onOutcome` hears on the main thread, once the session is kept.
    public func logInWithGoogle(
        _ google: GoogleWebSignIn, code: String, http: @escaping HttpSend = HttpsSend.send,
        onOutcome: @escaping @Sendable (ProviderOutcome) -> Void
    ) {
        accounts.logInWithGoogle(google, code: code, interfaceAppLanguage, http: http, onOutcome: onOutcome)
    }

    /// Gives the signed-in account the name `name`; `onResult` hears on the main thread whether the server took it.
    public func renameAccount(_ name: String, onResult: @escaping AccountFlows.Done) { accounts.rename(name, onResult: onResult) }

    /// Signs out on the server when it answers and on this phone always; `onResult` hears of it on the main thread.
    public func logOut(_ onResult: @escaping AccountFlows.Done) { accounts.logOut(onResult: onResult) }

    /// Removes the account from the server, and the phone's data too when `wipePhone`, after which
    /// the first start's work runs again; `onResult` hears of it on the main thread.
    public func deleteAccount(wipePhone: Bool, onResult: @escaping AccountFlows.Done) {
        let start = startRoute
        accounts.deleteAccount(wipePhone: wipePhone, afterWipe: { _ = try start($0) }, onResult: onResult)
    }

    /// Reads the account's name and email from the server when the phone does not know them yet
    /// (`AccountFlows.completeSummary`).
    public func completeAccount() { accounts.completeSummary() }

    /// The interface's language as the API names the language of its emails.
    private var interfaceAppLanguage: AppLanguage? { AppLanguage.of(interfaceLanguage.rawValue) }

    /// Stores `change` made to the stored settings (`SettingsPage.change`), then hands the
    /// settings stored to `onStored` on the main thread.
    public func changeSettings(
        _ change: @escaping @Sendable (Settings) -> Settings, onStored: @escaping @Sendable (Result<Settings, any Error>) -> Void
    ) {
        storage.runFor(Storage.settingsTag, { try SettingsPage.change($0, change) }, onResult: onStored)
    }

    /// Saves the tag typed as `name` and sets it as the swipe tag (`SwipeTagAdd`), then calls
    /// `onStored` on the main thread; a failed write is only kept in the log.
    public func addSwipeTag(_ name: String, onStored: @escaping @Sendable () -> Void) {
        let selectedTagName = selectedTagName
        storage.runFor(Storage.settingsTag, { try SwipeTagAdd.add($0, name, selectedName: selectedTagName) }) { _ in onStored() }
    }

    /// Removes `what` from the phone, then tells `onDone` on the main thread whether it was removed;
    /// after everything is removed, the first start's work runs again. Everything, while signed in,
    /// deletes the account from the server first (`AccountFlows.resetAll`), and nothing is removed
    /// when that is refused.
    public func resetPhone(_ what: PhoneReset, onDone: @escaping @Sendable (Bool) -> Void) {
        let done: @Sendable (Result<Void, any Error>) -> Void = { result in
            if case .success = result { onDone(true) } else { onDone(false) }
        }
        switch what {
        case .passages: storage.removePassages(onResult: done)
        case .history:
            let sync = sync
            storage.removeHistory { result in
                if case .success = result { sync.historyRemoved() }
                done(result)
            }
        case .all:
            // The phone then holds what a first start makes, «Selected» too, as a new install does.
            let start = startRoute
            accounts.resetAll(afterWipe: { _ = try start($0) }) { onDone($0.isDone) }
        }
    }

    /// Sync with the account for the whole process: when it runs, and what the settings row shows
    /// of it. Made on first use, on the main thread: it follows the sign-in and the person's choice,
    /// syncs a few seconds after a change made here, and after a sync that wrote anything tells the
    /// open screens through `DataNews` and calls `syncWrote`.
    public var sync: SyncDriver {
        let api = api
        let executor = executor
        let storage = storage
        return Self.syncHolder.driver(storage: storage, accounts: accounts, news: accountNews) {
            Self.sendStatistics(api: api, executor: executor, storage: storage)
        }
    }

    /// Called on the main thread after a sync wrote records: the app sets the reminders again. Set by the app.
    public var syncWrote: @Sendable () -> Void {
        get { Self.syncHolder.wrote }
        set { Self.syncHolder.wrote = newValue }
    }

    /// Syncs now, agreed or not, and says how it ended: the developer's row.
    public func syncNow(onEnded: @escaping @Sendable (AccountResult<Bool>) -> Void) { sync.now(onEnded) }

    /// Stores the person's answer to the question before the first sync; agreeing syncs at once. With
    /// `other`, what was answered of another account's records on the phone, they join this account or
    /// leave the phone first, and sync is on only once that is done. `onGone` hears that they left, with
    /// the settings the screens were built in.
    public func chooseSync(_ choice: SyncChoice, _ other: OtherRecords? = nil, onGone: @escaping @Sendable () -> Void = {}) {
        let sync = sync
        let storage = storage
        let keep: @Sendable () -> Void = {
            sync.choose(choice)
            storage.run({ try $0.device.setSyncChoice(choice) }) { _ in }
        }
        let done: @Sendable (Result<Void, any Error>) -> Void = { result in
            guard case .success = result else { return }
            DataNews.shared.tell()
            keep()
        }
        guard choice == .on, let other else { return keep() }
        switch other {
        case .add: storage.runFor(Storage.syncTag, { try $0.sync.forget() }, onResult: done)
        case .remove:
            let selectedTagName = selectedTagName
            storage.removeOtherAccount { removed in
                guard case .success = removed else { return }
                let now = Storage.systemClock()
                storage.run({ _ = try SelectedTag.ensure($0, name: selectedTagName, now: now) }) { made in
                    done(made)
                    onGone()
                }
            }
        }
    }

    /// What the question before the first sync says on this phone; the plain one while the phone does
    /// not know the id of the account signed in: a sync itself stops before sending another account's
    /// records, and the question is asked again. On the main thread.
    public func loadSyncQuestion(_ onRead: @escaping @Sendable (SyncQuestion) -> Void) {
        let vault = vault
        let server = server
        storage.run({ parts -> SyncQuestion in
            let id = try SessionStore(parts.device, vault: vault, server: server).load()?.accountId ?? ""
            return id.isEmpty ? SyncQuestion() : try SyncOwner.question(parts, account: id)
        }) { read in onRead((try? read.get()) ?? SyncQuestion()) }
    }

    /// Whether the person signed in now is still to be asked about sync; on the main thread.
    public func syncToAsk(_ onRead: @escaping @Sendable (Bool) -> Void) {
        let vault = vault
        let server = server
        storage.run({ parts in
            try SessionStore(parts.device, vault: vault, server: server).load() != nil && parts.device.syncChoice() == nil
        }) { read in onRead((try? read.get()) ?? false) }
    }

    /// The one `SyncDriver` of the process and the app's hook after a sync wrote.
    private final class SyncHolder: @unchecked Sendable {
        private let lock = NSLock()
        private var made: SyncDriver?
        private var hook: @Sendable () -> Void = {}
        private var following: News.Following?

        var wrote: @Sendable () -> Void {
            get { lock.withLock { hook } }
            set { lock.withLock { hook = newValue } }
        }

        private var current: SyncDriver? { lock.withLock { made } }

        func driver(storage: Storage, accounts: AccountFlows, news: AccountNews, synced: @escaping @Sendable () -> Void) -> SyncDriver {
            if let made = lock.withLock({ made }) { return made }
            let driver = SyncDriver(
                run: { [self] goesOn, onHistoryLeft, onEnded in
                    accounts.sync(
                        goesOn: goesOn,
                        onHistoryLeft: { left in DispatchQueue.main.async { onHistoryLeft(left) } },
                        onWritten: { DispatchQueue.main.async { DataNews.shared.tell() } }
                    ) { [self] outcome in
                        switch outcome {
                        case .done(let wrote):
                            storage.logEvent(Storage.syncTag, wrote ? "synced, records written" : "synced")
                            if wrote {
                                DataNews.shared.tell()
                                self.wrote()
                            }
                        case .refused(let status, _): storage.logEvent(Storage.syncTag, "refused: \(status)")
                        case .unavailable(let reason): storage.logEvent(Storage.syncTag, "stopped: \(reason)")
                        }
                        onEnded(outcome)
                        // Agreed before the phone knew whose records it holds: the question is asked again, from the sync row.
                        if case .unavailable(SyncOwner.otherAccount) = outcome {
                            storage.run({ try $0.device.forgetSync() }) { [self] forgot in
                                if case .success = forgot { current?.load(nil, syncedAt: nil) }
                            }
                        }
                    }
                },
                later: { delayMs, work in DispatchQueue.main.asyncAfter(deadline: .now() + .milliseconds(Int(delayMs)), execute: work) },
                clock: Storage.systemClock,
                keepSyncedAt: { at in
                    storage.run({ try $0.device.setSyncedAt(at) }) { _ in }
                    // The account has today's tests now, so the statistics leave today out.
                    synced()
                }
            )
            lock.withLock { made = driver }
            storage.onLocalWrite = { [self] in current?.soon() }
            let read: @Sendable () -> Void = { [self] in
                storage.run({ parts in (try parts.device.syncChoice(), try parts.device.syncedAt()) }) { [self] stored in
                    if case .success(let (choice, at)) = stored { current?.load(choice, syncedAt: at) }
                }
            }
            following = news.follow(read)
            read()
            return driver
        }
    }

    /// Reads when the coming reminders are due (`ReminderPlan.load`), in epoch milliseconds, then
    /// hands them to `onPlanned` on the main thread, with whether today is trained already; none
    /// while reminders are off.
    public func planReminders(_ onPlanned: @escaping @Sendable (Result<(moments: [Int64], trainedToday: Bool), any Error>) -> Void) {
        let now = Storage.systemClock()
        let zone = TimeZone.current
        storage.runFor(
            Storage.settingsTag,
            { parts in
                (
                    moments: try ReminderPlan.load(parts, now: now, zone: zone),
                    trainedToday: try ReminderPlan.trainedToday(parts, now: now, zone: zone)
                )
            }, onResult: onPlanned)
    }

    /// Reads the device log, newest first, then calls `onLoaded` on the main thread.
    public func loadLog(_ onLoaded: @escaping @Sendable (Result<[LogEntry], any Error>) -> Void) {
        storage.runFor(Storage.settingsTag, { try $0.log.newest() }, onResult: onLoaded)
    }

    /// Clears the device log, then calls `onCleared` on the main thread; a failed clear is kept in the log.
    public func clearLog(_ onCleared: @escaping @Sendable () -> Void) {
        storage.runFor(Storage.settingsTag, { try $0.log.clear() }) { _ in onCleared() }
    }

    /// Reads the train modes page (`TrainModesPage.load`), then calls `onLoaded` on the main thread.
    public func loadTrainModes(_ onLoaded: @escaping @Sendable (Result<TrainModesPage, any Error>) -> Void) {
        storage.runFor(Storage.settingsTag, { try TrainModesPage.load($0) }, onResult: onLoaded)
    }

    /// Adds a train mode named `name` unless the page is full, then calls `onStored` on the main
    /// thread; a failed write is only kept in the log.
    public func addTrainMode(_ name: String, onStored: @escaping @Sendable () -> Void) {
        let storage = storage
        let now = Storage.systemClock()
        storage.runFor(Storage.settingsTag, { try TrainModesPage.add($0, name, now: now) }) { stored in
            if case .success(true) = stored { storage.logEvent(Storage.settingsTag, "train mode added") }
            onStored()
        }
    }

    /// Reads the train mode `id` with the tags its editor offers (`TrainModeEdit.load`), then
    /// calls `onLoaded` on the main thread; nil when the mode is gone.
    public func loadTrainMode(_ id: String, onLoaded: @escaping @Sendable (Result<TrainModeEdit.Loaded?, any Error>) -> Void) {
        let selectedTagName = selectedTagName
        storage.runFor(Storage.settingsTag, { try TrainModeEdit.load($0, id, selectedName: selectedTagName) }, onResult: onLoaded)
    }

    /// Stores what changed in the train mode from `opened` to `edited`, then calls `onStored` on the
    /// main thread; what changed meanwhile elsewhere stays. A failed write is only kept in the log.
    public func saveTrainMode(opened: TrainMode, edited: TrainMode, onStored: @escaping @Sendable () -> Void) {
        let storage = storage
        storage.runFor(Storage.settingsTag, { try TrainModeEdit.save($0, opened: opened, edited: edited) }) { stored in
            if case .success = stored { storage.logEvent(Storage.settingsTag, "train mode saved") }
            onStored()
        }
    }

    /// Deletes the train mode `mode` unless it ships with the app, then tells `onDeleted` on the
    /// main thread whether it was deleted; a failed write is only kept in the log.
    public func deleteTrainMode(_ mode: TrainMode, onDeleted: @escaping @Sendable (Bool) -> Void) {
        let storage = storage
        storage.runFor(Storage.settingsTag, { try TrainModeEdit.delete($0, mode) }) { stored in
            let deleted = (try? stored.get()) ?? false
            if deleted { storage.logEvent(Storage.settingsTag, "train mode deleted") }
            onDeleted(deleted)
        }
    }

    /// Reads the tags page (`TagsPage.load`), then calls `onLoaded` on the main thread.
    public func loadTagPage(_ onLoaded: @escaping @Sendable (Result<TagsPage, any Error>) -> Void) {
        let selectedTagName = selectedTagName
        storage.runFor(Storage.settingsTag, { try TagsPage.load($0, selectedName: selectedTagName) }, onResult: onLoaded)
    }

    /// Reads one tag's screen (`TagDetail.load`), then calls `onLoaded` on the main thread; nil
    /// when the tag is gone.
    public func loadTagDetail(_ id: String, onLoaded: @escaping @Sendable (Result<TagDetail?, any Error>) -> Void) {
        let selectedTagName = selectedTagName
        storage.runFor(Storage.settingsTag, { try TagDetail.load($0, id, selectedName: selectedTagName) }, onResult: onLoaded)
    }

    /// Puts the tag `tagId` on the passage `passageId`, or takes it off, then calls `onStored`
    /// on the main thread; a failed write is only kept in the log.
    public func setPassageTagged(_ tagId: String, _ passageId: String, on: Bool, onStored: @escaping @Sendable () -> Void) {
        storage.runFor(Storage.settingsTag, { try TagDetail.setTagged($0, tagId, passageId, on: on) }) { _ in onStored() }
    }

    /// Makes the backup file of the whole state, then hands its place to `onReady` on the main thread.
    public func saveBackup(_ onReady: @escaping @Sendable (Result<URL, any Error>) -> Void) {
        BackupExport.start(storage, folder: BackupFile.folder(in: caches), onReady: onReady)
    }

    /// Restores the backup file at `source`, then calls `onRestored` on the main thread.
    public func restoreBackup(_ source: URL, onRestored: @escaping @Sendable (Result<Void, any Error>) -> Void) {
        BackupRestore.start(storage, source: source, caches: caches, now: Storage.systemClock(), onResult: onRestored)
    }

    /// Keeps a report of `text`, with `email` for a reply when given, written on `screen`, then
    /// calls `onKept` on the main thread. Written on the worker, so a report it refuses is a
    /// failure handed to `onKept` like a failed write. The report waits on the phone and is
    /// sent at once when the API answers, else by a later `sendWaitingReports`.
    public func keepReport(
        _ text: String,
        email: String?,
        screen: String,
        onKept: @escaping @Sendable (Result<Void, any Error>) -> Void
    ) {
        let now = Storage.systemClock()
        let appVersion = appVersion
        let systemVersion = systemVersion
        storage.run(
            { parts in
                try parts.reports.keep(
                    try Report.write(
                        text: text, email: email, screen: screen, appVersion: appVersion, systemVersion: systemVersion, now: now)
                )
            },
            onResult: { [weak self] kept in
                onKept(kept)
                if case .success = kept { self?.sendWaitingReports() }
            })
    }

    /// Sends the reports waiting on the phone on a worker; one that cannot go now waits for the
    /// next try (the app's start, its return to the foreground, the next report).
    public func sendWaitingReports() {
        let reports = reports
        storage.run({ parts in try reports.sendWaiting(oldest: parts.reports.oldest, remove: parts.reports.remove) }) { _ in }
    }
}
