package com.calmted.biblebyheart

import android.net.Uri
import android.os.Bundle
import android.util.Log
import com.calmted.biblebyheart.StartRoute.Route
import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.address.AddressPick
import com.calmted.biblebyheart.account.AccountResult
import com.calmted.biblebyheart.account.AccountNews
import com.calmted.biblebyheart.account.AccountSummary
import com.calmted.biblebyheart.account.GoogleOutcome
import com.calmted.biblebyheart.account.EmailCodeScreen
import com.calmted.biblebyheart.account.SignInScreen
import com.calmted.biblebyheart.settings.UserScreen
import com.calmted.biblebyheart.address.AddressPickerScreen
import com.calmted.biblebyheart.address.PickerTranslations
import com.calmted.biblebyheart.data.BookNameLanguage
import com.calmted.biblebyheart.data.LevelRange
import com.calmted.biblebyheart.data.LogEntry
import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.data.PassageFilter
import com.calmted.biblebyheart.data.PassageLevel
import com.calmted.biblebyheart.data.PassageOrder
import com.calmted.biblebyheart.data.Settings
import com.calmted.biblebyheart.data.Tag
import com.calmted.biblebyheart.data.TrainMode
import com.calmted.biblebyheart.feedback.ReportScreen
import com.calmted.biblebyheart.home.HomeScreen
import com.calmted.biblebyheart.home.HomeSummary
import com.calmted.biblebyheart.home.KeptMessages
import com.calmted.biblebyheart.oldapp.CopyMovedScreen
import com.calmted.biblebyheart.oldapp.MoveMissedScreen
import com.calmted.biblebyheart.onboarding.AddedPassage
import com.calmted.biblebyheart.onboarding.ChosenPassage
import com.calmted.biblebyheart.onboarding.OnboardingScreen
import com.calmted.biblebyheart.onboarding.PassagePicker
import com.calmted.biblebyheart.onboarding.WelcomePoint
import com.calmted.biblebyheart.onboarding.WelcomeSection
import com.calmted.biblebyheart.onboarding.WelcomeScreen
import com.calmted.biblebyheart.ui.AppLanguage
import com.calmted.biblebyheart.ui.art.CheckIcon
import com.calmted.biblebyheart.ui.art.CloseIcon
import com.calmted.biblebyheart.passages.EditedText
import com.calmted.biblebyheart.passages.PassageAbout
import com.calmted.biblebyheart.passages.PassageChange
import com.calmted.biblebyheart.passages.PassageEditorScreen
import com.calmted.biblebyheart.passages.PassageFilterScreen
import com.calmted.biblebyheart.passages.PassageJoin
import com.calmted.biblebyheart.passages.PassageListScreen
import com.calmted.biblebyheart.passages.SavedPassages
import com.calmted.biblebyheart.passages.TagChoice
import com.calmted.biblebyheart.settings.LogScreen
import com.calmted.biblebyheart.settings.PhoneReset
import com.calmted.biblebyheart.settings.SettingsPage
import com.calmted.biblebyheart.settings.SettingsScreen
import com.calmted.biblebyheart.settings.TrainModeEdit
import com.calmted.biblebyheart.settings.TrainModeEditorScreen
import com.calmted.biblebyheart.settings.TagDetail
import com.calmted.biblebyheart.settings.TagScreen
import com.calmted.biblebyheart.settings.TagsPage
import com.calmted.biblebyheart.settings.TagsScreen
import com.calmted.biblebyheart.settings.TrainModesPage
import com.calmted.biblebyheart.settings.TrainModesScreen
import com.calmted.biblebyheart.settings.TranslationDefaultScreen
import com.calmted.biblebyheart.share.SharedPassage
import com.calmted.biblebyheart.share.sharedOwnText
import com.calmted.biblebyheart.stats.CalendarDays
import com.calmted.biblebyheart.stats.CalendarScreen
import com.calmted.biblebyheart.stats.DayScreen
import com.calmted.biblebyheart.stats.DaySummary
import com.calmted.biblebyheart.stats.Milestone
import com.calmted.biblebyheart.stats.StatsScreen
import com.calmted.biblebyheart.stats.StatsSummary
import com.calmted.biblebyheart.sync.SyncChoice
import com.calmted.biblebyheart.sync.SyncDriver
import com.calmted.biblebyheart.sync.SyncQuestion
import com.calmted.biblebyheart.sync.SyncQuestionScreen
import com.calmted.biblebyheart.sync.OtherAccount
import com.calmted.biblebyheart.sync.OtherRecords
import com.calmted.biblebyheart.sync.SyncScreen
import java.time.LocalDate
import java.time.YearMonth
import com.calmted.biblebyheart.suggestions.SuggestionKey
import com.calmted.biblebyheart.suggestions.SuggestionText
import com.calmted.biblebyheart.suggestions.Suggestions
import com.calmted.biblebyheart.training.FinishScreen
import com.calmted.biblebyheart.training.FinishSummary
import com.calmted.biblebyheart.training.SavedTraining
import com.calmted.biblebyheart.training.TrainingPlan
import com.calmted.biblebyheart.training.TrainingResults
import com.calmted.biblebyheart.training.TrainingScreen
import com.calmted.biblebyheart.translations.OwnText
import com.calmted.biblebyheart.translations.ShippedTranslation
import com.calmted.biblebyheart.translations.Requests
import com.calmted.biblebyheart.translations.TextRequests
import com.calmted.biblebyheart.translations.TranslationNames
import com.calmted.biblebyheart.ui.Action
import com.calmted.biblebyheart.ui.kit.ScrollPosition
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.nav.Navigator
import com.calmted.biblebyheart.ui.nav.SavedStack
import com.calmted.biblebyheart.ui.nav.Screen
import com.calmted.biblebyheart.ui.theme.Theme

/**
 * The app's screens and the ways between them: each screen is built here, knows where its
 * actions lead, and is built again here from its kind when the stack is restored.
 *
 * A first start greets with the welcome, what the app is for and what it is not, which leads to
 * choosing passages or straight home. A start whose old app data could not be
 * moved says so first; one that moved only the old app's daily copy says from when it is. Onboarding hands over to a first training session with home below it.
 * A finished session hands over to its summary, which goes back to wherever the session was
 * started from.
 *
 * [findRoute] moves the old app data again and calls back on the main thread with what it found.
 * [copyNoteSeen] remembers that the person went on from the note about the old app's daily copy.
 * Onboarding offers [translations] in that order, starting from [defaultTranslation], asked each time it is built,
 * and the suggested passages [loadSuggestions] hands over, their text from [suggestionTexts] (the ESV's from [texts]);
 * [savePassages] saves the chosen ones and calls back on the main thread once they are saved.
 * Its "Add your own" goes through the address picker to the passage editor, which hands its
 * passage back to onboarding instead of saving it, so it is saved with the chosen ones.
 * The passage list's plus offers the suggestions again, in onboarding's picker without the passages
 * [loadPassages] hands over, or the address picker for a passage added by hand.
 * The address picker offers the same [translations] and own text after them, which the passage
 * editor names and numbers as [OwnText] says for [interfaceLanguage].
 * The passage editor offers the tags [loadTags] hands over, and [saveNewPassage] saves its passage
 * with its tags; for a saved passage [loadPassage] hands it over, [loadPassageAbout] what its history
 * tells, [saveChangedPassage] keeps its changes, the level picked and the repeat among them, and
 * [saveLevel] the level alone, picked before training it. All six call back on the main thread.
 * The passage list shows the saved passages [loadPassages] hands over, on the main thread, in the
 * order [chooseOrder] stores, without the passages the filter [chooseFilter] stores hides;
 * [showWholeText] stores whether a card shows its whole text, and [changePassage] a swipe's change
 * to a passage. All four call back on the main thread once stored. A filter chosen reaches the passage list below at once.
 * The bug on almost every screen opens the report form; [keepReport] keeps a report written there,
 * named by the screen it was opened from, and calls back on the main thread once it is kept.
 * Home shows what [loadHome] hands over, on the main thread, each time it comes into sight, and
 * Fedir's messages [loadHomeMessages] hands over, a closed one kept by [closeHomeMessage]; a
 * train mode chosen there is stored by [chooseTrainMode], which calls back on the main thread
 * once stored, and training opens after it. Training asks the tests [planTraining] hands over, on
 * the main thread, of one passage when it is given one, the saved session again when it is given
 * one, and [storeTraining] stores what it records.
 * A finished session's summary is what [loadFinish] hands over for its session, on the main thread;
 * the levels taken there are stored by [takeLevels], which calls back on the main thread once stored.
 * The stats screen shows what [loadStats] hands over, on the main thread, each time it comes into sight;
 * the calendar shows what [loadCalendar] hands over the same way, opening on the month of [today],
 * and a day of it what [loadDay] hands over for that day.
 * Settings show what [loadSettings] hands over, on the main thread; [changeSettings] stores a change
 * and calls back on the main thread, and [relook] builds the app again in a changed language or theme.
 * The translation new passages start in is chosen on a page of its own, which stores it through the same two.
 * The developer group of settings opens what a person seldom reaches, to try it: home and a finished
 * session celebrating a sample milestone, the welcome, and the notes about the old app's data.
 * The sign-in forms make their calls through [requestCode], [logInWithCode] and [logInWithGoogle], which call back on the main thread.
 * [theme] is asked only when a screen builds its view. [navigator] is set once, right after the navigator is made with one of these screens.
 */
class AppScreens(
    private val theme: () -> Theme,
    private val clock: FrameClock,
    private val findRoute: (onFound: (Result<Route>) -> Unit) -> Unit,
    private val copyNoteSeen: () -> Unit,
    private val translations: List<ShippedTranslation>,
    private val interfaceLanguage: BookNameLanguage,
    private val defaultTranslation: () -> String,
    private val loadSuggestions: (onLoaded: (Result<Suggestions>) -> Unit) -> Unit,
    private val texts: TextRequests,
    private val suggestionTexts: Requests<SuggestionKey, SuggestionText>,
    private val savePassages: (
        translationId: String, chosen: List<ChosenPassage>, added: List<AddedPassage>, onSaved: (Result<Unit>) -> Unit,
    ) -> Unit,
    private val loadTags: (onLoaded: (Result<List<Tag>>) -> Unit) -> Unit,
    private val saveNewPassage: (translationId: String, chosen: ChosenPassage, tags: TagChoice, onSaved: (Result<Unit>) -> Unit) -> Unit,
    private val loadPassage: (id: String, onLoaded: (Result<Passage?>) -> Unit) -> Unit,
    private val loadPassageAbout: (id: String, onLoaded: (Result<PassageAbout?>) -> Unit) -> Unit,
    private val saveChangedPassage: (
        id: String, opened: Passage, translationId: String, chosen: ChosenPassage, tags: TagChoice, level: PassageLevel?, repeatEveryDays: Int?,
        onSaved: (Result<Unit>) -> Unit,
    ) -> Unit,
    private val saveLevel: (id: String, level: PassageLevel, onSaved: (Result<Unit>) -> Unit) -> Unit,
    private val keepReport: (text: String, email: String?, screen: String, onKept: (Result<Unit>) -> Unit) -> Unit,
    private val loadPassages: (onLoaded: (Result<SavedPassages>) -> Unit) -> Unit,
    private val chooseOrder: (order: PassageOrder, onStored: () -> Unit) -> Unit,
    private val showWholeText: (id: String, whole: Boolean, onStored: () -> Unit) -> Unit,
    private val chooseFilter: (filter: PassageFilter, onStored: () -> Unit) -> Unit,
    private val changePassage: (id: String, change: PassageChange, onStored: () -> Unit) -> Unit,
    private val loadHome: (onLoaded: (Result<HomeSummary>) -> Unit) -> Unit,
    private val loadHomeMessages: (onLoaded: (KeptMessages) -> Unit) -> Unit,
    private val closeHomeMessage: (id: String) -> Unit,
    private val chooseTrainMode: (id: String, onStored: () -> Unit) -> Unit,
    private val loadTrainModes: (onLoaded: (Result<TrainModesPage>) -> Unit) -> Unit,
    private val addTrainMode: (name: String, onStored: () -> Unit) -> Unit,
    private val loadTrainMode: (id: String, onLoaded: (Result<TrainModeEdit.Loaded?>) -> Unit) -> Unit,
    private val saveTrainMode: (opened: TrainMode, edited: TrainMode, onStored: () -> Unit) -> Unit,
    private val deleteTrainMode: (TrainMode, onDeleted: (Boolean) -> Unit) -> Unit,
    private val planTraining: (passageIds: List<String>, saved: SavedTraining?, onPlanned: (Result<TrainingPlan.Session>) -> Unit) -> Unit,
    private val storeTraining: (TrainingResults) -> Unit,
    private val loadFinish: (sessionId: String, onLoaded: (Result<FinishSummary>) -> Unit) -> Unit,
    private val takeLevels: (passageIds: List<String>, onStored: () -> Unit) -> Unit,
    private val notifications: (allow: Boolean) -> Unit,
    private val loadStats: (onLoaded: (Result<StatsSummary>) -> Unit) -> Unit,
    private val loadCalendar: (onLoaded: (Result<CalendarDays>) -> Unit) -> Unit,
    private val loadDay: (day: LocalDate, onLoaded: (Result<DaySummary>) -> Unit) -> Unit,
    private val today: () -> LocalDate,
    private val loadSettings: (onLoaded: (Result<SettingsPage>) -> Unit) -> Unit,
    private val changeSettings: (change: (Settings) -> Settings, onStored: (Result<Settings>) -> Unit) -> Unit,
    private val relook: () -> Unit,
    private val loadLog: (onLoaded: (Result<List<LogEntry>>) -> Unit) -> Unit,
    private val clearLog: (onCleared: () -> Unit) -> Unit,
    private val saveBackup: (onReady: (Result<Uri>) -> Unit) -> Unit,
    private val pickBackup: (onPicked: (Uri?) -> Unit) -> Unit,
    private val restoreBackup: (uri: Uri, onRestored: (Result<Unit>) -> Unit) -> Unit,
    private val addSwipeTag: (name: String, onStored: () -> Unit) -> Unit,
    private val loadTagPage: (onLoaded: (Result<TagsPage>) -> Unit) -> Unit,
    private val loadTagDetail: (id: String, onLoaded: (Result<TagDetail?>) -> Unit) -> Unit,
    private val setPassageTagged: (tagId: String, passageId: String, on: Boolean, onStored: () -> Unit) -> Unit,
    private val requestCode: (email: String, onResult: (AccountResult<Unit>) -> Unit) -> Unit,
    private val logInWithCode: (email: String, code: String, onResult: (AccountResult<Unit>) -> Unit) -> Unit,
    private val logInWithGoogle: (onEnded: (GoogleOutcome) -> Unit) -> Unit,
    private val accountNews: AccountNews,
    private val loadAccount: (onLoaded: (Result<AccountSummary?>) -> Unit) -> Unit,
    private val renameAccount: (name: String, onResult: (AccountResult<Unit>) -> Unit) -> Unit,
    private val logOut: (onResult: (AccountResult<Unit>) -> Unit) -> Unit,
    private val deleteAccount: (wipePhone: Boolean, onResult: (AccountResult<Unit>) -> Unit) -> Unit,
    private val resetPhone: (what: PhoneReset, onDone: (done: Boolean) -> Unit) -> Unit,
    private val joinPassages: (firstId: String, otherId: String, onJoined: (Result<Passage?>) -> Unit) -> Unit,
    private val sync: SyncDriver,
    private val chooseSync: (SyncChoice, OtherRecords?, onGone: () -> Unit) -> Unit,
    private val syncToAsk: (onRead: (Boolean) -> Unit) -> Unit,
    private val loadSyncQuestion: (onRead: (SyncQuestion) -> Unit) -> Unit,
    private val turnStatistics: (on: Boolean, onStored: (Boolean) -> Unit) -> Unit,
) : SavedStack.Factory {
    lateinit var navigator: Navigator

    /** The first screen of a start that found [route]. */
    fun first(route: Route): Screen = when (route) {
        Route.Home -> home()
        Route.Onboarding -> welcome(opening = true)
        is Route.MoveMissed -> moveMissed(route.reason)
        is Route.MovedFromCopy -> copyMoved(route.copiedAt, route.reason)
    }

    /** Only the old app's daily copy was moved: a note naming its date, then home. */
    fun copyMoved(copiedAt: Long?, reason: String): Screen = CopyMovedScreen(
        COPY_MOVED, theme, clock, copiedAt, reason,
        next = {
            copyNoteSeen()
            navigator.replace(listOf(home()))
        },
    )

    /** Old app data that could not be moved: try again, report it, or go home for now. */
    fun moveMissed(reason: String, missedAgain: Boolean = false): Screen = MoveMissedScreen(
        MOVE_MISSED, theme, clock, reason, missedAgain,
        tryAgain = { onMissedAgain ->
            findRoute { found ->
                // A store that fails on a retry has moved nothing either: the screen stays.
                val route = found.getOrElse { Route.MoveMissed(StartRoute.reasonOf(it)) }
                if (route is Route.MoveMissed) onMissedAgain(route.reason) else navigator.replace(listOf(first(route)))
            }
        },
        later = { navigator.replace(listOf(home())) },
    )

    /** The welcome; with [opening] it plays its opening as it first shows. */
    fun welcome(opening: Boolean = false): Screen = WelcomeScreen(
        WELCOME, theme, clock, opening,
        title = R.string.welcome_title,
        intro = R.string.welcome_greeting,
        sections = listOf(
            WelcomeSection(
                R.string.welcome_for,
                listOf(
                    WelcomePoint(R.string.welcome_for_offline, CheckIcon::of),
                    WelcomePoint(R.string.welcome_for_gradual, CheckIcon::of),
                    WelcomePoint(R.string.welcome_for_daily, CheckIcon::of),
                ),
            ),
            WelcomeSection(
                R.string.welcome_not,
                listOf(
                    WelcomePoint(R.string.welcome_not_game, CloseIcon::of),
                    WelcomePoint(R.string.welcome_not_reader, CloseIcon::of),
                ),
            ),
        ),
        actions = listOf(
            Action(R.string.welcome_choose_passages) { navigator.push(onboarding()) },
            Action(R.string.welcome_go_home) { navigator.replace(listOf(home())) },
        ),
    )

    /**
     * Choosing what to learn, in the translation [translationId], or the default one when null;
     * [shownIds], [chosenIds], [page] and [openedTopics] are the recommendations in sight, the
     * passages chosen, the page in sight and the topics opened when it was left; [added] the
     * passages added by hand.
     */
    fun onboarding(
        translationId: String? = null,
        shownIds: List<String> = emptyList(),
        chosenIds: List<String> = emptyList(),
        page: Int = OnboardingScreen.FOR_YOU,
        openedTopics: List<String> = emptyList(),
        added: List<AddedPassage> = emptyList(),
    ): Screen = picker(ONBOARDING, translationId, shownIds, chosenIds, page, openedTopics, added)

    /** The passage picker of [kind]: onboarding, or the suggestions again once the person has passages. */
    private fun picker(
        kind: String,
        translationId: String?,
        shownIds: List<String>,
        chosenIds: List<String>,
        page: Int,
        openedTopics: List<String>,
        added: List<AddedPassage>,
        restoredScrollY: Int = 0,
    ): Screen {
        val adding = kind == SUGGESTED
        lateinit var picker: OnboardingScreen
        picker = OnboardingScreen(
            kind, theme, clock, translations, interfaceLanguage,
            translationId?.takeIf { id -> translations.any { it.id == id } } ?: defaultTranslation(),
            loadSuggestions,
            texts,
            suggestionTexts,
            save = savePassages,
            start = {
                if (!adding) {
                    navigator.replace(listOf(home(), training()))
                } else if (navigator.top === picker) {
                    // Saving takes a moment; the picker closes only if it is still where the person is.
                    val below = navigator.screens.dropLast(1)
                    if (below.lastOrNull()?.kind == PASSAGE_LIST) navigator.replace(below.dropLast(1) + passageList()) else navigator.pop()
                }
            },
            addOwn = { if (navigator.top === picker) navigator.push(addressPicker(picker.translationId)) },
            report = reportFrom(kind),
            shownIds = shownIds,
            chosenIds = chosenIds,
            page = page,
            openedTopics = openedTopics,
            added = added,
            adding = adding,
            restoredScrollY = restoredScrollY,
            loadHeld = if (adding) {
                { onLoaded ->
                    loadPassages { loaded ->
                        // Saving skips a passage saved already, so without the list nothing is added twice.
                        loaded.exceptionOrNull()?.let { Log.e(LOG_TAG, "Saved passages not loaded for the suggestions", it) }
                        onLoaded(loaded.getOrNull()?.passages.orEmpty().map { PassagePicker.Held(it.translationId, it.address) })
                    }
                }
            } else {
                { onLoaded -> onLoaded(emptyList()) }
            },
        )
        return picker
    }

    /** Home; with [milestone], celebrating it as if it were reached today, to try the celebration. */
    fun home(milestone: Milestone? = null): Screen = HomeScreen(
        HOME, theme, clock,
        if (milestone == null) loadHome else { onLoaded -> loadHome { onLoaded(it.map { s -> s.copy(milestone = milestone) }) } },
        AppLanguage.of(interfaceLanguage.code) ?: AppLanguage.ENGLISH,
        loadHomeMessages,
        closeHomeMessage,
        train = { modeId ->
            if (modeId == null) {
                navigator.push(training())
            } else {
                // Storing takes a moment; training opens only if home is still where the person is.
                chooseTrainMode(modeId) { if (navigator.top.kind == HOME) navigator.push(training()) }
            }
        },
        addPassages = { navigator.push(passageList()) },
        passages = { navigator.push(passageList()) },
        stats = { navigator.push(stats()) },
        openDay = { day -> if (navigator.top.kind == HOME) navigator.push(calendarDay(day)) },
        settings = { navigator.push(settings()) },
        report = reportFrom(HOME),
    )

    /** The passages, the ones of [levels] alone when given, the stored filter's other settings kept. */
    fun passageList(levels: LevelRange? = null): Screen = PassageListScreen(
        PASSAGE_LIST, theme, clock, loadPassages, chooseOrder, showWholeText, changePassage,
        open = { id -> navigator.push(passageEditor(passageId = id)) },
        filters = { navigator.push(passageFilters()) },
        suggested = { navigator.push(suggested()) },
        byHand = { navigator.push(addressPicker()) },
        report = reportFrom(PASSAGE_LIST),
        levels = levels,
    )

    /**
     * The suggestions again, to add more passages: onboarding's picker without the passages saved
     * already, restored from the same values. Once the chosen ones are saved, the passage list below
     * is built again, so it shows them.
     */
    fun suggested(
        translationId: String? = null,
        shownIds: List<String> = emptyList(),
        chosenIds: List<String> = emptyList(),
        page: Int = OnboardingScreen.FOR_YOU,
        openedTopics: List<String> = emptyList(),
        added: List<AddedPassage> = emptyList(),
    ): Screen = picker(SUGGESTED, translationId, shownIds, chosenIds, page, openedTopics, added)

    fun passageFilters(restoredScrollY: Int = 0): Screen = PassageFilterScreen(
        PASSAGE_FILTERS, theme, clock, loadPassages, chooseFilter,
        changed = { filter -> navigator.screens.filterIsInstance<PassageListScreen>().forEach { it.filterBy(filter) } },
        shown = { navigator.screens.filterIsInstance<PassageListScreen>().lastOrNull()?.knownFilter },
        report = reportFrom(PASSAGE_FILTERS),
        restoredScrollY = restoredScrollY,
    )

    /**
     * A new passage at [address] in the translation [translationId] or own text, or the default
     * translation when null or not offered, with its text as [edited] by hand and the tags [tags]. The address and the
     * translation open the address picker at the address; once the passage is added, the passage list below is built
     * again, so it shows it.
     *
     * With [passageId], the saved passage opens in it instead, or the changes made to it, when the
     * other values are given; Save keeps them, and the passage list below is built again likewise, as it is once an archived passage is deleted there.
     */
    fun passageEditor(
        translationId: String? = null,
        address: Address? = null,
        edited: EditedText = EditedText(),
        tags: TagChoice = TagChoice(),
        passageId: String? = null,
        level: PassageLevel? = null,
        repeatEveryDays: Int? = null,
        restoredScrollY: Int = 0,
    ): Screen {
        lateinit var editor: Screen
        editor = PassageEditorScreen(
            PASSAGE_EDITOR, theme, clock, interfaceLanguage,
            orDefault(translationId),
            address,
            edited,
            tags,
            texts,
            loadTags,
            changeAddress = { id, at -> navigator.push(addressPicker(id, at?.let(AddressPick::of) ?: AddressPick())) },
            save = if (passageId == null) {
                { _, id, chosen, chosenTags, _, _, onSaved ->
                    // Asked when saving, as the stack is only there once it is restored.
                    val below = navigator.screens.let { it.getOrNull(it.indexOf(editor) - 1) } as? OnboardingScreen
                    if (below != null) {
                        below.add(AddedPassage(id, chosen, chosenTags))
                        onSaved(Result.success(Unit))
                    } else {
                        saveNewPassage(id, chosen, chosenTags, onSaved)
                    }
                }
            } else {
                { opened, id, chosen, chosenTags, picked, repeat, onSaved ->
                    if (opened == null) onSaved(Result.failure(IllegalStateException("the passage is not read yet")))
                    else saveChangedPassage(passageId, opened, id, chosen, chosenTags, picked, repeat, onSaved)
                }
            },
            // Saving or deleting takes a moment; the editor closes only if it is still where the person is.
            done = {
                if (navigator.top === editor) {
                    val below = navigator.screens.dropLast(1)
                    if (below.lastOrNull()?.kind == PASSAGE_LIST) navigator.replace(below.dropLast(1) + passageList()) else navigator.pop()
                }
            },
            report = reportFrom(PASSAGE_EDITOR),
            passageId = passageId,
            level = level,
            repeatEveryDays = repeatEveryDays,
            load = { onLoaded -> passageId?.let { loadPassage(it, onLoaded) } },
            loadAbout = { onLoaded -> passageId?.let { loadPassageAbout(it, onLoaded) } },
            // Keeping a level takes a moment; training opens only if the editor is still where the person is.
            train = { if (navigator.top === editor) navigator.push(training(listOfNotNull(passageId))) },
            saveLevel = { picked, onSaved -> passageId?.let { saveLevel(it, picked, onSaved) } },
            leave = { if (navigator.top === editor) navigator.pop() },
            delete = { onDeleted -> passageId?.let { id -> changePassage(id, PassageChange.Removed, onDeleted) } },
            loadJoinChoices = { onLoaded -> passageId?.let { id -> loadPassages { loaded -> onLoaded(loaded.map { PassageJoin.choices(id, it.passages) }) } } },
            join = { otherId, onJoined ->
                passageId?.let { id ->
                    joinPassages(id, otherId) { result ->
                        onJoined(result)
                        val joined = result.getOrNull()
                        if (joined != null && navigator.top === editor) {
                            val below = navigator.screens.dropLast(1)
                            val shown = if (below.lastOrNull()?.kind == PASSAGE_LIST) below.dropLast(1) + passageList() else below
                            navigator.replace(shown + passageEditor(passageId = joined.id))
                        }
                    }
                }
            },
            restoredScrollY = restoredScrollY,
        )
        return editor
    }

    /**
     * The passage editor a share opens: the address and verse [shared] read, in the translation it
     * named or the default one, with the verse as the person's own text where the translation keeps one.
     */
    fun sharedPassage(shared: SharedPassage): Screen {
        val id = orDefault(shared.translationId)
        return passageEditor(id, shared.address, EditedText(own = sharedOwnText(id, shared.passageText)))
    }

    /**
     * Picking an address in the translation [translationId] or own text, or the default translation
     * when null or not offered, from [pick], or from the books when it does not fit that translation. A picked
     * address goes back to the passage editor right below the picker; with none there, the picker
     * becomes a new passage's editor, its field open at once for own text.
     */
    fun addressPicker(translationId: String? = null, pick: AddressPick = AddressPick()): Screen {
        val id = orDefault(translationId)
        return AddressPickerScreen(
            ADDRESS_PICKER, theme, clock, translations, interfaceLanguage, id,
            pick.takeIf { it.fits(OwnText.numbering(id, interfaceLanguage)) } ?: AddressPick(),
            picked = { pickedId, address ->
                val editor = navigator.screens.dropLast(1).lastOrNull() as? PassageEditorScreen
                if (editor != null) {
                    editor.pick(pickedId, address)
                    navigator.pop()
                } else {
                    // Own text is typed: the field opens empty.
                    val edited = EditedText(editing = TranslationNames.typed(pickedId))
                    navigator.replace(navigator.screens.dropLast(1) + passageEditor(pickedId, address, edited))
                }
            },
            fallback = defaultTranslation(),
            report = reportFrom(ADDRESS_PICKER),
        )
    }

    /** [translationId], or the default translation when null or not offered. */
    private fun orDefault(translationId: String?): String =
        translationId?.takeIf { PickerTranslations.offers(it, translations) } ?: defaultTranslation()

    /**
     * A training session, of the passages [passageIds] alone when any are given, or the [saved] one
     * again where it stood; once it is done
     * its summary takes its place, and Leave goes back to where it was started.
     */
    fun training(passageIds: List<String> = emptyList(), saved: SavedTraining? = null): Screen {
        lateinit var training: Screen
        training = TrainingScreen(
            TRAINING, theme, clock, interfaceLanguage, passageIds, saved,
            plan = { onPlanned -> planTraining(passageIds, saved, onPlanned) },
            finished = { sessionId -> if (navigator.top === training) navigator.replace(navigator.screens.dropLast(1) + finish(sessionId)) },
            leave = { if (navigator.top === training) navigator.pop() },
            store = storeTraining,
            report = reportFrom(TRAINING),
        )
        return training
    }

    /**
     * The summary of the training session [sessionId]; Continue goes back to where the session was
     * started, and a trained passage opens in the passage editor. Repeat takes its place with a
     * short session of the passages worth repeating. [declined] once Not yet was chosen for the
     * levels it offered. With [milestone], it is celebrated as if the session had reached it, to try the celebration.
     */
    fun finish(sessionId: String, declined: Boolean = false, milestone: Milestone? = null, restoredScrollY: Int = 0): Screen {
        lateinit var finish: Screen
        finish = FinishScreen(
            FINISH, theme, clock, sessionId, declined,
            load = { onLoaded ->
                loadFinish(sessionId) { loaded -> onLoaded(if (milestone == null) loaded else loaded.map { it.copy(milestone = milestone) }) }
            },
            continueOn = { navigator.back() },
            repeat = { ids -> if (navigator.top === finish) navigator.replace(navigator.screens.dropLast(1) + training(ids)) },
            open = { id -> navigator.push(passageEditor(passageId = id)) },
            takeLevels = takeLevels,
            chooseTarget = { target, onStored -> changeSettings({ it.copy(levelTarget = target) }) { onStored() } },
            notifications = notifications,
            report = reportFrom(FINISH),
            restoredScrollY = restoredScrollY,
        )
        return finish
    }

    fun stats(restoredScrollY: Int = 0): Screen = StatsScreen(
        STATS, theme, clock, loadStats,
        calendar = { navigator.push(calendar()) },
        openLevel = { level -> navigator.push(passageList(LevelRange(level, level))) },
        repeat = { ids -> navigator.push(training(ids)) },
        report = reportFrom(STATS),
        sync = sync,
        restoredScrollY = restoredScrollY,
    )

    /** The calendar of days trained, on [month]; a trained day opens its statistics, and the calendar follows the days turned there. */
    fun calendar(month: YearMonth = YearMonth.from(today()), restoredScrollY: Int = 0): Screen {
        lateinit var calendar: CalendarScreen
        calendar = CalendarScreen(
            CALENDAR, theme, clock, month, loadCalendar,
            openDay = { day ->
                if (navigator.top === calendar) navigator.push(calendarDay(day, onDay = { calendar.turnTo(YearMonth.from(it)) }))
            },
            report = reportFrom(CALENDAR),
            restoredScrollY = restoredScrollY,
        )
        return calendar
    }

    /** The statistics of [day]; [onDay] hears of each day turned to. */
    fun calendarDay(day: LocalDate = today(), onDay: (LocalDate) -> Unit = {}, restoredScrollY: Int = 0): Screen = DayScreen(
        CALENDAR_DAY, theme, clock, day, loadDay, onDay,
        repeat = { ids -> navigator.push(training(ids)) },
        report = reportFrom(CALENDAR_DAY),
        restoredScrollY = restoredScrollY,
    )

    /** The signed-in account, with its name to change, sign-out and delete; signed out, it goes back to where it was opened from. */
    fun user(): Screen {
        lateinit var user: Screen
        user = UserScreen(
            USER, theme, clock, accountNews, loadAccount, renameAccount, logOut, deleteAccount,
            left = { phoneWiped ->
                if (phoneWiped) startAgain() else if (navigator.top === user) navigator.pop()
            },
        )
        return user
    }

    /** Opens the app as a new install does, every screen built again, after the phone's data is gone. */
    private fun startAgain() {
        navigator.replace(listOf(welcome(opening = true)))
        relook()
    }

    fun settings(restoredScrollY: Int = 0): Screen {
        lateinit var screen: SettingsScreen
        screen = SettingsScreen(
            SETTINGS, theme, clock, loadSettings, changeSettings, relook,
            openTrainModes = { navigator.push(trainModes()) },
            openTags = { navigator.push(tags()) },
            openTranslation = { navigator.push(translationDefault { screen.translationChosen(it) }) },
            openSignIn = { navigator.push(signIn()) },
            openUser = { navigator.push(user()) },
            accountNews = accountNews,
            loadAccount = loadAccount,
            tries = tries(),
            openLog = { navigator.push(log()) },
            saveBackup = saveBackup,
            pickBackup = pickBackup,
            restoreBackup = restoreBackup,
            addSwipeTag = addSwipeTag,
            sync = sync,
            openSyncQuestion = { openSyncQuestion() },
            openSync = { navigator.push(syncScreen()) },
            turnStatistics = turnStatistics,
            // Every screen shows the state as it is now: the app is built again, and after Reset all
            // it opens on the welcome as a new install does.
            reset = { what, onDone ->
                resetPhone(what) { done ->
                    if (done) if (what == PhoneReset.ALL) startAgain() else relook()
                    onDone(done)
                }
            },
            report = reportFrom(SETTINGS),
            restoredScrollY = restoredScrollY,
        )
        return screen
    }

    /**
     * The train modes: each one's passages, the one a session starts with, adding one, and each
     * one's editor, which calls the list back to show what it changed.
     */
    fun trainModes(restoredScrollY: Int = 0): Screen {
        lateinit var screen: TrainModesScreen
        screen = TrainModesScreen(
            TRAIN_MODES, theme, clock, loadTrainModes, chooseTrainMode, addTrainMode,
            openEditor = { id -> navigator.push(trainModeEditor(id) { screen.reload() }) },
            restoredScrollY = restoredScrollY,
        )
        return screen
    }

    /** One train mode's editor; [changed] hears of each change once stored. */
    fun tags(restoredScrollY: Int = 0): Screen = TagsScreen(
        TAGS, theme, clock, loadTagPage,
        openTag = { id -> navigator.push(tag(id)) },
        restoredScrollY = restoredScrollY,
    )

    /** One tag's screen; its train modes open their editor. */
    fun tag(id: String, restoredScrollY: Int = 0): Screen = TagScreen(
        TAG, theme, clock, id, interfaceLanguage, loadTagDetail, setPassageTagged,
        openMode = { modeId -> navigator.push(trainModeEditor(modeId) { }) },
        restoredScrollY = restoredScrollY,
    )

    fun trainModeEditor(id: String, restoredScrollY: Int = 0, changed: () -> Unit = {}): Screen = TrainModeEditorScreen(
        TRAIN_MODE_EDITOR, theme, clock, id, translations, loadTrainMode, saveTrainMode, deleteTrainMode,
        changed = changed,
        leave = { navigator.back() },
        restoredScrollY = restoredScrollY,
    )

    /** The translation new passages start in; [chosen] hears of a choice once stored. */
    fun translationDefault(restoredScrollY: Int = 0, chosen: (String?) -> Unit = {}): Screen = TranslationDefaultScreen(
        TRANSLATION_DEFAULT, theme, clock, translations, loadSettings, changeSettings, chosen, restoredScrollY,
    )

    /** The sign-in form: a code that went out opens its form; a sign-in with Google goes back to where it was opened from. */
    fun signIn(): Screen {
        lateinit var form: Screen
        form = SignInScreen(
            SIGN_IN, theme, clock, requestCode, logInWithGoogle,
            // The answer takes a moment; the person may have gone elsewhere meanwhile.
            openCode = { email -> if (navigator.top === form) navigator.push(emailCode(email)) },
            done = { if (navigator.top === form && navigator.pop()) askSync() },
        )
        return form
    }

    /** After a sign-in: the question before the first sync, unless it was answered for this sign-in. */
    private fun askSync() {
        syncToAsk { ask -> if (ask) openSyncQuestion() }
    }

    /** Opens the question before the first sync, once it is known whose records the phone holds. */
    private fun openSyncQuestion() {
        val from = navigator.top
        loadSyncQuestion { asked -> if (navigator.top === from) navigator.push(syncQuestion(asked)) }
    }

    /**
     * The question before the first sync, as [asked] on this phone; any answer goes back to where it
     * was opened from. Restored, it is the plain one, also with another account's records: a
     * sync stops before sending such records, and the question is asked again.
     */
    fun syncQuestion(asked: SyncQuestion = SyncQuestion()): Screen {
        lateinit var question: Screen
        question = SyncQuestionScreen(SYNC_QUESTION, theme, clock, asked) { choice, records ->
            // Someone else's language and look leave with their records, so the app is built again.
            chooseSync(choice, records, relook)
            if (navigator.top === question) navigator.pop()
        }
        return question
    }

    /** How sync with the account stands; turning it off goes back to the settings. */
    fun syncScreen(): Screen {
        lateinit var shown: Screen
        shown = SyncScreen(
            SYNC, theme, clock, sync,
            turnOff = {
                chooseSync(SyncChoice.NOT_NOW, null) {}
                if (navigator.top === shown) navigator.pop()
            },
            report = reportFrom(SYNC),
        )
        return shown
    }

    /** The form for the code sent to [email]; a sign-in that works goes back past the sign-in form too. */
    fun emailCode(email: String): Screen {
        lateinit var form: Screen
        form = EmailCodeScreen(
            EMAIL_CODE, theme, clock, email, logInWithCode, requestCode,
            done = { if (navigator.top === form && navigator.pop() && navigator.pop()) askSync() },
        )
        return form
    }

    /**
     * The report form, opened from the screen of kind [from]; [sent] once the report is kept,
     * [withAccount] with the account's email ticked for a reply.
     */
    fun report(from: String, sent: Boolean = false, withAccount: Boolean = false, restoredScrollY: Int = 0): Screen = ReportScreen(
        REPORT, theme, clock, from, sent, withAccount, keepReport, accountNews, loadAccount,
        close = { navigator.back() },
        restoredScrollY = restoredScrollY,
    )

    /** Opens the report form from the screen of kind [from]. */
    private fun reportFrom(from: String): () -> Unit = { navigator.push(report(from)) }

    /** The device log, from the developer group of settings; [clearEntries] empties it. */
    fun log(restoredScrollY: Int = 0): Screen = LogScreen(LOG, theme, clock, loadLog, clearLog, restoredScrollY)

    /**
     * The developer group's ways to open what a person seldom reaches: the celebrations, a
     * different milestone on each open, the welcome, and the notes about the old app's data with
     * a sample reason. The notes' buttons only go back: nothing is moved or marked as seen. The
     * welcome is the real one: passages chosen from it are saved.
     */
    private fun tries(): List<Action> = listOf(
        Action(R.string.settings_try_home_celebration) { navigator.push(home(nextSample())) },
        Action(R.string.settings_try_finish_celebration) { navigator.push(finish("", milestone = nextSample())) },
        Action(R.string.settings_try_welcome) { navigator.push(welcome(opening = true)) },
        Action(R.string.settings_try_move_missed) { navigator.push(tryMoveMissed()) },
        Action(R.string.settings_try_copy_moved) { navigator.push(tryCopyMoved()) },
        Action(R.string.settings_try_sync_question) { navigator.push(trySyncQuestion()) },
        Action(R.string.settings_try_sync_question_other) { navigator.push(trySyncQuestion(SAMPLE_OTHER_ACCOUNT)) },
    )

    /** The question before the first sync, as it is asked, with [other] as a sample; any answer only goes back, nothing is stored. */
    fun trySyncQuestion(other: OtherAccount? = null): Screen =
        SyncQuestionScreen(if (other == null) TRY_SYNC_QUESTION else TRY_SYNC_QUESTION_OTHER, theme, clock, SyncQuestion(other)) { _, _ -> navigator.back() }

    /** The note about old data not moved, with a sample reason; its buttons only go back. */
    fun tryMoveMissed(): Screen = MoveMissedScreen(
        TRY_MOVE_MISSED, theme, clock, SAMPLE_REASON, false,
        tryAgain = { onMissedAgain -> onMissedAgain(SAMPLE_REASON) },
        later = { navigator.back() },
    )

    /** The note about old data from the daily copy, of yesterday, with a sample reason; Continue only goes back. */
    fun tryCopyMoved(): Screen =
        CopyMovedScreen(TRY_COPY_MOVED, theme, clock, System.currentTimeMillis() - DAY_MS, SAMPLE_REASON, next = { navigator.back() })

    private var samples = 0

    /** The next of [SAMPLE_MILESTONES], round and round. */
    private fun nextSample(): Milestone = SAMPLE_MILESTONES[samples++ % SAMPLE_MILESTONES.size]

    /**
     * Only a few screens save anything: the missed move its reason and whether a try missed
     * again, the copy note its date and reason, onboarding and the suggestions again their translation and passages, the address
     * picker its translation and pick, the passage editor its passage, translation and address, the train mode editor its mode, the report form where it was opened from, whether it
     * was sent and whether the email field is shown, the finish screen its session and whether Not yet was chosen, the calendar its month and its day screen the day, training its passages and where its session stands, the settings, the log, the train modes, a train mode's editor, the translation default, the stats, the passage filter, the calendar and its day screen, the finish screen, the report form, the passage editor, onboarding and the suggestions their scroll position. The others are built again from their kind alone.
     */
    override fun create(kind: String, state: Bundle): Screen? = when (kind) {
        MOVE_MISSED -> moveMissed(MoveMissedScreen.reason(state), MoveMissedScreen.missedAgain(state))
        COPY_MOVED -> copyMoved(CopyMovedScreen.copiedAt(state), CopyMovedScreen.reason(state))
        REPORT -> report(ReportScreen.from(state), ReportScreen.sent(state), ReportScreen.withAccount(state), ScrollPosition.savedY(state))
        ADDRESS_PICKER -> addressPicker(AddressPickerScreen.translationId(state), AddressPickerScreen.pick(state))
        PASSAGE_EDITOR -> passageEditor(
            PassageEditorScreen.translationId(state), PassageEditorScreen.address(state), PassageEditorScreen.edited(state),
            PassageEditorScreen.tags(state), PassageEditorScreen.passageId(state), PassageEditorScreen.level(state),
            PassageEditorScreen.repeatEveryDays(state), ScrollPosition.savedY(state),
        )
        ONBOARDING, SUGGESTED -> picker(
            kind, OnboardingScreen.translationId(state), OnboardingScreen.shownIds(state), OnboardingScreen.chosenIds(state),
            OnboardingScreen.page(state), OnboardingScreen.openedTopics(state), OnboardingScreen.added(state),
            ScrollPosition.savedY(state),
        )
        TRAINING -> training(TrainingScreen.passageIds(state), TrainingScreen.saved(state))
        FINISH -> finish(FinishScreen.sessionId(state), FinishScreen.declined(state), restoredScrollY = ScrollPosition.savedY(state))
        STATS -> stats(ScrollPosition.savedY(state))
        PASSAGE_FILTERS -> passageFilters(ScrollPosition.savedY(state))
        CALENDAR -> calendar(CalendarScreen.month(state, YearMonth.from(today())), ScrollPosition.savedY(state))
        CALENDAR_DAY -> calendarDay(DayScreen.day(state, today()), restoredScrollY = ScrollPosition.savedY(state))
        TRAIN_MODE_EDITOR -> TrainModeEditorScreen.modeId(state)?.let { trainModeEditor(it, restoredScrollY = ScrollPosition.savedY(state)) }
        SETTINGS -> settings(ScrollPosition.savedY(state))
        TRANSLATION_DEFAULT -> translationDefault(restoredScrollY = ScrollPosition.savedY(state))
        TRAIN_MODES -> trainModes(ScrollPosition.savedY(state))
        TAGS -> tags(ScrollPosition.savedY(state))
        TAG -> TagScreen.tagIdOf(state)?.let { tag(it, ScrollPosition.savedY(state)) }
        LOG -> log(ScrollPosition.savedY(state))
        EMAIL_CODE -> EmailCodeScreen.emailOf(state)?.let(::emailCode)
        else -> screen(kind)
    }

    /** A new screen of [kind]; null for a kind this app does not know. */
    fun screen(kind: String): Screen? = when (kind) {
        MOVE_MISSED -> moveMissed("")
        COPY_MOVED -> copyMoved(null, "")
        WELCOME -> welcome()
        ONBOARDING -> onboarding()
        SUGGESTED -> suggested()
        HOME -> home()
        PASSAGE_LIST -> passageList()
        PASSAGE_FILTERS -> passageFilters()
        ADDRESS_PICKER -> addressPicker()
        PASSAGE_EDITOR -> passageEditor()
        TRAINING -> training()
        FINISH -> finish("")
        STATS -> stats()
        CALENDAR -> calendar()
        CALENDAR_DAY -> calendarDay()
        SETTINGS -> settings()
        TRANSLATION_DEFAULT -> translationDefault()
        TRAIN_MODES -> trainModes()
        TAGS -> tags()
        LOG -> log()
        REPORT -> report(HOME)
        TRY_MOVE_MISSED -> tryMoveMissed()
        TRY_COPY_MOVED -> tryCopyMoved()
        TRY_SYNC_QUESTION -> trySyncQuestion()
        TRY_SYNC_QUESTION_OTHER -> trySyncQuestion(SAMPLE_OTHER_ACCOUNT)
        SIGN_IN -> signIn()
        USER -> user()
        SYNC_QUESTION -> syncQuestion()
        SYNC -> syncScreen()
        else -> null
    }

    companion object {
        const val MOVE_MISSED = "move_missed"
        const val COPY_MOVED = "copy_moved"
        const val WELCOME = "welcome"
        const val ONBOARDING = "onboarding"
        const val SUGGESTED = "suggested"
        const val HOME = "home"
        const val PASSAGE_LIST = "passage_list"
        const val PASSAGE_FILTERS = "passage_filters"
        const val ADDRESS_PICKER = "address_picker"
        const val PASSAGE_EDITOR = "passage_editor"
        const val TRAINING = "training"
        const val FINISH = "finish"
        const val STATS = "stats"
        const val CALENDAR = "calendar"
        const val CALENDAR_DAY = "calendar_day"
        const val SETTINGS = "settings"
        const val USER = "user"
        const val TRANSLATION_DEFAULT = "translation_default"
        const val TRAIN_MODES = "train_modes"
        const val TAGS = "tags"
        const val TAG = "tag"
        const val TRAIN_MODE_EDITOR = "train_mode_editor"
        const val LOG = "log"
        const val REPORT = "report"
        const val TRY_MOVE_MISSED = "try_move_missed"
        const val TRY_COPY_MOVED = "try_copy_moved"
        const val TRY_SYNC_QUESTION = "try_sync_question"
        const val TRY_SYNC_QUESTION_OTHER = "try_sync_question_other"
        const val SIGN_IN = "sign_in"
        const val EMAIL_CODE = "email_code"
        const val SYNC_QUESTION = "sync_question"
        const val SYNC = "sync"
        private const val LOG_TAG = "AppScreens"
        private const val DAY_MS = 24 * 60 * 60 * 1000L

        /** A reason as a failed move gives one: technical, never translated. */
        private const val SAMPLE_REASON = "IllegalStateException: a sample reason, from the developer group"

        /** The sample for the question with another account's passages: three changes that never reached it. */
        private val SAMPLE_OTHER_ACCOUNT = OtherAccount(unsynced = 3)

        /** One milestone of each kind, short and long streaks. */
        private val SAMPLE_MILESTONES = listOf(
            Milestone.FirstTraining,
            Milestone.StreakDays(10),
            Milestone.StreakMonths(1),
            Milestone.StreakMonths(12),
            Milestone.VersesLearned(100),
            Milestone.PassagesLearned(20),
            Milestone.TrainingHours(10),
            Milestone.Repetitions(1000),
        )
    }
}
