import Core
import UIKit
import UserNotifications

/// The app's screens and the ways between them: each screen is built here, knows where its
/// actions lead, and is built again here from its kind when the stack is restored.
///
/// A first start greets with the welcome, what the app is for and what it is not, which leads to
/// choosing passages or straight home. Onboarding offers the shipped translations, those of the
/// interface's language first, and the suggested passages `sources` hands over; `data` saves
/// the chosen ones. Its "Add your own" goes through the address picker to the passage editor,
/// which hands its passage back to onboarding instead of saving it, so it is saved with the
/// chosen ones. Every screen speaks through `strings` and looks as `theme` says, asked each
/// time a screen is built. The screens move on through `navigator`, set once it exists.
///
/// A fresh start opens where `StartRoute` found: home, the welcome, or a note about the old app's
/// data when it could not be moved or only its daily copy could. A new passage starts in
/// `newPassageTranslation`, the default translation as stored.
@MainActor
final class AppScreens {
    private let theme: () -> Theme
    private let clock: FrameClock
    private let strings: Strings
    private let data: AppData
    private let sources: PickerSources
    private let newPassageTranslation: () -> String
    private let relook: () -> Void
    var navigator: Navigator<NavigatorView>?

    /// Stores what training records one result after another, so a session's end sees every
    /// test stored before it.
    private lazy var trainingResults = TrainingResults.Queue { [weak self, data] result, onStored in
        let stored = OnMain(onStored)
        data.storeTraining(result) { [weak self] in
            MainActor.assumeIsolated {
                self?.armReminders(after: result)
                stored.value()
            }
        }
    }

    /// The day whose first test has set the reminders again.
    private var armedOn: LocalDate?

    /// The first test of a day trains it, so its reminder is not due any more, also when the session is
    /// left half way; a session's end may move the usual time.
    private func armReminders(after result: TrainingResults) {
        let today = LocalDate.of(Storage.systemClock(), in: .current)
        if case .ended = result {} else if armedOn == today { return }
        armedOn = today
        Reminders.arm(data, strings: strings)
    }

    init(
        theme: @escaping () -> Theme,
        clock: FrameClock,
        strings: Strings,
        data: AppData,
        sources: PickerSources,
        newPassageTranslation: @escaping () -> String,
        relook: @escaping () -> Void
    ) {
        self.theme = theme
        self.clock = clock
        self.strings = strings
        self.data = data
        self.sources = sources
        self.newPassageTranslation = newPassageTranslation
        self.relook = relook
    }

    /// The first screen of a start that found `route`.
    func first(_ route: StartRoute.Route) -> Screen {
        switch route {
        case .home: home()
        case .onboarding: welcome(opening: true)
        case .moveMissed(let reason): moveMissed(reason: reason)
        case .movedFromCopy(let copiedAt, let reason): copyMoved(copiedAt: copiedAt, reason: reason)
        }
    }

    /// Only the old app's daily copy was moved: a note naming its date, then home.
    func copyMoved(copiedAt: Int64?, reason: String) -> Screen {
        CopyMovedScreen(
            kind: Self.copyMovedKind, theme: theme, clock: clock, strings: strings, copiedAt: copiedAt, reason: reason,
            next: { [weak self] in
                guard let self else { return }
                self.data.copyNoteSeen()
                self.navigator?.replace([self.home()])
            }
        )
    }

    /// Old app data that could not be moved: try again, report it, or go home for now.
    func moveMissed(reason: String, missedAgain: Bool = false) -> Screen {
        let data = data
        return MoveMissedScreen(
            kind: Self.moveMissedKind, theme: theme, clock: clock, strings: strings, reason: reason, missedAgain: missedAgain,
            tryAgain: { [weak self] onMissedAgain in
                let found = OnMain { [weak self] (result: Result<StartRoute.Route, any Error>) in
                    // A store that fails on a retry has moved nothing either: the screen stays.
                    let route: StartRoute.Route =
                        switch result {
                        case .success(let route): route
                        case .failure(let error): .moveMissed(reason: StartRoute.reasonOf(error))
                        }
                    if case .moveMissed(let reason) = route { return onMissedAgain(reason) }
                    guard let self else { return }
                    self.navigator?.replace([self.first(route)])
                }
                data.findRoute { result in MainActor.assumeIsolated { found.value(result) } }
            },
            later: { [weak self] in
                guard let self else { return }
                self.navigator?.replace([self.home()])
            }
        )
    }

    /// The note about old data not moved, with a sample reason, for the developer group of
    /// settings; its buttons only go back: nothing is moved.
    func tryMoveMissed() -> Screen {
        MoveMissedScreen(
            kind: Self.tryMoveMissedKind, theme: theme, clock: clock, strings: strings, reason: Self.sampleReason, missedAgain: false,
            tryAgain: { onMissedAgain in onMissedAgain(Self.sampleReason) },
            later: { [weak self] in self?.navigator?.back() }
        )
    }

    /// The note about old data from the daily copy, of yesterday, with a sample reason, for the
    /// developer group of settings; Continue only goes back: nothing is marked as seen.
    func tryCopyMoved() -> Screen {
        CopyMovedScreen(
            kind: Self.tryCopyMovedKind, theme: theme, clock: clock, strings: strings,
            copiedAt: Storage.systemClock() - Self.dayMs, reason: Self.sampleReason,
            next: { [weak self] in self?.navigator?.back() }
        )
    }

    /// The welcome; with `opening` it plays its opening as it first shows.
    func welcome(opening: Bool = false) -> Screen {
        WelcomeScreen(
            kind: Self.welcomeKind, theme: theme, clock: clock, opening: opening,
            title: strings("welcome_title"),
            intro: strings("welcome_greeting"),
            sections: [
                WelcomeSection(
                    heading: strings("welcome_for"),
                    points: [
                        WelcomePoint(text: strings("welcome_for_offline"), icon: CheckIcon.of),
                        WelcomePoint(text: strings("welcome_for_gradual"), icon: CheckIcon.of),
                        WelcomePoint(text: strings("welcome_for_daily"), icon: CheckIcon.of),
                    ]
                ),
                WelcomeSection(
                    heading: strings("welcome_not"),
                    points: [
                        WelcomePoint(text: strings("welcome_not_game"), icon: CloseIcon.of),
                        WelcomePoint(text: strings("welcome_not_reader"), icon: CloseIcon.of),
                    ]
                ),
            ],
            actions: [
                Action(label: strings("welcome_choose_passages")) { [weak self] in
                    guard let self else { return }
                    self.navigator?.push(self.onboarding())
                },
                Action(label: strings("welcome_go_home")) { [weak self] in
                    guard let self else { return }
                    self.navigator?.replace([self.home()])
                },
            ]
        )
    }

    /// Choosing what to learn, in the translation `translationId`, or the default one when nil or
    /// not offered; `shownIds`, `chosenIds`, `page`, `openedTopics` and `scrollY` are the
    /// recommendations in sight, the passages chosen, the page in sight, the topics opened and
    /// how far that page was scrolled when it was left; `added` the passages added by hand.
    func onboarding(
        translationId: String? = nil,
        shownIds: [String] = [],
        chosenIds: [String] = [],
        page: Int = OnboardingScreen.forYou,
        openedTopics: [String] = [],
        added: [AddedPassage] = [],
        scrollY: CGFloat? = nil
    ) -> Screen {
        picker(Self.onboardingKind, translationId, shownIds, chosenIds, page, openedTopics, added, scrollY)
    }

    /// The suggestions again, to add more passages: onboarding's picker without the passages
    /// saved already, restored from the same values. Once the chosen ones are saved, the passage
    /// list below is built again, so it shows them.
    func suggested(
        translationId: String? = nil,
        shownIds: [String] = [],
        chosenIds: [String] = [],
        page: Int = OnboardingScreen.forYou,
        openedTopics: [String] = [],
        added: [AddedPassage] = [],
        scrollY: CGFloat? = nil
    ) -> Screen {
        picker(Self.suggestedKind, translationId, shownIds, chosenIds, page, openedTopics, added, scrollY)
    }

    /// The passage picker of `kind`: onboarding, or the suggestions again once the person has passages.
    private func picker(
        _ kind: String,
        _ translationId: String?,
        _ shownIds: [String],
        _ chosenIds: [String],
        _ page: Int,
        _ openedTopics: [String],
        _ added: [AddedPassage],
        _ scrollY: CGFloat?
    ) -> Screen {
        let adding = kind == Self.suggestedKind
        let translations = ShippedTranslations.inOrder(BookNameLanguage.of(strings.language.code) ?? .english)
        let offered = translationId.flatMap { id in translations.contains { $0.id == id } ? id : nil }
        let data = data
        let sources = sources
        weak var shown: OnboardingScreen?
        let picker = OnboardingScreen(
            kind: kind, theme: theme, clock: clock, strings: strings,
            translations: translations,
            interfaceLanguage: data.interfaceLanguage,
            translationId: offered ?? newPassageTranslation(),
            loadSuggestions: { sources.loadSuggestions($0) },
            texts: sources.texts,
            suggestionTexts: sources.suggestionTexts,
            save: { translationId, chosen, added, onSaved in
                let saved = OnMain(onSaved)
                data.savePassages(translationId, chosen, added) { result in MainActor.assumeIsolated { saved.value(result) } }
            },
            start: { [weak self] in
                guard let self, let navigator = self.navigator else { return }
                guard adding else {
                    navigator.replace([self.home(), self.training()])
                    return
                }
                // Saving takes a moment; the picker closes only if it is still where the person is.
                guard let shown, navigator.top === shown else { return }
                let below = Array(navigator.screens.dropLast())
                if below.last?.kind == Self.passageListKind {
                    navigator.replace(Array(below.dropLast()) + [self.passageList()])
                } else {
                    _ = navigator.pop()
                }
            },
            addOwn: { [weak self] in
                guard let self, let navigator = self.navigator, let shown, navigator.top === shown else { return }
                navigator.push(self.addressPicker(translationId: shown.translationId))
            },
            report: { [weak self] in self?.openReport(from: kind) },
            shownIds: shownIds,
            chosenIds: chosenIds,
            page: page,
            openedTopics: openedTopics,
            added: added,
            adding: adding,
            loadHeld: { onLoaded in
                guard adding else { return onLoaded([]) }
                let loaded = OnMain(onLoaded)
                // Saving skips a passage saved already, so without the list nothing is added twice.
                data.loadPassages { result in
                    let held = ((try? result.get())?.passages ?? []).map { PassagePicker.Held($0.translationId, $0.address) }
                    MainActor.assumeIsolated { loaded.value(held) }
                }
            },
            restoredScrollY: scrollY
        )
        shown = picker
        return picker
    }

    /// Home. Train opens a session, of the train mode chosen there when it asks which; storing the
    /// choice takes a moment, so training opens only if home is still where the person is.
    /// Passages, and Train with no passages, open the passage list. Stats opens the stats, and a
    /// day of the week its day, and settings the settings. With `milestone`, home celebrates it as
    /// if it were reached today, to try the celebration.
    func home(milestone: Milestone? = nil) -> Screen {
        let data = data
        weak var shown: HomeScreen?
        let home = HomeScreen(
            kind: Self.homeKind, theme: theme, clock: clock, strings: strings,
            loadSummary: { onLoaded in
                let loaded = OnMain(onLoaded)
                data.loadHome { result in
                    let shown =
                        milestone.map { sample in
                            result.map { summary in
                                var celebrating = summary
                                celebrating.milestone = sample
                                return celebrating
                            }
                        } ?? result
                    MainActor.assumeIsolated { loaded.value(shown) }
                }
            },
            loadMessages: { onLoaded in
                let loaded = OnMain(onLoaded)
                data.loadHomeMessages { kept in MainActor.assumeIsolated { loaded.value(kept) } }
            },
            closeMessage: { id in data.closeHomeMessage(id) },
            train: { [weak self] modeId in
                guard let self, let navigator = self.navigator else { return }
                guard let modeId else { return navigator.push(self.training()) }
                let open = OnMain { [weak self] in
                    guard let self, let navigator = self.navigator, let shown, navigator.top === shown else { return }
                    navigator.push(self.training())
                }
                data.chooseTrainMode(modeId) { MainActor.assumeIsolated { open.value() } }
            },
            addPassages: { [weak self] in
                guard let self else { return }
                self.navigator?.push(self.passageList())
            },
            passages: { [weak self] in
                guard let self else { return }
                self.navigator?.push(self.passageList())
            },
            stats: { [weak self] in
                guard let self else { return }
                self.navigator?.push(self.stats())
            },
            openDay: { [weak self] day in
                guard let self else { return }
                self.navigator?.push(self.calendarDay(day))
            },
            settings: { [weak self] in
                guard let self else { return }
                self.navigator?.push(self.settings())
            },
            report: { [weak self] in self?.openReport(from: Self.homeKind) }
        )
        shown = home
        return home
    }

    /// The saved passages; a tap opens one in the passage editor, and adding by hand opens the
    /// address picker.
    func passageList(levels: LevelRange? = nil, scrollY: CGFloat? = nil) -> Screen {
        let data = data
        return PassageListScreen(
            kind: Self.passageListKind, theme: theme, clock: clock, strings: strings,
            loadPassages: { onLoaded in
                let loaded = OnMain(onLoaded)
                data.loadPassages { result in MainActor.assumeIsolated { loaded.value(result) } }
            },
            chooseOrder: { order, onStored in
                let stored = OnMain(onStored)
                data.chooseOrder(order) { MainActor.assumeIsolated { stored.value() } }
            },
            showWholeText: { id, whole, onStored in
                let stored = OnMain(onStored)
                data.showWholeText(id, whole) { MainActor.assumeIsolated { stored.value() } }
            },
            change: { id, change, onStored in
                let stored = OnMain(onStored)
                data.changePassage(id, change) { MainActor.assumeIsolated { stored.value() } }
            },
            open: { [weak self] id in
                guard let self else { return }
                self.navigator?.push(self.passageEditor(passageId: id))
            },
            filters: { [weak self] in
                guard let self else { return }
                self.navigator?.push(self.passageFilters())
            },
            suggested: { [weak self] in
                guard let self else { return }
                self.navigator?.push(self.suggested())
            },
            byHand: { [weak self] in
                guard let self else { return }
                self.navigator?.push(self.addressPicker())
            },
            report: { [weak self] in self?.openReport(from: Self.passageListKind) },
            levels: levels,
            restoredScrollY: scrollY
        )
    }

    /// What the passage list hides; each change reaches the passage lists on the stack at once.
    func passageFilters(scrollY: CGFloat? = nil) -> Screen {
        let data = data
        return PassageFilterScreen(
            kind: Self.passageFiltersKind, theme: theme, clock: clock, strings: strings,
            loadPassages: { onLoaded in
                let loaded = OnMain(onLoaded)
                data.loadPassages { result in MainActor.assumeIsolated { loaded.value(result) } }
            },
            chooseFilter: { filter, onStored in
                let stored = OnMain(onStored)
                data.chooseFilter(filter) { MainActor.assumeIsolated { stored.value() } }
            },
            changed: { [weak self] filter in
                for list in self?.navigator?.screens.compactMap({ $0 as? PassageListScreen }) ?? [] { list.filterBy(filter) }
            },
            shown: { [weak self] in
                self?.navigator?.screens.compactMap { $0 as? PassageListScreen }.last?.knownFilter
            },
            report: { [weak self] in self?.openReport(from: Self.passageFiltersKind) },
            restoredScrollY: scrollY
        )
    }

    /// A new passage at `address` in the translation `translationId` or own text, or the default
    /// translation when nil or not offered, with its text as `edited` by hand and the tags `tags`;
    /// the address and the translation open the address picker at the address; once the passage
    /// is added, the passage list below is built again, so it shows it. With the passage picker
    /// right below, the passage goes back to it instead of being saved, to be saved with the
    /// chosen ones.
    ///
    /// With `passageId`, the saved passage opens in it instead, or the changes made to it, when
    /// the other values are given; Save keeps them, and the passage list below is built again
    /// likewise, as it is once an archived passage is deleted there. Train opens a session of the
    /// saved passage alone.
    func passageEditor(
        translationId: String? = nil,
        address: Address? = nil,
        edited: EditedText = EditedText(),
        tags: TagChoice = TagChoice(),
        passageId: String? = nil,
        level: PassageLevel? = nil,
        repeatEveryDays: Int? = nil,
        scrollY: CGFloat? = nil
    ) -> Screen {
        let data = data
        weak var shown: PassageEditorScreen?
        // Saving, deleting or joining takes a moment; the editor moves on only if it is still where the person is.
        let onTop = { [weak self] () -> Bool in
            guard let shown, let navigator = self?.navigator else { return false }
            return navigator.top === shown
        }
        let editor = PassageEditorScreen(
            kind: Self.passageEditorKind, theme: theme, clock: clock, strings: strings,
            interfaceLanguage: data.interfaceLanguage,
            translationId: orDefault(translationId),
            address: address,
            edited: edited,
            tags: tags,
            texts: sources.texts,
            loadTags: { onLoaded in
                let loaded = OnMain(onLoaded)
                data.loadTags { result in MainActor.assumeIsolated { loaded.value(result) } }
            },
            changeAddress: { [weak self] id, at in
                guard let self else { return }
                self.navigator?.push(self.addressPicker(translationId: id, pick: at.map(AddressPick.of) ?? AddressPick()))
            },
            save: { [weak self] opened, id, chosen, chosenTags, picked, repeatEvery, onSaved in
                let saved = OnMain(onSaved)
                let answer: @Sendable (Result<Void, any Error>) -> Void = { result in MainActor.assumeIsolated { saved.value(result) } }
                if let passageId {
                    guard let opened else { return answer(.failure(StoredDataError("the passage is not read yet"))) }
                    data.saveChangedPassage(
                        passageId, opened: opened, id, chosen, chosenTags, level: picked, repeatEveryDays: repeatEvery, onSaved: answer)
                    return
                }
                // Asked when saving, as the stack is only there once it is restored.
                if let shown, let screens = self?.navigator?.screens, let at = screens.firstIndex(where: { $0 === shown }),
                    at > 0, let below = screens[at - 1] as? OnboardingScreen
                {
                    below.add(AddedPassage(id, chosen, chosenTags))
                    onSaved(.success(()))
                } else {
                    data.saveNewPassage(id, chosen, chosenTags, onSaved: answer)
                }
            },
            done: { [weak self] in
                guard let self, let navigator = self.navigator, onTop() else { return }
                let below = Array(navigator.screens.dropLast())
                if below.last?.kind == Self.passageListKind {
                    navigator.replace(Array(below.dropLast()) + [self.passageList()])
                } else {
                    _ = navigator.pop()
                }
            },
            report: { [weak self] in self?.openReport(from: Self.passageEditorKind) },
            passageId: passageId,
            level: level,
            repeatEveryDays: repeatEveryDays,
            load: { onLoaded in
                guard let passageId else { return }
                let loaded = OnMain(onLoaded)
                data.loadPassage(passageId) { result in MainActor.assumeIsolated { loaded.value(result) } }
            },
            loadAbout: { onLoaded in
                guard let passageId else { return }
                let loaded = OnMain(onLoaded)
                data.loadPassageAbout(passageId) { result in MainActor.assumeIsolated { loaded.value(result) } }
            },
            train: { [weak self] in
                guard let self, let navigator = self.navigator, onTop() else { return }
                navigator.push(self.training(passageIds: passageId.map { [$0] } ?? []))
            },
            saveLevel: { picked, onSaved in
                guard let passageId else { return }
                let saved = OnMain(onSaved)
                data.saveLevel(passageId, picked) { result in MainActor.assumeIsolated { saved.value(result) } }
            },
            leave: { [weak self] in
                if onTop() { _ = self?.navigator?.pop() }
            },
            delete: { onDeleted in
                guard let passageId else { return }
                let deleted = OnMain(onDeleted)
                data.changePassage(passageId, .removed) { MainActor.assumeIsolated { deleted.value() } }
            },
            loadJoinChoices: { onLoaded in
                guard let passageId else { return }
                let loaded = OnMain(onLoaded)
                data.loadPassages { result in
                    MainActor.assumeIsolated { loaded.value(result.map { PassageJoin.choices(passageId, $0.passages) }) }
                }
            },
            join: { otherId, onJoined in
                guard let passageId else { return }
                // The passage the two become opens in place of the editor.
                let open = OnMain { [weak self] (result: Result<Passage?, any Error>) in
                    onJoined(result)
                    guard let self, let navigator = self.navigator, case .success(let joined?) = result, onTop() else { return }
                    let below = Array(navigator.screens.dropLast())
                    let kept = below.last?.kind == Self.passageListKind ? Array(below.dropLast()) + [self.passageList()] : below
                    navigator.replace(kept + [self.passageEditor(passageId: joined.id)])
                }
                data.joinPassages(passageId, otherId) { result in MainActor.assumeIsolated { open.value(result) } }
            },
            restoredScrollY: scrollY
        )
        shown = editor
        return editor
    }

    /// The passage editor a share opens: the address and verse `shared` read, in the translation it
    /// named or the default one, with the verse as the person's own text where the translation keeps one.
    func sharedPassage(_ shared: SharedPassage) -> Screen {
        let id = orDefault(shared.translationId)
        return passageEditor(translationId: id, address: shared.address, edited: EditedText(own: sharedOwnText(id, shared.passageText)))
    }

    /// Picking an address in the translation `translationId` or own text, or the default
    /// translation when nil or not offered, from `pick`, or from the books when it does not fit
    /// that translation. A picked address goes back to the passage editor right below the picker;
    /// with none there, the picker becomes a new passage's editor, its field open at once for own text.
    func addressPicker(translationId: String? = nil, pick: AddressPick = AddressPick()) -> Screen {
        let id = orDefault(translationId)
        let interfaceLanguage = data.interfaceLanguage
        weak var shown: AddressPickerScreen?
        let picker = AddressPickerScreen(
            kind: Self.addressPickerKind, theme: theme, clock: clock, strings: strings,
            translations: ShippedTranslations.inOrder(interfaceLanguage),
            interfaceLanguage: interfaceLanguage,
            translationId: id,
            pick: pick.fits(OwnText.numbering(id, interfaceLanguage)) ? pick : AddressPick(),
            picked: { [weak self] pickedId, address in
                // A tap after the picker has left, as it slides away, finds another screen on top.
                guard let self, let navigator = self.navigator, let shown, navigator.top === shown else { return }
                let below = Array(navigator.screens.dropLast())
                if let editor = below.last as? PassageEditorScreen {
                    editor.pick(pickedId, address)
                    _ = navigator.pop()
                } else {
                    // Own text is typed: the field opens empty.
                    let edited = EditedText(editing: TranslationNames.typed(pickedId))
                    navigator.replace(below + [self.passageEditor(translationId: pickedId, address: address, edited: edited)])
                }
            },
            fallback: defaultTranslation(),
            report: { [weak self] in self?.openReport(from: Self.addressPickerKind) }
        )
        shown = picker
        return picker
    }

    /// A training session, of the passages `passageIds` alone when any are given, or the `saved`
    /// one again where it stood; Leave goes back to where it was started, and a session done
    /// becomes its finish screen.
    func training(passageIds: [String] = [], saved: SavedTraining? = nil) -> Screen {
        let data = data
        weak var shown: TrainingScreen?
        let onTop = { [weak self] () -> Bool in
            guard let shown, let navigator = self?.navigator else { return false }
            return navigator.top === shown
        }
        let training = TrainingScreen(
            kind: Self.trainingKind, theme: theme, clock: clock, strings: strings,
            interfaceLanguage: data.interfaceLanguage,
            passageIds: passageIds,
            saved: saved,
            plan: { onPlanned in
                let planned = OnMain(onPlanned)
                data.planTraining(passageIds, saved) { result in MainActor.assumeIsolated { planned.value(result) } }
            },
            finished: { [weak self] sessionId in
                guard let self, let navigator = self.navigator, onTop() else { return }
                navigator.replace(Array(navigator.screens.dropLast()) + [self.finish(sessionId: sessionId)])
            },
            leave: { [weak self] in
                if onTop() { _ = self?.navigator?.pop() }
            },
            store: { [weak self] result in self?.trainingResults.add(result) },
            report: { [weak self] in self?.openReport(from: Self.trainingKind) }
        )
        shown = training
        return training
    }

    /// The summary of the training session `sessionId`; Continue goes back to where the session
    /// was started, and a trained passage opens in the passage editor. Repeat takes its place with
    /// a short session of the passages worth repeating. `declined` once Not yet was chosen for the
    /// levels it offered. The request to allow notifications shows only while the phone was never
    /// asked to allow them; Allow asks the phone. With `milestone`, it is celebrated as if the
    /// session had reached it, to try the celebration.
    func finish(sessionId: String, declined: Bool = false, milestone: Milestone? = nil, scrollY: CGFloat? = nil) -> Screen {
        let data = data
        weak var shown: FinishScreen?
        let onTop = { [weak self] () -> Bool in
            guard let shown, let navigator = self?.navigator else { return false }
            return navigator.top === shown
        }
        let finish = FinishScreen(
            kind: Self.finishKind, theme: theme, clock: clock, strings: strings,
            sessionId: sessionId,
            declined: declined,
            load: { [weak self] onLoaded in
                let loaded = OnMain(onLoaded)
                // The summary is read once every result the session recorded is stored.
                self?.trainingResults.whenStored {
                    data.loadFinish(sessionId) { loadedResult in
                        let result =
                            milestone.map { sample in
                                loadedResult.map { summary in
                                    var celebrating = summary
                                    celebrating.milestone = sample
                                    return celebrating
                                }
                            } ?? loadedResult
                        MainActor.assumeIsolated {
                            guard case .success(let summary) = result, summary.askNotifications else { return loaded.value(result) }
                            // Once the phone was asked, it asks no more: the request shows only before that.
                            Task { @MainActor in
                                let status = await UNUserNotificationCenter.current().notificationSettings().authorizationStatus
                                var asking = summary
                                asking.askNotifications = status == .notDetermined
                                loaded.value(.success(asking))
                            }
                        }
                    }
                }
            },
            continueOn: { [weak self] in
                if onTop() { _ = self?.navigator?.pop() }
            },
            repeatPassages: { [weak self] ids in
                guard let self, let navigator = self.navigator, onTop() else { return }
                navigator.replace(Array(navigator.screens.dropLast()) + [self.training(passageIds: ids)])
            },
            open: { [weak self] id in
                guard let self, onTop() else { return }
                self.navigator?.push(self.passageEditor(passageId: id))
            },
            takeLevels: { ids, onStored in
                let stored = OnMain(onStored)
                data.takeLevels(ids) { MainActor.assumeIsolated { stored.value() } }
            },
            chooseTarget: { target, onStored in
                let stored = OnMain(onStored)
                data.changeSettings({ settings in
                    var next = settings
                    next.levelTarget = target
                    return next
                }) { _ in MainActor.assumeIsolated { stored.value() } }
            },
            notifications: { allow in
                data.notificationsAsked()
                guard allow else { return }
                // A refused request leaves reminders on with no notice shown.
                UNUserNotificationCenter.current().requestAuthorization(options: [.alert, .sound, .badge]) { _, _ in }
            },
            report: { [weak self] in self?.openReport(from: Self.finishKind) },
            restoredScrollY: scrollY
        )
        shown = finish
        return finish
    }

    /// The totals of all training. The days card opens the calendar, a level the passages at it,
    /// and the repeat button a session of the passages worth repeating.
    func stats(scrollY: CGFloat? = nil) -> Screen {
        let data = data
        return StatsScreen(
            kind: Self.statsKind, theme: theme, clock: clock, strings: strings,
            load: { onLoaded in
                let loaded = OnMain(onLoaded)
                data.loadStats { result in MainActor.assumeIsolated { loaded.value(result) } }
            },
            calendar: { [weak self] in
                guard let self else { return }
                self.navigator?.push(self.calendar())
            },
            openLevel: { [weak self] level in
                guard let self else { return }
                self.navigator?.push(self.passageList(levels: try? LevelRange(level, level)))
            },
            repeatPassages: { [weak self] ids in
                guard let self else { return }
                self.navigator?.push(self.training(passageIds: ids))
            },
            report: { [weak self] in self?.openReport(from: Self.statsKind) },
            sync: data.sync,
            restoredScrollY: scrollY
        )
    }

    /// The calendar of days trained, on `month`; a trained day opens its statistics, and the
    /// calendar follows the days turned there.
    func calendar(month: YearMonth? = nil, scrollY: CGFloat? = nil) -> Screen {
        let data = data
        weak var shown: CalendarScreen?
        let calendar = CalendarScreen(
            kind: Self.calendarKind, theme: theme, clock: clock, strings: strings,
            month: month ?? YearMonth.of(Self.today()),
            load: { onLoaded in
                let loaded = OnMain(onLoaded)
                data.loadCalendar { result in MainActor.assumeIsolated { loaded.value(result) } }
            },
            openDay: { [weak self] day in
                guard let self, let navigator = self.navigator, let shown, navigator.top === shown else { return }
                navigator.push(self.calendarDay(day) { [weak shown] in shown?.turnTo(YearMonth.of($0)) })
            },
            report: { [weak self] in self?.openReport(from: Self.calendarKind) },
            restoredScrollY: scrollY
        )
        shown = calendar
        return calendar
    }

    /// The statistics of `day`; `onDay` hears of each day turned to. Repeat trains the passages
    /// that slipped.
    func calendarDay(_ day: LocalDate? = nil, scrollY: CGFloat? = nil, onDay: @escaping (LocalDate) -> Void = { _ in }) -> Screen {
        let data = data
        return DayScreen(
            kind: Self.calendarDayKind, theme: theme, clock: clock, strings: strings,
            day: day ?? Self.today(),
            load: { day, onLoaded in
                let loaded = OnMain(onLoaded)
                data.loadDay(day) { result in MainActor.assumeIsolated { loaded.value(result) } }
            },
            onDay: onDay,
            repeatPassages: { [weak self] ids in
                guard let self else { return }
                self.navigator?.push(self.training(passageIds: ids))
            },
            report: { [weak self] in self?.openReport(from: Self.calendarDayKind) },
            restoredScrollY: scrollY
        )
    }

    /// The settings. A change of language or theme, a restored backup and a removal build the app
    /// again, so every screen shows the state as it is now; after Reset all it opens on the
    /// welcome, as a new install does.
    func settings(scrollY: CGFloat? = nil) -> Screen {
        let data = data
        weak var shown: SettingsScreen?
        let settings = SettingsScreen(
            kind: Self.settingsKind, theme: theme, clock: clock, strings: strings,
            loadSettings: { onLoaded in
                let loaded = OnMain(onLoaded)
                data.loadSettings { result in MainActor.assumeIsolated { loaded.value(result) } }
            },
            changeSettings: { change, onStored in
                let stored = OnMain(onStored)
                data.changeSettings(change) { result in MainActor.assumeIsolated { stored.value(result) } }
            },
            relook: relook,
            armReminders: { [strings] in Reminders.arm(data, strings: strings) },
            openTrainModes: { [weak self] in
                guard let self else { return }
                self.navigator?.push(self.trainModes())
            },
            openTags: { [weak self] in
                guard let self else { return }
                self.navigator?.push(self.tags())
            },
            openTranslation: { [weak self] in
                guard let self else { return }
                self.navigator?.push(self.translationDefault { shown?.translationChosen($0) })
            },
            openSignIn: { [weak self] in
                guard let self else { return }
                self.navigator?.push(self.signIn())
            },
            openUser: { [weak self] in
                guard let self else { return }
                self.navigator?.push(self.user())
            },
            accountNews: data.accountNews,
            loadAccount: Self.loadAccount(data),
            tries: tries(),
            openLog: { [weak self] in
                guard let self else { return }
                self.navigator?.push(self.log())
            },
            saveBackup: { onReady in
                let ready = OnMain(onReady)
                data.saveBackup { result in MainActor.assumeIsolated { ready.value(result) } }
            },
            restoreBackup: { file, onRestored in
                let restored = OnMain(onRestored)
                data.restoreBackup(file) { result in MainActor.assumeIsolated { restored.value(result) } }
            },
            addSwipeTag: { name, onStored in
                let stored = OnMain(onStored)
                data.addSwipeTag(name) { MainActor.assumeIsolated { stored.value() } }
            },
            sync: data.sync,
            openSyncQuestion: { [weak self] in
                self?.openSyncQuestion()
            },
            openSync: { [weak self] in
                guard let self else { return }
                self.navigator?.push(self.syncScreen())
            },
            turnStatistics: { on, onStored in
                let stored = OnMain(onStored)
                data.turnStatistics(on) { done in MainActor.assumeIsolated { stored.value(done) } }
            },
            reset: { [weak self] what, onDone in
                let done = OnMain { [weak self] (removed: Bool) in
                    if removed { if what == .all { self?.startAgain() } else { self?.relook() } }
                    onDone(removed)
                }
                data.resetPhone(what) { removed in MainActor.assumeIsolated { done.value(removed) } }
            },
            report: { [weak self] in self?.openReport(from: Self.settingsKind) },
            restoredScrollY: scrollY
        )
        shown = settings
        return settings
    }

    /// The sign-in form: a code that went out opens its form; a sign-in with Apple or Google goes
    /// back to where it was opened from.
    func signIn() -> Screen {
        let data = data
        weak var form: Screen?
        let screen = SignInScreen(
            kind: Self.signInKind, theme: theme, clock: clock, strings: strings,
            requestCode: Self.requestCode(data),
            openCode: { [weak self] email in
                // The answer takes a moment; the person may have gone elsewhere meanwhile.
                guard let self, let form, self.navigator?.top === form else { return }
                self.navigator?.push(self.emailCode(email))
            },
            logInWithApple: { onEnded in
                guard let window = form?.view().window else { return onEnded(.notOnPhone) }
                AppleSignIn(window: window).ask { answer in
                    switch answer {
                    case .token(let idToken, let code, let nonce):
                        let ended = OnMain(onEnded)
                        data.logInWithProvider(.apple, idToken: idToken, nonce: nonce.raw, authorizationCode: code) { result in
                            MainActor.assumeIsolated { ended.value(ProviderOutcome.of(result)) }
                        }
                    case .ended(let outcome): onEnded(outcome)
                    }
                }
            },
            logInWithGoogle: GoogleWebSignIn.iphoneClientId.isEmpty
                ? nil
                : { onEnded in
                    guard let window = form?.view().window else { return onEnded(.notOnPhone) }
                    GoogleSignIn(window: window).ask { answer in
                        switch answer {
                        case .code(let code, let signIn):
                            let ended = OnMain(onEnded)
                            data.logInWithGoogle(signIn, code: code) { outcome in MainActor.assumeIsolated { ended.value(outcome) } }
                        case .ended(let outcome): onEnded(outcome)
                        }
                    }
                },
            done: { [weak self] in
                guard let form, let navigator = self?.navigator, navigator.top === form, navigator.pop() else { return }
                self?.askSync()
            })
        form = screen
        return screen
    }

    /// After a sign-in: the question before the first sync, unless it was answered for this sign-in.
    private func askSync() {
        data.syncToAsk { ask in
            MainActor.assumeIsolated { [weak self] in
                if ask { self?.openSyncQuestion() }
            }
        }
    }

    /// Opens the question before the first sync, once it is known whose records the phone holds.
    private func openSyncQuestion() {
        let from = navigator?.top
        let opened = OnMain<(SyncQuestion) -> Void> { [weak self, weak from] asked in
            guard let self, let navigator = self.navigator, navigator.top === from else { return }
            navigator.push(self.syncQuestion(asked))
        }
        data.loadSyncQuestion { asked in MainActor.assumeIsolated { opened.value(asked) } }
    }

    /// The question before the first sync, as `asked` on this phone; any answer goes back to where it
    /// was opened from. Restored, it is the plain one, also with another account's records: a
    /// sync stops before sending such records, and the question is asked again.
    func syncQuestion(_ asked: SyncQuestion = SyncQuestion()) -> Screen {
        let data = data
        weak var question: Screen?
        let screen = SyncQuestionScreen(
            kind: Self.syncQuestionKind, theme: theme, clock: clock, strings: strings, asked: asked
        ) { [weak self] choice, records in
            // Someone else's language and look leave with their records, so the app is built again, its reminders too.
            data.chooseSync(choice, records) { MainActor.assumeIsolated { self?.relook() } }
            guard let question, let navigator = self?.navigator, navigator.top === question else { return }
            _ = navigator.pop()
        }
        question = screen
        return screen
    }

    /// How sync with the account stands; turning it off goes back to the settings.
    func syncScreen() -> Screen {
        let data = data
        weak var shown: Screen?
        let screen = SyncScreen(
            kind: Self.syncKind, theme: theme, clock: clock, strings: strings, sync: data.sync,
            turnOff: { [weak self] in
                data.chooseSync(.notNow)
                guard let shown, let navigator = self?.navigator, navigator.top === shown else { return }
                _ = navigator.pop()
            },
            report: { [weak self] in self?.openReport(from: Self.syncKind) })
        shown = screen
        return screen
    }

    /// The form for the code sent to `email`. A sign-in that works goes back past the sign-in form too.
    func emailCode(_ email: String) -> Screen {
        let data = data
        weak var form: Screen?
        let screen = EmailCodeScreen(
            kind: Self.emailCodeKind, theme: theme, clock: clock, strings: strings, email: email,
            logIn: { email, code, onResult in
                let done = OnMain(onResult)
                data.logInWithEmailCode(email, code) { result in MainActor.assumeIsolated { done.value(result) } }
            },
            requestCode: Self.requestCode(data),
            done: { [weak self] in
                guard let form, let navigator = self?.navigator, navigator.top === form, navigator.pop() else { return }
                if navigator.top.kind == Self.signInKind { _ = navigator.pop() }
                self?.askSync()
            })
        form = screen
        return screen
    }

    private static func requestCode(_ data: AppData) -> SignInScreen.RequestCode {
        { email, onResult in
            let done = OnMain(onResult)
            data.requestEmailCode(email) { result in MainActor.assumeIsolated { done.value(result) } }
        }
    }

    /// Opens the app as a new install does, every screen built again, after the phone's data is gone.
    private func startAgain() {
        navigator?.replace([welcome(opening: true)])
        relook()
    }

    private static func loadAccount(_ data: AppData) -> UserScreen.Load {
        { onLoaded in
            let loaded = OnMain(onLoaded)
            data.loadAccount { result in MainActor.assumeIsolated { loaded.value(result) } }
        }
    }

    /// The signed-in account, with its name to change, sign-out and delete; signed out, it goes back
    /// to where it was opened from.
    func user() -> Screen {
        let data = data
        weak var shown: Screen?
        let user = UserScreen(
            kind: Self.userKind, theme: theme, clock: clock, strings: strings,
            accountNews: data.accountNews,
            loadAccount: Self.loadAccount(data),
            rename: { name, onResult in
                let done = OnMain(onResult)
                data.renameAccount(name) { result in MainActor.assumeIsolated { done.value(result) } }
            },
            logOut: { onResult in
                let done = OnMain(onResult)
                data.logOut { result in MainActor.assumeIsolated { done.value(result) } }
            },
            deleteAccount: { wipePhone, onResult in
                let done = OnMain(onResult)
                data.deleteAccount(wipePhone: wipePhone) { result in MainActor.assumeIsolated { done.value(result) } }
            },
            left: { [weak self] phoneWiped in
                guard let self else { return }
                if phoneWiped { return startAgain() }
                if let shown, let navigator, navigator.top === shown { _ = navigator.pop() }
            },
            report: { [weak self] in self?.openReport(from: Self.userKind) }
        )
        shown = user
        return user
    }

    /// The translation new passages start in; `chosen` hears of a choice once it is stored.
    func translationDefault(scrollY: CGFloat? = nil, chosen: @escaping (String?) -> Void = { _ in }) -> Screen {
        let data = data
        return TranslationDefaultScreen(
            kind: Self.translationDefaultKind, theme: theme, clock: clock, strings: strings,
            translations: ShippedTranslations.inOrder(data.interfaceLanguage),
            loadSettings: { onLoaded in
                let loaded = OnMain(onLoaded)
                data.loadSettings { result in MainActor.assumeIsolated { loaded.value(result) } }
            },
            changeSettings: { change, onStored in
                let stored = OnMain(onStored)
                data.changeSettings(change) { result in MainActor.assumeIsolated { stored.value(result) } }
            },
            chosen: chosen,
            report: { [weak self] in self?.openReport(from: Self.translationDefaultKind) },
            restoredScrollY: scrollY
        )
    }

    /// The train modes: each one's passages, the one a session starts with, adding one, and each
    /// one's editor.
    func trainModes(scrollY: CGFloat? = nil) -> Screen {
        let data = data
        return TrainModesScreen(
            kind: Self.trainModesKind, theme: theme, clock: clock, strings: strings,
            loadPage: { onLoaded in
                let loaded = OnMain(onLoaded)
                data.loadTrainModes { result in MainActor.assumeIsolated { loaded.value(result) } }
            },
            chooseActive: { id, onStored in
                let stored = OnMain(onStored)
                data.chooseTrainMode(id) { MainActor.assumeIsolated { stored.value() } }
            },
            addMode: { name, onStored in
                let stored = OnMain(onStored)
                data.addTrainMode(name) { MainActor.assumeIsolated { stored.value() } }
            },
            openEditor: { [weak self] id in
                guard let self else { return }
                self.navigator?.push(self.trainModeEditor(id))
            },
            report: { [weak self] in self?.openReport(from: Self.trainModesKind) },
            restoredScrollY: scrollY
        )
    }

    /// One train mode's editor; a deleted mode goes back to where it was opened from.
    func trainModeEditor(_ id: String, scrollY: CGFloat? = nil) -> Screen {
        let data = data
        weak var shown: TrainModeEditorScreen?
        let editor = TrainModeEditorScreen(
            kind: Self.trainModeEditorKind, theme: theme, clock: clock, strings: strings, modeId: id,
            translations: ShippedTranslations.inOrder(data.interfaceLanguage),
            loadMode: { id, onLoaded in
                let loaded = OnMain(onLoaded)
                data.loadTrainMode(id) { result in MainActor.assumeIsolated { loaded.value(result) } }
            },
            saveMode: { opened, edited, onStored in
                let stored = OnMain(onStored)
                data.saveTrainMode(opened: opened, edited: edited) { MainActor.assumeIsolated { stored.value() } }
            },
            deleteMode: { mode, onDeleted in
                let deleted = OnMain(onDeleted)
                data.deleteTrainMode(mode) { done in MainActor.assumeIsolated { deleted.value(done) } }
            },
            leave: { [weak self] in
                guard let navigator = self?.navigator, let shown, navigator.top === shown else { return }
                _ = navigator.pop()
            },
            report: { [weak self] in self?.openReport(from: Self.trainModeEditorKind) },
            restoredScrollY: scrollY
        )
        shown = editor
        return editor
    }

    /// The tags, each opening its own screen.
    func tags(scrollY: CGFloat? = nil) -> Screen {
        let data = data
        return TagsScreen(
            kind: Self.tagsKind, theme: theme, clock: clock, strings: strings,
            loadPage: { onLoaded in
                let loaded = OnMain(onLoaded)
                data.loadTagPage { result in MainActor.assumeIsolated { loaded.value(result) } }
            },
            openTag: { [weak self] id in
                guard let self else { return }
                self.navigator?.push(self.tag(id))
            },
            report: { [weak self] in self?.openReport(from: Self.tagsKind) },
            restoredScrollY: scrollY
        )
    }

    /// One tag's screen; its train modes open their editor.
    func tag(_ id: String, scrollY: CGFloat? = nil) -> Screen {
        let data = data
        return TagScreen(
            kind: Self.tagKind, theme: theme, clock: clock, strings: strings, tagId: id,
            interfaceLanguage: data.interfaceLanguage,
            loadTag: { id, onLoaded in
                let loaded = OnMain(onLoaded)
                data.loadTagDetail(id) { result in MainActor.assumeIsolated { loaded.value(result) } }
            },
            setTagged: { tagId, passageId, on, onStored in
                let stored = OnMain(onStored)
                data.setPassageTagged(tagId, passageId, on: on) { MainActor.assumeIsolated { stored.value() } }
            },
            openMode: { [weak self] modeId in
                guard let self else { return }
                self.navigator?.push(self.trainModeEditor(modeId))
            },
            report: { [weak self] in self?.openReport(from: Self.tagKind) },
            restoredScrollY: scrollY
        )
    }

    /// The device log, from the developer group of settings.
    func log(scrollY: CGFloat? = nil) -> Screen {
        let data = data
        return LogScreen(
            kind: Self.logKind, theme: theme, clock: clock, strings: strings,
            version: AppVersion.build,
            loadEntries: { onLoaded in
                let loaded = OnMain(onLoaded)
                data.loadLog { result in MainActor.assumeIsolated { loaded.value(result) } }
            },
            clearEntries: { onCleared in
                let cleared = OnMain(onCleared)
                data.clearLog { MainActor.assumeIsolated { cleared.value() } }
            },
            report: { [weak self] in self?.openReport(from: Self.logKind) },
            restoredScrollY: scrollY
        )
    }

    /// The developer group's ways to open what a person seldom reaches: the celebrations, a
    /// different milestone on each open, the welcome, and the notes about the old app's data with
    /// a sample reason. The notes' buttons only go back: nothing is moved or marked as seen. The
    /// welcome is the real one: passages chosen from it are saved.
    private func tries() -> [Action] {
        [
            Action(label: strings("settings_try_home_celebration")) { [weak self] in
                guard let self else { return }
                self.navigator?.push(self.home(milestone: self.nextSample()))
            },
            Action(label: strings("settings_try_finish_celebration")) { [weak self] in
                guard let self else { return }
                self.navigator?.push(self.finish(sessionId: "", milestone: self.nextSample()))
            },
            Action(label: strings("settings_try_welcome")) { [weak self] in
                guard let self else { return }
                self.navigator?.push(self.welcome(opening: true))
            },
            Action(label: strings("settings_try_move_missed")) { [weak self] in
                guard let self else { return }
                self.navigator?.push(self.tryMoveMissed())
            },
            Action(label: strings("settings_try_copy_moved")) { [weak self] in
                guard let self else { return }
                self.navigator?.push(self.tryCopyMoved())
            },
            Action(label: strings("settings_try_sync_question")) { [weak self] in
                guard let self else { return }
                self.navigator?.push(self.trySyncQuestion())
            },
            Action(label: strings("settings_try_sync_question_other")) { [weak self] in
                guard let self else { return }
                self.navigator?.push(self.trySyncQuestion(Self.sampleOtherAccount))
            },
        ]
    }

    /// The question before the first sync, as it is asked, with `other` as a sample; any answer only goes back, nothing is stored.
    func trySyncQuestion(_ other: OtherAccount? = nil) -> Screen {
        SyncQuestionScreen(
            kind: other == nil ? Self.trySyncQuestionKind : Self.trySyncQuestionOtherKind, theme: theme, clock: clock, strings: strings,
            asked: SyncQuestion(other: other)
        ) { [weak self] _, _ in
            _ = self?.navigator?.back()
        }
    }

    private var samples = 0

    /// The next of `sampleMilestones`, round and round.
    private func nextSample() -> Milestone {
        defer { samples += 1 }
        return Self.sampleMilestones[samples % Self.sampleMilestones.count]
    }

    /// The report form over the screen of `from`'s kind, named in the report.
    func openReport(from: String) {
        navigator?.push(report(from: from))
    }

    /// The report form opened from `from`; `sent` builds it as its thank-you.
    func report(from: String, sent: Bool = false, withAccount: Bool = false) -> Screen {
        let data = data
        return ReportScreen(
            kind: Self.reportKind, theme: theme, clock: clock, strings: strings, from: from, sent: sent, withAccount: withAccount,
            accountNews: data.accountNews,
            loadAccount: Self.loadAccount(data),
            keep: { text, email, from, onKept in
                let kept = OnMain(onKept)
                data.keepReport(text, email: email, screen: from) { result in
                    MainActor.assumeIsolated {
                        if case .success = result { kept.value(true) } else { kept.value(false) }
                    }
                }
            },
            close: { [weak self] in _ = self?.navigator?.pop() }
        )
    }

    /// Today in the phone's time zone.
    private static func today() -> LocalDate { LocalDate.of(Storage.systemClock(), in: .current) }

    /// `translationId`, or the default translation when nil or not offered.
    private func orDefault(_ translationId: String?) -> String {
        if let translationId, PickerTranslations.offers(translationId, ShippedTranslations.all) {
            return translationId
        }
        return defaultTranslation()
    }

    /// The translation a new passage starts in.
    private func defaultTranslation() -> String {
        newPassageTranslation()
    }

    /// The screen `saved` describes, built again as it was left; nil for a kind this app does not know.
    func create(_ saved: SavedScreen) -> Screen? {
        switch saved.kind {
        case Self.moveMissedKind:
            moveMissed(reason: MoveMissedScreen.reason(saved.state), missedAgain: MoveMissedScreen.missedAgain(saved.state))
        case Self.copyMovedKind: copyMoved(copiedAt: CopyMovedScreen.copiedAt(saved.state), reason: CopyMovedScreen.reason(saved.state))
        case Self.tryMoveMissedKind: tryMoveMissed()
        case Self.tryCopyMovedKind: tryCopyMoved()
        case Self.trySyncQuestionKind: trySyncQuestion()
        case Self.trySyncQuestionOtherKind: trySyncQuestion(Self.sampleOtherAccount)
        case Self.welcomeKind: welcome()
        case Self.homeKind: home()
        case Self.reportKind:
            report(
                from: ReportScreen.from(saved.state), sent: ReportScreen.sent(saved.state),
                withAccount: ReportScreen.withAccount(saved.state))
        case Self.signInKind: signIn()
        case Self.syncQuestionKind: syncQuestion()
        case Self.syncKind: syncScreen()
        case Self.userKind: user()
        case Self.emailCodeKind: EmailCodeScreen.email(saved.state).map(emailCode)
        case Self.onboardingKind:
            onboarding(
                translationId: OnboardingScreen.translationId(saved.state),
                shownIds: OnboardingScreen.shownIds(saved.state),
                chosenIds: OnboardingScreen.chosenIds(saved.state),
                page: OnboardingScreen.page(saved.state),
                openedTopics: OnboardingScreen.openedTopics(saved.state),
                added: OnboardingScreen.added(saved.state),
                scrollY: OnboardingScreen.scrollY(saved.state)
            )
        case Self.suggestedKind:
            suggested(
                translationId: OnboardingScreen.translationId(saved.state),
                shownIds: OnboardingScreen.shownIds(saved.state),
                chosenIds: OnboardingScreen.chosenIds(saved.state),
                page: OnboardingScreen.page(saved.state),
                openedTopics: OnboardingScreen.openedTopics(saved.state),
                added: OnboardingScreen.added(saved.state),
                scrollY: OnboardingScreen.scrollY(saved.state)
            )
        case Self.addressPickerKind:
            addressPicker(translationId: AddressPickerScreen.translationId(saved.state), pick: AddressPickerScreen.pick(saved.state))
        case Self.passageListKind: passageList(scrollY: PassageListScreen.scrollY(saved.state))
        case Self.statsKind: stats(scrollY: StatsScreen.scrollY(saved.state))
        case Self.settingsKind: settings(scrollY: SettingsScreen.scrollY(saved.state))
        case Self.translationDefaultKind: translationDefault(scrollY: SettingsFrame.scrollY(saved.state))
        case Self.trainModesKind: trainModes(scrollY: SettingsFrame.scrollY(saved.state))
        case Self.tagsKind: tags(scrollY: SettingsFrame.scrollY(saved.state))
        case Self.logKind: log(scrollY: SettingsFrame.scrollY(saved.state))
        case Self.tagKind: TagScreen.tagId(saved.state).map { tag($0, scrollY: SettingsFrame.scrollY(saved.state)) }
        case Self.trainModeEditorKind:
            TrainModeEditorScreen.modeId(saved.state).map { trainModeEditor($0, scrollY: SettingsFrame.scrollY(saved.state)) }
        case Self.calendarKind:
            calendar(
                month: CalendarScreen.month(saved.state, now: YearMonth.of(Self.today())), scrollY: CalendarScreen.scrollY(saved.state))
        case Self.calendarDayKind: calendarDay(DayScreen.day(saved.state, today: Self.today()), scrollY: DayScreen.scrollY(saved.state))
        case Self.passageFiltersKind: passageFilters(scrollY: PassageFilterScreen.scrollY(saved.state))
        case Self.passageEditorKind:
            passageEditor(
                translationId: PassageEditorScreen.translationId(saved.state),
                address: PassageEditorScreen.address(saved.state),
                edited: PassageEditorScreen.edited(saved.state),
                tags: PassageEditorScreen.tags(saved.state),
                passageId: PassageEditorScreen.passageId(saved.state),
                level: PassageEditorScreen.level(saved.state),
                repeatEveryDays: PassageEditorScreen.repeatEveryDays(saved.state),
                scrollY: PassageEditorScreen.scrollY(saved.state)
            )
        case Self.trainingKind: training(passageIds: TrainingScreen.passageIds(saved.state), saved: TrainingScreen.saved(saved.state))
        case Self.finishKind:
            finish(
                sessionId: FinishScreen.sessionId(saved.state),
                declined: FinishScreen.declined(saved.state),
                scrollY: FinishScreen.scrollY(saved.state)
            )
        default: nil
        }
    }

    static let moveMissedKind = "move_missed"
    static let copyMovedKind = "copy_moved"
    static let tryMoveMissedKind = "try_move_missed"
    static let tryCopyMovedKind = "try_copy_moved"
    static let trySyncQuestionKind = "try_sync_question"
    static let trySyncQuestionOtherKind = "try_sync_question_other"
    static let welcomeKind = "welcome"
    static let homeKind = "home"
    static let reportKind = "report"
    static let onboardingKind = "onboarding"
    static let passageListKind = "passage_list"
    static let suggestedKind = "suggested"
    static let passageFiltersKind = "passage_filters"
    static let passageEditorKind = "passage_editor"
    static let addressPickerKind = "address_picker"
    static let trainingKind = "training"
    static let finishKind = "finish"
    static let statsKind = "stats"
    static let calendarKind = "calendar"
    static let calendarDayKind = "calendar_day"
    static let settingsKind = "settings"
    static let translationDefaultKind = "translation_default"
    static let trainModesKind = "train_modes"
    static let tagsKind = "tags"
    static let tagKind = "tag"
    static let trainModeEditorKind = "train_mode_editor"
    static let logKind = "log"
    static let signInKind = "sign_in"
    static let emailCodeKind = "email_code"
    static let syncQuestionKind = "sync_question"
    static let syncKind = "sync"
    static let userKind = "user"

    /// One milestone of each kind, short and long streaks.
    private static let sampleMilestones: [Milestone] = [
        .firstTraining, .streakDays(10), .streakMonths(1), .streakMonths(12),
        .versesLearned(100), .passagesLearned(20), .trainingHours(10), .repetitions(1000),
    ]

    private static let dayMs: Int64 = 24 * 60 * 60 * 1000
    /// The sample for the question with another account's passages: three changes that never reached it.
    private static let sampleOtherAccount = OtherAccount(unsynced: 3)
    private static let sampleReason = "IllegalStateException: a sample reason, from the developer group"
}
