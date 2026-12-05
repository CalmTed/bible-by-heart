package com.calmted.biblebyheart

import com.calmted.biblebyheart.StartRoute.Route
import com.calmted.biblebyheart.oldapp.CopyMovedScreen
import com.calmted.biblebyheart.oldapp.MoveMissedScreen
import com.calmted.biblebyheart.onboarding.OnboardingScreen
import com.calmted.biblebyheart.onboarding.WelcomeScreen
import com.calmted.biblebyheart.translations.ShippedTranslations
import com.calmted.biblebyheart.translations.TextRequests
import com.calmted.biblebyheart.translations.TranslationText
import com.calmted.biblebyheart.ui.PlaceholderScreen
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.nav.Navigator
import com.calmted.biblebyheart.ui.nav.Screen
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
        defaultTranslation = { defaultTranslation },
        loadSuggestions = {},
        texts = TextRequests { _, _, _ -> },
        savePassages = { _, _, onSaved -> onSaved(Result.success(Unit)) },
    )

    private fun finishRetry(route: Route) = finishRetry(Result.success(route))

    private fun finishRetry(found: Result<Route>) {
        val onFound = retry ?: error("no retry is running")
        retry = null
        onFound(found)
    }

    private val display = object : Navigator.Display {
        override fun show(screen: Screen) {}
        override fun push(screen: Screen) {}
        override fun pop(to: Screen) {}
        override fun drag(to: Screen, share: Float) {}
        override fun cancelDrag() {}
    }

    private fun start(root: Screen): Navigator =
        Navigator(root, display).also { screens.navigator = it }

    private fun Navigator.kinds() = screens.map { it.kind }

    /** Presses the button labelled [label] on the screen on top. */
    private fun Navigator.press(label: Int) {
        val screen = top as PlaceholderScreen
        screen.actions.single { it.label == label }.run()
    }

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
    fun welcomeStepsLeadToChoosingPassagesAndBack() {
        val navigator = start(screens.welcome())
        navigator.pressWelcome(R.string.welcome_next)
        navigator.pressWelcome(R.string.welcome_choose_passages)
        assertEquals(listOf(AppScreens.WELCOME, AppScreens.WELCOME_NOT, AppScreens.ONBOARDING), navigator.kinds())
        navigator.back()
        assertEquals(listOf(AppScreens.WELCOME, AppScreens.WELCOME_NOT), navigator.kinds())
    }

    @Test
    fun welcomeGoesHomeForGood() {
        val navigator = start(screens.welcome())
        navigator.pressWelcome(R.string.welcome_next)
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
    fun aSessionFromHomeEndsInItsSummaryAndContinuesHome() {
        val navigator = start(screens.home())
        navigator.press(R.string.home_train)
        navigator.press(R.string.training_finish)
        assertEquals(listOf(AppScreens.HOME, AppScreens.FINISH), navigator.kinds())
        navigator.press(R.string.finish_continue)
        assertEquals(listOf(AppScreens.HOME), navigator.kinds())
    }

    @Test
    fun aSessionOfOnePassageContinuesBackToThatPassage() {
        val navigator = start(screens.home())
        navigator.press(R.string.home_passages)
        navigator.press(R.string.passage_list_add)
        navigator.press(R.string.passage_train)
        navigator.press(R.string.training_finish)
        assertEquals(
            listOf(AppScreens.HOME, AppScreens.PASSAGE_LIST, AppScreens.PASSAGE, AppScreens.FINISH),
            navigator.kinds(),
        )
        navigator.press(R.string.finish_continue)
        assertEquals(listOf(AppScreens.HOME, AppScreens.PASSAGE_LIST, AppScreens.PASSAGE), navigator.kinds())
    }

    @Test
    fun settingsOpensFromHomeAndLeadsToTheDesignPreview() {
        val navigator = start(screens.home())
        navigator.press(R.string.home_settings)
        navigator.press(R.string.settings_design_preview)
        assertEquals(listOf(AppScreens.HOME, AppScreens.SETTINGS, AppScreens.PREVIEW), navigator.kinds())
    }

    @Test
    fun everyKindIsBuiltAgainAsItselfAndAnUnknownKindIsNot() {
        val kinds = listOf(
            AppScreens.MOVE_MISSED, AppScreens.COPY_MOVED, AppScreens.WELCOME, AppScreens.WELCOME_NOT, AppScreens.ONBOARDING, AppScreens.HOME, AppScreens.PASSAGE_LIST, AppScreens.PASSAGE,
            AppScreens.TRAINING, AppScreens.FINISH, AppScreens.SETTINGS, AppScreens.PREVIEW,
        )
        assertEquals(kinds, kinds.map { screens.screen(it)?.kind })
        assertNull(screens.screen("unknown"))
    }
}
