package com.calmted.biblebyheart

import com.calmted.biblebyheart.account.AccountNews
import com.calmted.biblebyheart.StartRoute.Route
import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.address.AddressPick
import com.calmted.biblebyheart.address.AddressPickerScreen
import com.calmted.biblebyheart.data.BookNameLanguage
import com.calmted.biblebyheart.data.LevelRange
import com.calmted.biblebyheart.data.LevelTarget
import com.calmted.biblebyheart.data.PassageFilter
import com.calmted.biblebyheart.data.PassageLevel
import com.calmted.biblebyheart.data.Settings
import com.calmted.biblebyheart.feedback.Report
import com.calmted.biblebyheart.feedback.ReportScreen
import com.calmted.biblebyheart.home.HomeScreen
import com.calmted.biblebyheart.home.HomeSummary
import com.calmted.biblebyheart.home.HomeTrainMode
import com.calmted.biblebyheart.oldapp.CopyMovedScreen
import com.calmted.biblebyheart.oldapp.MoveMissedScreen
import com.calmted.biblebyheart.onboarding.OnboardingScreen
import com.calmted.biblebyheart.onboarding.WelcomeScreen
import com.calmted.biblebyheart.passages.EditedText
import com.calmted.biblebyheart.passages.PassageEditorScreen
import com.calmted.biblebyheart.passages.PassageFilterScreen
import com.calmted.biblebyheart.passages.PassageListScreen
import com.calmted.biblebyheart.settings.SettingsScreen
import com.calmted.biblebyheart.stats.CalendarScreen
import com.calmted.biblebyheart.stats.DayScreen
import com.calmted.biblebyheart.stats.DaySummary
import com.calmted.biblebyheart.stats.StatsScreen
import com.calmted.biblebyheart.stats.Streak
import com.calmted.biblebyheart.sync.SyncDriver
import com.calmted.biblebyheart.training.FinishScreen
import com.calmted.biblebyheart.training.TrainingScreen
import com.calmted.biblebyheart.translations.OwnText
import com.calmted.biblebyheart.translations.ShippedTranslations
import com.calmted.biblebyheart.translations.Requests
import com.calmted.biblebyheart.translations.TextRequests
import com.calmted.biblebyheart.translations.TranslationText
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.nav.Navigator
import com.calmted.biblebyheart.ui.nav.Screen
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppScreensTest {
    /** What a retry of the old data move calls back with; held until [finishRetry]. */
    private var retry: ((Result<Route>) -> Unit)? = null

    /** How many times the note about the old app's daily copy was gone on from. */
    private var copyNotesSeen = 0

    /** The translation onboarding starts from when it is built. */
    private var defaultTranslation = ShippedTranslations.TURKONIAK

    private val screens = AppScreens(
        { error("no views in these tests") }, FrameClock({}, { 0L }),
        findRoute = { retry = it },
        copyNoteSeen = { copyNotesSeen++ },
        translations = ShippedTranslations.ALL,
        interfaceLanguage = BookNameLanguage.UKRAINIAN,
        defaultTranslation = { defaultTranslation },
        loadSuggestions = {},
        texts = TextRequests { _, _, _ -> },
        suggestionTexts = Requests({ _, _ -> }),
        savePassages = { _, _, _, onSaved -> onSaved(Result.success(Unit)) },
        loadTags = {},
        saveNewPassage = { id, _, _, onSaved -> savedIn += id; onSaved(Result.success(Unit)) },
        loadPassage = { _, _ -> },
        saveChangedPassage = { _, _, _, _, _, _, _, _ -> },
        loadPassageAbout = { _, _ -> },
        saveLevel = { _, _, _ -> },
        keepReport = { text, email, screen, onKept -> reports += text to screen; reportEmails += email; keeping = onKept },
        accountNews = AccountNews(),
        loadAccount = { onLoaded -> onLoaded(Result.success(null)) },
        renameAccount = { _, _ -> },
        loadPassages = {},
        chooseOrder = { _, _ -> },
        showWholeText = { _, _, _ -> },
        chooseFilter = { _, _ -> },
        changePassage = { _, _, _ -> },
        loadHome = {},
        loadHomeMessages = {},
        closeHomeMessage = {},
        chooseTrainMode = { id, onStored -> chosenModes += id; modeStored = onStored },
        loadTrainModes = {},
        addTrainMode = { _, _ -> },
        loadTrainMode = { _, _ -> },
        saveTrainMode = { _, _, _ -> },
        deleteTrainMode = { _, _ -> },
        planTraining = { _, _, _ -> },
        storeTraining = {},
        loadFinish = { id, _ -> finishLoads += id },
        takeLevels = { ids, onStored -> takenLevels += ids; onStored() },
        notifications = { },
        loadStats = { },
        loadCalendar = { },
        loadDay = { day, _ -> dayLoads += day },
        today = { LocalDate.of(2026, 12, 7) },
        loadSettings = {},
        changeSettings = { change, onStored ->
            settings = change(settings)
            onStored(Result.success(settings))
        },
        relook = {},
        loadLog = { onLoaded -> onLoaded(Result.success(emptyList())) },
        clearLog = {},
        saveBackup = {},
        pickBackup = {},
        restoreBackup = { _, _ -> },
        addSwipeTag = { _, _ -> },
        loadTagPage = { _ -> },
        loadTagDetail = { _, _ -> },
        setPassageTagged = { _, _, _, _ -> },
        requestCode = { _, _ -> },
        logInWithCode = { _, _, _ -> },
        logInWithGoogle = { },
        logOut = { _ -> },
        deleteAccount = { _, _ -> },
        resetPhone = { _, _ -> },
        joinPassages = { _, _, _ -> },
        sync = SyncDriver({ _, _, _ -> }, { _, _ -> }, { 0L }, { }),
        chooseSync = { _, _, _ -> },
        syncToAsk = { },
        turnStatistics = { _, _ -> },
        loadSyncQuestion = { },
    )

    /** The days the day screen asked for, in order. */
    private val dayLoads = mutableListOf<LocalDate>()

    /** The passages whose earned levels the finish screen took, in order. */
    private val takenLevels = mutableListOf<String>()

    /** The sessions whose summary the finish screen asked for. */
    private val finishLoads = mutableListOf<String>()

    /** The translations new passages were handed over to be saved in, in order. */
    private val savedIn = mutableListOf<String>()

    /** The train modes handed over to be stored, in order. */
    private val chosenModes = mutableListOf<String>()

    /** What storing the chosen train mode calls back with; held until the test runs it. */
    private var modeStored: (() -> Unit)? = null

    /** The reports handed over to be kept, as text and the screen they name. */
    private val reports = mutableListOf<Pair<String, String>>()

    /** The email for a reply handed over with each report, in order; null where none went. */
    private val reportEmails = mutableListOf<String?>()

    /** What the report being kept calls back with; held until [finishKeeping]. */
    private var keeping: ((Result<Unit>) -> Unit)? = null

    private fun finishKeeping(kept: Result<Unit>) {
        val onKept = keeping ?: error("no report is being kept")
        keeping = null
        onKept(kept)
    }

    private fun finishRetry(route: Route) = finishRetry(Result.success(route))

    private fun finishRetry(found: Result<Route>) {
        val onFound = retry ?: error("no retry is running")
        retry = null
        onFound(found)
    }

    private val display = object : Navigator.Display {
        override fun show(screen: Screen, opens: Boolean) {}
        override fun push(screen: Screen) {}
        override fun pop(to: Screen) {}
        override fun drag(to: Screen, share: Float) {}
        override fun cancelDrag() {}
    }

    private fun start(root: Screen): Navigator =
        Navigator(root, display).also { screens.navigator = it }

    private fun Navigator.kinds() = screens.map { it.kind }

    /** Home, on top. */
    private fun Navigator.home() = top as HomeScreen

    /** Presses the welcome step's button labelled [label]. */
    private fun Navigator.pressWelcome(label: Int) {
        val screen = top as WelcomeScreen
        screen.actions.single { it.label == label }.run()
    }

    private fun Navigator.pressMoveMissed(label: Int) {
        val screen = top as MoveMissedScreen
        screen.actions.single { it.label == label }.run()
    }

    @Test
    fun eachRouteOpensItsFirstScreen() {
        assertEquals(AppScreens.HOME, screens.first(Route.Home).kind)
        assertEquals(AppScreens.WELCOME, screens.first(Route.Onboarding).kind)
        assertEquals(AppScreens.MOVE_MISSED, screens.first(Route.MoveMissed("why")).kind)
        assertEquals(AppScreens.COPY_MOVED, screens.first(Route.MovedFromCopy(1L, "why")).kind)
    }

    @Test
    fun aNoteAboutTheDailyCopyGoesHomeForGood() {
        val navigator = start(screens.copyMoved(1L, "why"))
        (navigator.top as CopyMovedScreen).actions.single { it.label == R.string.copy_moved_continue }.run()
        assertEquals(1, copyNotesSeen)
        assertEquals(listOf(AppScreens.HOME), navigator.kinds())
        assertFalse(navigator.canGoBack)
    }

    @Test
    fun aMissedMoveThatMovesOnlyTheDailyCopyOnTryingAgainSaysSo() {
        val navigator = start(screens.moveMissed("why"))
        navigator.pressMoveMissed(R.string.move_missed_try_again)
        finishRetry(Route.MovedFromCopy(1L, "data: broken"))
        val screen = navigator.top as CopyMovedScreen
        assertEquals(1L, screen.copiedAt)
        assertEquals("data: broken", screen.reason)
    }

    @Test
    fun aMissedMoveThatWorksOnTryingAgainGoesWhereTheDataLeads() {
        val navigator = start(screens.moveMissed("why"))
        navigator.pressMoveMissed(R.string.move_missed_try_again)
        assertTrue((navigator.top as MoveMissedScreen).trying)
        finishRetry(Route.Home)
        assertEquals(listOf(AppScreens.HOME), navigator.kinds())
        assertFalse(navigator.canGoBack)
    }

    @Test
    fun aMissedMoveWithNoPassagesAfterAllGoesToTheWelcome() {
        val navigator = start(screens.moveMissed("why"))
        navigator.pressMoveMissed(R.string.move_missed_try_again)
        finishRetry(Route.Onboarding)
        assertEquals(listOf(AppScreens.WELCOME), navigator.kinds())
    }

    @Test
    fun aMoveThatMissesAgainStaysAndSaysSoWithTheNewReason() {
        val navigator = start(screens.moveMissed("first"))
        navigator.pressMoveMissed(R.string.move_missed_try_again)
        finishRetry(Route.MoveMissed("second"))
        val screen = navigator.top as MoveMissedScreen
        assertEquals(listOf(AppScreens.MOVE_MISSED), navigator.kinds())
        assertTrue(screen.missedAgain)
        assertFalse(screen.trying)
        assertEquals("second", screen.reason)
    }

    @Test
    fun aStoreThatFailsOnTryingAgainKeepsTheScreenWithThatReason() {
        val navigator = start(screens.moveMissed("first"))
        navigator.pressMoveMissed(R.string.move_missed_try_again)
        finishRetry(Result.failure(IllegalStateException("disk")))
        val screen = navigator.top as MoveMissedScreen
        assertEquals(listOf(AppScreens.MOVE_MISSED), navigator.kinds())
        assertTrue(screen.missedAgain)
        assertEquals("IllegalStateException: disk", screen.reason)
    }

    @Test
    fun aSecondPressWhileTryingStartsNoSecondTry() {
        val navigator = start(screens.moveMissed("why"))
        navigator.pressMoveMissed(R.string.move_missed_try_again)
        retry = null
        navigator.pressMoveMissed(R.string.move_missed_try_again)
        assertNull(retry)
    }

    @Test
    fun aMissedMoveCanWaitWhileThePersonGoesHome() {
        val navigator = start(screens.moveMissed("why"))
        navigator.pressMoveMissed(R.string.move_missed_later)
        assertEquals(listOf(AppScreens.HOME), navigator.kinds())
        assertFalse(navigator.canGoBack)
    }

    @Test
    fun theWelcomeLeadsToChoosingPassagesAndBack() {
        val navigator = start(screens.welcome())
        navigator.pressWelcome(R.string.welcome_choose_passages)
        assertEquals(listOf(AppScreens.WELCOME, AppScreens.ONBOARDING), navigator.kinds())
        navigator.back()
        assertEquals(listOf(AppScreens.WELCOME), navigator.kinds())
    }

    @Test
    fun welcomeGoesHomeForGood() {
        val navigator = start(screens.welcome())
        navigator.pressWelcome(R.string.welcome_go_home)
        assertEquals(listOf(AppScreens.HOME), navigator.kinds())
        assertFalse(navigator.canGoBack)
    }

    @Test
    fun onboardingHandsOverToAFirstSessionWithHomeBelowIt() {
        val navigator = start(screens.onboarding())
        (navigator.top as OnboardingScreen).start()
        assertEquals(listOf(AppScreens.HOME, AppScreens.TRAINING), navigator.kinds())
        navigator.back()
        assertEquals(listOf(AppScreens.HOME), navigator.kinds())
        assertFalse(navigator.canGoBack)
    }

    @Test
    fun addYourOwnInOnboardingLeadsThroughThePickerAndEditorBackToOnboardingWhichHoldsThePassageUnsaved() {
        val navigator = start(screens.onboarding())
        val onboarding = navigator.top as OnboardingScreen
        onboarding.choose(ShippedTranslations.KJV)
        onboarding.addOwn()
        assertEquals(listOf(AppScreens.ONBOARDING, AppScreens.ADDRESS_PICKER), navigator.kinds())
        assertEquals(ShippedTranslations.KJV, (navigator.top as AddressPickerScreen).translationId)

        navigator.pop()
        navigator.push(screens.addressPicker(OwnText.ID, AddressPick().withBook(JOHN).withChapter(3).tap(16)))
        (navigator.top as AddressPickerScreen).add()
        assertEquals(listOf(AppScreens.ONBOARDING, AppScreens.PASSAGE_EDITOR), navigator.kinds())
        navigator.replace(listOf(onboarding, screens.passageEditor(OwnText.ID, Address(JOHN, 3, 16), EditedText(own = "My words"))))
        (navigator.top as PassageEditorScreen).add()

        assertEquals(listOf(AppScreens.ONBOARDING), navigator.kinds())
        assertEquals(emptyList<String>(), savedIn)
        val added = onboarding.added.single()
        assertEquals(OwnText.ID, added.translationId)
        assertEquals(Address(JOHN, 3, 16), added.passage.address)
        assertEquals("My words", added.passage.text)
        assertTrue(added.chosen)
    }

    @Test
    fun aPickerOrEditorAtATranslationNotOfferedOpensAtTheDefaultOne() {
        val navigator = start(screens.home())
        navigator.push(screens.addressPicker("named-1", AddressPick().withBook(JOHN).withChapter(3).tap(16)))
        assertEquals(ShippedTranslations.TURKONIAK, (navigator.top as AddressPickerScreen).translationId)
        navigator.push(screens.passageEditor("named-1", Address(JOHN, 3, 16)))
        assertEquals(ShippedTranslations.TURKONIAK, (navigator.top as PassageEditorScreen).translationId)
    }

    @Test
    fun aPickedAddressInOwnTextOpensTheEditorInOwnText() {
        val navigator = start(screens.home())
        navigator.push(screens.addressPicker(OwnText.ID, AddressPick().withBook(JOHN).withChapter(3).tap(16)))
        (navigator.top as AddressPickerScreen).add()
        assertEquals(OwnText.ID, (navigator.top as PassageEditorScreen).translationId)
    }

    @Test
    fun passagesAddedFromTheSuggestionsShowInThePassageListBuiltAgainBelow() {
        val navigator = start(screens.home())
        navigator.home().passages()
        val list = navigator.top as PassageListScreen
        list.suggested()
        (navigator.top as OnboardingScreen).start()
        assertEquals(listOf(AppScreens.HOME, AppScreens.PASSAGE_LIST), navigator.kinds())
        assertFalse(navigator.top === list)
    }

    @Test
    fun addYourOwnInTheSuggestionsHandsThePassageBackToThemUnsaved() {
        val navigator = start(screens.home())
        navigator.home().passages()
        (navigator.top as PassageListScreen).suggested()
        val suggested = navigator.top as OnboardingScreen
        suggested.addOwn()
        assertEquals(listOf(AppScreens.HOME, AppScreens.PASSAGE_LIST, AppScreens.SUGGESTED, AppScreens.ADDRESS_PICKER), navigator.kinds())
        navigator.pop()
        navigator.push(screens.addressPicker(OwnText.ID, AddressPick().withBook(JOHN).withChapter(3).tap(16)))
        (navigator.top as AddressPickerScreen).add()
        assertEquals(listOf(AppScreens.HOME, AppScreens.PASSAGE_LIST, AppScreens.SUGGESTED, AppScreens.PASSAGE_EDITOR), navigator.kinds())
        navigator.replace(navigator.screens.dropLast(1) + screens.passageEditor(OwnText.ID, Address(JOHN, 3, 16), EditedText(own = "My words")))
        (navigator.top as PassageEditorScreen).add()
        assertEquals(listOf(AppScreens.HOME, AppScreens.PASSAGE_LIST, AppScreens.SUGGESTED), navigator.kinds())
        assertEquals(emptyList<String>(), savedIn)
        assertEquals(Address(JOHN, 3, 16), suggested.added.single().passage.address)
    }

    @Test
    fun theSuggestionsAreAScreenOfTheirOwnKindKeepingTheirTranslation() {
        val suggested = screens.suggested(ShippedTranslations.KJV)
        assertEquals(AppScreens.SUGGESTED, suggested.kind)
        assertEquals(ShippedTranslations.KJV, (suggested as OnboardingScreen).translationId)
    }

    @Test
    fun onboardingStartsFromTheDefaultTranslationAndAnotherIsChosenWithOneCall() {
        defaultTranslation = TranslationText.ESV
        val onboarding = screens.onboarding() as OnboardingScreen
        assertEquals(TranslationText.ESV, onboarding.translationId)
        onboarding.choose(ShippedTranslations.KJV)
        assertEquals(ShippedTranslations.KJV, onboarding.translationId)
    }

    @Test
    fun onboardingIgnoresATranslationItDoesNotOffer() {
        val onboarding = screens.onboarding() as OnboardingScreen
        onboarding.choose("unknown")
        assertEquals(ShippedTranslations.TURKONIAK, onboarding.translationId)
    }

    @Test
    fun onboardingBuiltAgainKeepsTheChosenTranslationUnlessTheAppNoLongerOffersIt() {
        assertEquals(ShippedTranslations.SYNODAL, (screens.onboarding(ShippedTranslations.SYNODAL) as OnboardingScreen).translationId)
        assertEquals(ShippedTranslations.TURKONIAK, (screens.onboarding("gone") as OnboardingScreen).translationId)
    }

    @Test
    fun aTapInThePassageListOpensThatPassageInTheEditor() {
        val navigator = start(screens.home())
        navigator.home().passages()
        (navigator.top as PassageListScreen).open("p1")
        assertEquals(listOf(AppScreens.HOME, AppScreens.PASSAGE_LIST, AppScreens.PASSAGE_EDITOR), navigator.kinds())
        val editor = navigator.top as PassageEditorScreen
        assertEquals("p1", editor.passageId)
        assertEquals("p1", (screens.passageEditor(passageId = "p1") as PassageEditorScreen).passageId)
        assertNull((screens.passageEditor() as PassageEditorScreen).passageId)
    }

    @Test
    fun aNewPassageStartsAtTheAddressPickerWhichBecomesItsEditor() {
        val navigator = start(screens.home())
        navigator.home().passages()
        (navigator.top as PassageListScreen).byHand()
        assertEquals(listOf(AppScreens.HOME, AppScreens.PASSAGE_LIST, AppScreens.ADDRESS_PICKER), navigator.kinds())
        navigator.pop()
        navigator.push(screens.addressPicker(ShippedTranslations.KJV, AddressPick().withBook(JOHN).withChapter(3).tap(16).tap(17)))
        (navigator.top as AddressPickerScreen).add()
        assertEquals(listOf(AppScreens.HOME, AppScreens.PASSAGE_LIST, AppScreens.PASSAGE_EDITOR), navigator.kinds())
        assertEquals(Address(JOHN, 3, 16, 3, 17), (navigator.top as PassageEditorScreen).address)
        navigator.back()
        assertEquals(listOf(AppScreens.HOME, AppScreens.PASSAGE_LIST), navigator.kinds())
    }

    @Test
    fun theEditorsAddressOpensThePickerAtItAndAnotherPickComesBackToTheSameEditor() {
        val navigator = start(screens.home())
        val editor = screens.passageEditor(ShippedTranslations.KJV, Address(JOHN, 3, 16)) as PassageEditorScreen
        navigator.push(editor)
        editor.openAddress()
        val picker = navigator.top as AddressPickerScreen
        assertEquals(ShippedTranslations.KJV, picker.translationId)
        assertEquals(Address(JOHN, 3, 16), picker.pick.address)
        navigator.pop()
        editor.openTranslations()
        assertEquals(AddressPick(), (navigator.top as AddressPickerScreen).pick)
        assertEquals(ShippedTranslations.KJV, (navigator.top as AddressPickerScreen).translationId)
        navigator.pop()
        navigator.push(screens.addressPicker(ShippedTranslations.TURKONIAK, AddressPick().withBook(JOHN).withChapter(1).tap(1)))
        (navigator.top as AddressPickerScreen).add()
        assertEquals(listOf(AppScreens.HOME, AppScreens.PASSAGE_EDITOR), navigator.kinds())
        assertTrue(navigator.top === editor)
        assertEquals(ShippedTranslations.TURKONIAK, editor.translationId)
        assertEquals(Address(JOHN, 1, 1), editor.address)
    }

    @Test
    fun theEditorStartsInTheDefaultTranslationWhenNoneIsGiven() {
        assertEquals(ShippedTranslations.TURKONIAK, (screens.passageEditor() as PassageEditorScreen).translationId)
        assertNull((screens.passageEditor() as PassageEditorScreen).address)
    }

    @Test
    fun theEditorBuiltAgainKeepsTheTextChangedByHandUntilAnotherAddressIsPickedAndTheTextDropped() {
        val editor = screens.passageEditor(
            ShippedTranslations.KJV, Address(JOHN, 3, 16), EditedText(own = "My words", editing = true),
        ) as PassageEditorScreen
        assertEquals("My words", editor.edited.text)
        assertTrue(editor.edited.editing)

        editor.pick(ShippedTranslations.KJV, Address(JOHN, 3, 17))
        assertEquals("My words", editor.edited.text)
        assertEquals(Address(JOHN, 3, 16), editor.address)

        editor.drop()
        assertEquals(EditedText(), editor.edited)
        assertEquals(Address(JOHN, 3, 17), editor.address)
    }

    @Test
    fun anotherTranslationAfterAHandChangeWaitsForTheTextToBeDropped() {
        val editor = screens.passageEditor(
            ShippedTranslations.KJV, Address(JOHN, 3, 16), EditedText(own = "My words"),
        ) as PassageEditorScreen
        editor.pick(ShippedTranslations.TURKONIAK, Address(JOHN, 3, 16))
        assertEquals(ShippedTranslations.KJV, editor.translationId)

        editor.drop()
        assertEquals(ShippedTranslations.TURKONIAK, editor.translationId)
        editor.drop()
        assertEquals(EditedText(), editor.edited)
    }

    @Test
    fun pickingTheSameAddressAgainLeavesNothingWaitingToDrop() {
        val editor = screens.passageEditor(
            ShippedTranslations.KJV, Address(JOHN, 3, 16), EditedText(own = "My words"),
        ) as PassageEditorScreen
        editor.pick(ShippedTranslations.KJV, Address(JOHN, 3, 17))
        editor.pick(ShippedTranslations.KJV, Address(JOHN, 3, 16))
        editor.drop()
        assertEquals(Address(JOHN, 3, 16), editor.address)
        assertEquals("My words", editor.edited.text)
    }

    @Test
    fun anotherAddressWithNothingTypedByHandIsTakenAtOnce() {
        val editor = screens.passageEditor(
            ShippedTranslations.KJV, Address(JOHN, 3, 16), EditedText(own = "", editing = true),
        ) as PassageEditorScreen
        editor.pick(ShippedTranslations.KJV, Address(JOHN, 3, 17))
        assertEquals(Address(JOHN, 3, 17), editor.address)
    }

    @Test
    fun ownTextPickedForANewPassageOpensItsEditorWithTheFieldOpenAndHandsItOverAsOwnText() {
        val navigator = start(screens.home())
        navigator.home().passages()
        navigator.push(screens.addressPicker(OwnText.ID, AddressPick().withBook(JOHN).withChapter(3).tap(16)))
        (navigator.top as AddressPickerScreen).add()
        val editor = navigator.top as PassageEditorScreen
        assertEquals(OwnText.ID, editor.translationId)
        assertEquals(EditedText(editing = true), editor.edited)

        editor.add()
        assertEquals(emptyList<String>(), savedIn)
        val typed = screens.passageEditor(OwnText.ID, Address(JOHN, 3, 16), EditedText(own = "My words")) as PassageEditorScreen
        typed.add()
        assertEquals(listOf(OwnText.ID), savedIn)
    }

    @Test
    fun ownTextPickedFromAnEditorOpensItsFieldEmptyAndATranslationPickedAfterClosesIt() {
        val editor = screens.passageEditor(ShippedTranslations.KJV, Address(JOHN, 3, 16)) as PassageEditorScreen
        editor.pick(OwnText.ID, Address(JOHN, 3, 16))
        assertEquals(OwnText.ID, editor.translationId)
        assertEquals(EditedText(editing = true), editor.edited)
        editor.pick(ShippedTranslations.KJV, Address(JOHN, 3, 16))
        assertEquals(EditedText(), editor.edited)
    }

    @Test
    fun ownTextIsKeptWhenTheEditorAndThePickerAreBuiltAgain() {
        assertEquals(OwnText.ID, (screens.passageEditor(OwnText.ID, Address(JOHN, 3, 16)) as PassageEditorScreen).translationId)
        val picker = screens.addressPicker(OwnText.ID, AddressPick().withBook(JOHN).withChapter(21).tap(25)) as AddressPickerScreen
        assertEquals(OwnText.ID, picker.translationId)
        assertEquals(Address(JOHN, 21, 25), picker.pick.address)
        val beyond = AddressPick(book = JOHN, chapter = 3, start = 3 to 99)
        assertEquals(AddressPick(), (screens.addressPicker(OwnText.ID, beyond) as AddressPickerScreen).pick)
    }

    @Test
    fun theAddressPickerBuiltAgainKeepsItsPickOnlyWhereItFitsTheTranslation() {
        val john3 = AddressPick().withBook(JOHN).withChapter(3).tap(16)
        val kept = screens.addressPicker(ShippedTranslations.KJV, john3) as AddressPickerScreen
        assertEquals(Address(JOHN, 3, 16), kept.pick.address)
        val beyond = AddressPick(book = JOHN, chapter = 3, start = 3 to 99)
        assertEquals(AddressPick(), (screens.addressPicker(ShippedTranslations.KJV, beyond) as AddressPickerScreen).pick)
    }

    /** The settings as [AppScreens] last stored them. */
    private var settings = Settings()

    @Test
    fun aSessionFromHomeEndsInItsSummaryAndContinuesHome() {
        val navigator = start(screens.home())
        navigator.home().trainOrAdd()
        (navigator.top as TrainingScreen).finished("s1")
        assertEquals(listOf(AppScreens.HOME, AppScreens.FINISH), navigator.kinds())
        val finish = navigator.top as FinishScreen
        assertEquals("s1", finish.sessionId)
        finish.open("p1")
        assertEquals(listOf(AppScreens.HOME, AppScreens.FINISH, AppScreens.PASSAGE_EDITOR), navigator.kinds())
        assertEquals("p1", (navigator.top as PassageEditorScreen).passageId)
        navigator.back()
        var stored = false
        finish.takeLevels(listOf("p1", "p2")) { stored = true }
        assertEquals(listOf("p1", "p2"), takenLevels)
        assertTrue(stored)
        assertFalse(finish.declined)
        var chosen = false
        finish.chooseTarget(LevelTarget.WORDS) { chosen = true }
        assertEquals(LevelTarget.WORDS, settings.levelTarget)
        assertTrue(chosen)
        finish.continueOn()
        assertEquals(listOf(AppScreens.HOME), navigator.kinds())
    }

    @Test
    fun repeatingTakesTheSummarysPlaceWithASessionOfThosePassagesThatEndsWhereTheFirstStarted() {
        val navigator = start(screens.home())
        navigator.home().trainOrAdd()
        (navigator.top as TrainingScreen).finished("s1")
        val finish = navigator.top as FinishScreen
        finish.report()
        // Only the summary on top repeats: one under the report form stays where it is.
        finish.repeat(listOf("p1"))
        assertEquals(listOf(AppScreens.HOME, AppScreens.FINISH, AppScreens.REPORT), navigator.kinds())
        navigator.back()
        finish.repeat(listOf("p1", "p2"))
        assertEquals(listOf(AppScreens.HOME, AppScreens.TRAINING), navigator.kinds())
        val repeating = navigator.top as TrainingScreen
        assertEquals(listOf("p1", "p2"), repeating.passageIds)
        repeating.finished("s2")
        assertEquals("s2", (navigator.top as FinishScreen).sessionId)
        (navigator.top as FinishScreen).continueOn()
        assertEquals(listOf(AppScreens.HOME), navigator.kinds())
    }

    @Test
    fun leavingASessionGoesBackToWhereItWasStartedAndItsBugNamesTraining() {
        val navigator = start(screens.home())
        navigator.home().trainOrAdd()
        val training = navigator.top as TrainingScreen
        training.report()
        assertEquals(AppScreens.TRAINING, (navigator.top as ReportScreen).from)
        // Only the screen on top leaves or finishes: one under the report form stays where it is.
        training.leave()
        training.finished("s1")
        assertEquals(listOf(AppScreens.HOME, AppScreens.TRAINING, AppScreens.REPORT), navigator.kinds())
        navigator.back()
        training.leave()
        assertEquals(listOf(AppScreens.HOME), navigator.kinds())
    }

    @Test
    fun aSessionOfOnePassageContinuesBackToThatPassage() {
        val navigator = start(screens.home())
        navigator.home().passages()
        (navigator.top as PassageListScreen).open("p1")
        (navigator.top as PassageEditorScreen).train()
        assertEquals(listOf("p1"), (navigator.top as TrainingScreen).passageIds)
        (navigator.top as TrainingScreen).finished("s1")
        assertEquals(
            listOf(AppScreens.HOME, AppScreens.PASSAGE_LIST, AppScreens.PASSAGE_EDITOR, AppScreens.FINISH),
            navigator.kinds(),
        )
        (navigator.top as FinishScreen).continueOn()
        assertEquals(listOf(AppScreens.HOME, AppScreens.PASSAGE_LIST, AppScreens.PASSAGE_EDITOR), navigator.kinds())
    }

    @Test
    fun thePassageListAddsAPassageByHandOrFromTheSuggestionsAndHasTheBug() {
        val navigator = start(screens.home())
        navigator.home().passages()
        val list = navigator.top as PassageListScreen
        list.byHand()
        assertEquals(listOf(AppScreens.HOME, AppScreens.PASSAGE_LIST, AppScreens.ADDRESS_PICKER), navigator.kinds())
        navigator.pop()
        list.suggested()
        assertEquals(listOf(AppScreens.HOME, AppScreens.PASSAGE_LIST, AppScreens.SUGGESTED), navigator.kinds())
        navigator.pop()
        list.report()
        assertEquals(AppScreens.PASSAGE_LIST, (navigator.top as ReportScreen).from)
    }

    @Test
    fun theFiltersOpenFromThePassageListAndTheirChoiceReachesIt() {
        val navigator = start(screens.home())
        navigator.home().passages()
        val list = navigator.top as PassageListScreen
        list.filters()
        assertEquals(listOf(AppScreens.HOME, AppScreens.PASSAGE_LIST, AppScreens.PASSAGE_FILTERS), navigator.kinds())
        val filters = navigator.top as PassageFilterScreen
        val chosen = PassageFilter(levels = LevelRange(PassageLevel.TWO, PassageLevel.FIVE), hideArchived = false)
        filters.changed(chosen)
        assertEquals(chosen, list.filter)
        filters.report()
        assertEquals(AppScreens.PASSAGE_FILTERS, (navigator.top as ReportScreen).from)
    }

    @Test
    fun homeTrainsWhileItsPassagesAreNotKnownYetOrThereAreSome() {
        val navigator = start(screens.home())
        navigator.home().trainOrAdd()
        assertEquals(listOf(AppScreens.HOME, AppScreens.TRAINING), navigator.kinds())
        navigator.back()
        navigator.home().show(HomeSummary(hasPassages = true, streak = Streak(3, today = true)))
        navigator.home().trainOrAdd()
        assertEquals(listOf(AppScreens.HOME, AppScreens.TRAINING), navigator.kinds())
    }

    @Test
    fun withSeveralTrainModesHomeAsksWhichAndTrainsOnlyOnceTheChosenOneIsStored() {
        val navigator = start(screens.home())
        val modes = listOf(HomeTrainMode("a", "Daily", 10), HomeTrainMode("b", "Psalms", 4))
        navigator.home().show(HomeSummary(hasPassages = true, streak = Streak(0, today = false), trainModes = modes))
        // There is no view in these tests, so the sheet cannot open: Train must not start training past it.
        navigator.home().trainOrAdd()
        assertEquals(listOf(AppScreens.HOME), navigator.kinds())
        navigator.home().chooseTrainMode("b")
        assertEquals(listOf("b"), chosenModes)
        assertEquals(listOf(AppScreens.HOME), navigator.kinds())
        modeStored?.invoke()
        assertEquals(listOf(AppScreens.HOME, AppScreens.TRAINING), navigator.kinds())
    }

    @Test
    fun aChosenTrainModeDoesNotOpenTrainingOnceHomeIsLeftWhileItIsStored() {
        val navigator = start(screens.home())
        val modes = listOf(HomeTrainMode("a", "Daily", 10), HomeTrainMode("b", "Psalms", 4))
        navigator.home().show(HomeSummary(hasPassages = true, streak = Streak(0, today = false), trainModes = modes))
        navigator.home().chooseTrainMode("a")
        navigator.home().settings()
        modeStored?.invoke()
        assertEquals(listOf(AppScreens.HOME, AppScreens.SETTINGS), navigator.kinds())
    }

    @Test
    fun withOneTrainModeHomeTrainsWithTheActiveOneWithoutStoringAChoice() {
        val navigator = start(screens.home())
        val modes = listOf(HomeTrainMode("a", "Daily", 10))
        navigator.home().show(HomeSummary(hasPassages = true, streak = Streak(0, today = false), trainModes = modes))
        navigator.home().trainOrAdd()
        assertEquals(listOf(AppScreens.HOME, AppScreens.TRAINING), navigator.kinds())
        assertTrue(chosenModes.isEmpty())
    }

    @Test
    fun homeWithNoPassagesOpensThePassagesToAddSomeInsteadOfTraining() {
        val navigator = start(screens.home())
        navigator.home().show(HomeSummary(hasPassages = false, streak = Streak(0, today = false)))
        navigator.home().trainOrAdd()
        assertEquals(listOf(AppScreens.HOME, AppScreens.PASSAGE_LIST), navigator.kinds())
    }

    @Test
    fun statsOpensFromHomeAndLeadsToTheCalendar() {
        val navigator = start(screens.home())
        navigator.home().stats()
        assertEquals(listOf(AppScreens.HOME, AppScreens.STATS), navigator.kinds())
        (navigator.top as StatsScreen).calendar()
        assertEquals(listOf(AppScreens.HOME, AppScreens.STATS, AppScreens.CALENDAR), navigator.kinds())
    }

    @Test
    fun theCalendarOpensOnThisMonthAndATrainedDayOpensTheDayOnce() {
        val navigator = start(screens.home())
        navigator.home().stats()
        (navigator.top as StatsScreen).calendar()
        val calendar = navigator.top as CalendarScreen
        assertEquals(YearMonth.of(2026, 12), calendar.month)
        calendar.openDay(LocalDate.of(2026, 12, 3))
        calendar.openDay(LocalDate.of(2026, 12, 3))
        assertEquals(listOf(AppScreens.HOME, AppScreens.STATS, AppScreens.CALENDAR, AppScreens.CALENDAR_DAY), navigator.kinds())
        assertEquals(LocalDate.of(2026, 12, 3), (navigator.top as DayScreen).day)
    }

    @Test
    fun theCalendarTurnsToTheMonthOfTheDayTurnedTo() {
        val navigator = start(screens.calendar())
        val calendar = navigator.top as CalendarScreen
        calendar.openDay(LocalDate.of(2026, 12, 3))
        val day = navigator.top as DayScreen
        day.show(DaySummary(LocalDate.of(2026, 12, 3), 0, 0, 0, emptyList(), LocalDate.of(2026, 10, 30), null, 0, emptySet(), emptyList(), emptyList()))
        day.step(forward = false)
        assertEquals(listOf(LocalDate.of(2026, 10, 30)), dayLoads)
        assertEquals(YearMonth.of(2026, 10), calendar.month)
    }

    @Test
    fun theDayBugOpensTheReportFormNamingTheDay() {
        val navigator = start(screens.calendarDay())
        (navigator.top as DayScreen).report()
        assertEquals(AppScreens.CALENDAR_DAY, (navigator.top as ReportScreen).from)
    }

    @Test
    fun theCalendarBugOpensTheReportFormNamingTheCalendar() {
        val navigator = start(screens.calendar())
        (navigator.top as CalendarScreen).report()
        assertEquals(AppScreens.CALENDAR, (navigator.top as ReportScreen).from)
    }

    @Test
    fun theStatsBugOpensTheReportFormNamingTheStats() {
        val navigator = start(screens.home())
        navigator.home().stats()
        (navigator.top as StatsScreen).report()
        assertEquals(AppScreens.STATS, (navigator.top as ReportScreen).from)
    }

    @Test
    fun everyKindIsBuiltAgainAsItselfAndAnUnknownKindIsNot() {
        val kinds = listOf(
            AppScreens.MOVE_MISSED, AppScreens.COPY_MOVED, AppScreens.WELCOME, AppScreens.ONBOARDING, AppScreens.SUGGESTED, AppScreens.HOME, AppScreens.PASSAGE_LIST, AppScreens.ADDRESS_PICKER, AppScreens.PASSAGE_EDITOR,
            AppScreens.PASSAGE_FILTERS, AppScreens.TRAINING, AppScreens.FINISH, AppScreens.STATS, AppScreens.CALENDAR, AppScreens.CALENDAR_DAY, AppScreens.SETTINGS, AppScreens.LOG, AppScreens.REPORT, AppScreens.TRY_MOVE_MISSED, AppScreens.TRY_COPY_MOVED, AppScreens.SYNC_QUESTION, AppScreens.SYNC, AppScreens.TRY_SYNC_QUESTION,
        )
        assertEquals(kinds, kinds.map { screens.screen(it)?.kind })
        assertNull(screens.screen("unknown"))
    }

    @Test
    fun theBugOnAScreenOpensTheReportFormNamingThatScreen() {
        val navigator = start(screens.home())
        navigator.home().settings()
        (navigator.top as SettingsScreen).report()
        assertEquals(listOf(AppScreens.HOME, AppScreens.SETTINGS, AppScreens.REPORT), navigator.kinds())
        assertEquals(AppScreens.SETTINGS, (navigator.top as ReportScreen).from)
    }

    @Test
    fun theOnboardingHasTheBugToo() {
        val navigator = start(screens.welcome())
        navigator.pressWelcome(R.string.welcome_choose_passages)
        (navigator.top as OnboardingScreen).report()
        assertEquals(AppScreens.ONBOARDING, (navigator.top as ReportScreen).from)
    }

    @Test
    fun aKeptReportThanksAndItsButtonGoesBackToTheScreenItCameFrom() {
        val navigator = start(screens.home())
        navigator.home().report()
        val form = navigator.top as ReportScreen
        form.send("  The verse is cut off  ")
        assertEquals(listOf("The verse is cut off" to AppScreens.HOME), reports)
        assertFalse(form.sent)
        finishKeeping(Result.success(Unit))
        assertTrue(form.sent)
        form.close()
        assertEquals(listOf(AppScreens.HOME), navigator.kinds())
    }

    @Test
    fun anEmptyReportIsNotSentAndASecondPressWhileKeepingSendsNothingMore() {
        val form = screens.report(AppScreens.HOME) as ReportScreen
        form.send("   \n\t ")
        assertTrue(reports.isEmpty())
        form.send("one")
        form.send("one")
        assertEquals(1, reports.size)
    }

    @Test
    fun aReportNotKeptCanBeSentAgainAndASentOneNotAtAll() {
        val form = screens.report(AppScreens.HOME) as ReportScreen
        form.send("one")
        finishKeeping(Result.failure(IllegalStateException("disk")))
        assertFalse(form.sent)
        form.send("one")
        finishKeeping(Result.success(Unit))
        form.send("one")
        assertEquals(2, reports.size)
        assertTrue(form.sent)
    }

    @Test
    fun anEmailGoesWithTheReportOnlyWhenTyped() {
        val form = screens.report(AppScreens.HOME) as ReportScreen
        assertFalse(form.withAccount)
        form.send("Please write back", "  someone@example.com ")
        finishKeeping(Result.success(Unit))
        assertEquals(listOf<String?>("someone@example.com"), reportEmails)

        val other = screens.report(AppScreens.HOME) as ReportScreen
        other.send("No reply", "   ")
        assertEquals(listOf("someone@example.com", null), reportEmails)
    }

    @Test
    fun aReportWithAnEmailTheApiWouldRefuseIsNotSent() {
        val form = screens.report(AppScreens.HOME) as ReportScreen
        for (email in listOf("someone@", "some one@example.com", "a@b.c")) form.send("Hello", email)
        assertTrue(reports.isEmpty())
        form.send("Hello", "a@b.co")
        assertEquals(listOf<String?>("a@b.co"), reportEmails)
    }

    @Test
    fun aReportTooLongForTheApiIsCutToFit() {
        val form = screens.report(AppScreens.HOME) as ReportScreen
        form.send("a".repeat(Report.TEXT_MAX + 10))
        assertEquals(Report.TEXT_MAX, reports.single().first.length)
    }

    private companion object {
        const val JOHN = 42
    }
}
