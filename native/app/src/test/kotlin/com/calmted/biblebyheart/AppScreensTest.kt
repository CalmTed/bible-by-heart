package com.calmted.biblebyheart

import com.calmted.biblebyheart.onboarding.WelcomeScreen
import com.calmted.biblebyheart.ui.PlaceholderScreen
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.nav.Navigator
import com.calmted.biblebyheart.ui.nav.Screen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class AppScreensTest {
    private val screens = AppScreens({ error("no views in these tests") }, FrameClock({}, { 0L }))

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
        navigator.press(R.string.onboarding_start)
        assertEquals(listOf(AppScreens.HOME, AppScreens.TRAINING), navigator.kinds())
        navigator.back()
        assertEquals(listOf(AppScreens.HOME), navigator.kinds())
        assertFalse(navigator.canGoBack)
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
            AppScreens.WELCOME, AppScreens.WELCOME_NOT, AppScreens.ONBOARDING, AppScreens.HOME, AppScreens.PASSAGE_LIST, AppScreens.PASSAGE,
            AppScreens.TRAINING, AppScreens.FINISH, AppScreens.SETTINGS, AppScreens.PREVIEW,
        )
        assertEquals(kinds, kinds.map { screens.screen(it)?.kind })
        assertNull(screens.screen("unknown"))
    }
}
