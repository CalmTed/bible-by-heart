package com.calmted.biblebyheart.ui.nav

import android.content.Context
import android.view.View
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class NavigatorTest {
    private class Plain : Screen() {
        override val kind = "plain"

        override fun createView(context: Context): View = error("not built in these tests")
    }

    private val root = Plain()
    private val shown = mutableListOf<Screen>()
    private val moves = mutableListOf<String>()
    private val canGoBackChanges = mutableListOf<Boolean>()
    private val display = object : Navigator.Display {
        override fun show(screen: Screen, opens: Boolean) {
            shown.add(screen)
            moves.add(if (opens) "show" else "show again")
        }

        override fun push(screen: Screen) {
            shown.add(screen)
            moves.add("push")
        }

        override fun pop(to: Screen) {
            shown.add(to)
            moves.add("pop")
        }

        override fun drag(to: Screen, share: Float) {
            shown.add(to)
            moves.add("drag $share")
        }

        override fun cancelDrag() {
            moves.add("cancel")
        }
    }
    private val navigator = Navigator(root, display).apply {
        onCanGoBackChanged = { canGoBackChanges.add(it) }
    }

    private class Stepped(var steps: Int) : Screen() {
        override val kind = "stepped"

        override val canStepBack: Boolean
            get() = steps > 0

        override fun stepBack() {
            steps -= 1
        }

        override fun createView(context: Context): View = error("not built in these tests")
    }

    @Test
    fun backStepsInsideTheTopScreenBeforeLeavingIt() {
        val picker = Stepped(steps = 2)
        navigator.push(picker)
        assertTrue(navigator.back())
        assertTrue(navigator.back())
        assertEquals(0, picker.steps)
        assertSame(picker, navigator.top)
        assertTrue(navigator.back())
        assertSame(root, navigator.top)
    }

    @Test
    fun theBackGestureDragsNothingWhileTheTopScreenStepsBack() {
        navigator.push(Stepped(steps = 1))
        moves.clear()
        navigator.dragBack(0.5f)
        assertEquals(emptyList<String>(), moves)
    }

    @Test
    fun theRootIsShownAtOnce() {
        assertEquals(listOf<Screen>(root), shown)
        assertSame(root, navigator.top)
        assertFalse(navigator.canGoBack)
    }

    @Test
    fun backAtTheRootChangesNothingAndLeavesBackToTheSystem() {
        assertFalse(navigator.back())
        assertEquals(listOf<Screen>(root), shown)
        assertSame(root, navigator.top)
        assertEquals(emptyList<Boolean>(), canGoBackChanges)
    }

    @Test
    fun pushShowsTheNewScreenOnTop() {
        val next = Plain()
        navigator.push(next)
        assertEquals(listOf(root, next), shown)
        assertSame(next, navigator.top)
        assertTrue(navigator.canGoBack)
    }

    @Test
    fun backReturnsScreenByScreenToTheRoot() {
        val first = Plain()
        val second = Plain()
        navigator.push(first)
        navigator.push(second)
        assertTrue(navigator.back())
        assertSame(first, navigator.top)
        assertTrue(navigator.back())
        assertSame(root, navigator.top)
        assertFalse(navigator.back())
        assertEquals(listOf(root, first, second, first, root), shown)
        assertEquals(listOf("show", "push", "push", "pop", "pop"), moves)
    }

    @Test
    fun canGoBackIsAnnouncedOnlyWhenItChanges() {
        navigator.push(Plain())
        navigator.push(Plain())
        navigator.back()
        navigator.back()
        navigator.back()
        assertEquals(listOf(true, false), canGoBackChanges)
    }

    @Test
    fun theBackGestureDragsTowardTheScreenBelowAndChangesTheStackOnlyOnBack() {
        val first = Plain()
        val second = Plain()
        navigator.push(first)
        navigator.push(second)
        navigator.dragBack(0.25f)
        assertSame(first, shown.last())
        assertSame(second, navigator.top)
        navigator.cancelBack()
        assertSame(second, navigator.top)
        navigator.dragBack(0.5f)
        assertTrue(navigator.back())
        assertSame(first, navigator.top)
        assertEquals(
            listOf("show", "push", "push", "drag 0.25", "cancel", "drag 0.5", "pop"),
            moves,
        )
    }

    @Test
    fun theBackGestureAtTheRootDragsNothing() {
        navigator.dragBack(0.5f)
        assertEquals(listOf("show"), moves)
    }

    @Test
    fun aScreenAlreadyOnTheStackCannotBePushedAgain() {
        val next = Plain()
        navigator.push(next)
        assertThrows(IllegalArgumentException::class.java) { navigator.push(next) }
        assertThrows(IllegalArgumentException::class.java) { navigator.push(root) }
        assertEquals(listOf(root, next), shown)
    }

    @Test
    fun aRestoredStackShowsOnlyItsTopAndGoesBackThroughEveryScreen() {
        val first = Plain()
        val second = Plain()
        shown.clear()
        moves.clear()
        val restored = Navigator(listOf(root, first, second), display, opens = false)
        assertEquals(listOf<Screen>(second), shown)
        assertSame(second, restored.top)
        assertTrue(restored.canGoBack)
        assertEquals(listOf(root, first, second), restored.screens)
        assertTrue(restored.back())
        assertTrue(restored.back())
        assertSame(root, restored.top)
        assertFalse(restored.back())
        assertEquals(listOf("show again", "pop", "pop"), moves)
    }

    @Test
    fun theStackForSavingFollowsPushAndBack() {
        val next = Plain()
        navigator.push(next)
        assertEquals(listOf(root, next), navigator.screens)
        navigator.back()
        assertEquals(listOf<Screen>(root), navigator.screens)
    }

    @Test
    fun replaceBringsTheNewTopInAndBackLeadsThroughTheNewStack() {
        val leaving = Plain()
        val below = Plain()
        val next = Plain()
        navigator.push(leaving)
        navigator.replace(listOf(root, below, next))
        assertSame(next, navigator.top)
        assertEquals(listOf(root, below, next), navigator.screens)
        assertTrue(navigator.back())
        assertSame(below, navigator.top)
        assertTrue(navigator.back())
        assertSame(root, navigator.top)
        assertEquals(listOf(root, leaving, next, below, root), shown)
        assertEquals(listOf("show", "push", "push", "pop", "pop"), moves)
    }

    @Test
    fun replaceAnnouncesCanGoBackOnlyWhenItChanges() {
        val home = Plain()
        navigator.replace(listOf(home))
        assertEquals(emptyList<Boolean>(), canGoBackChanges)
        navigator.replace(listOf(home, Plain()))
        assertEquals(listOf(true), canGoBackChanges)
        navigator.replace(listOf(Plain()))
        assertEquals(listOf(true, false), canGoBackChanges)
        assertFalse(navigator.canGoBack)
    }

    @Test
    fun replaceNeedsANewTopAndEachScreenOnce() {
        val next = Plain()
        navigator.push(next)
        assertThrows(IllegalArgumentException::class.java) { navigator.replace(emptyList()) }
        assertThrows(IllegalArgumentException::class.java) { navigator.replace(listOf(root, next)) }
        val twice = Plain()
        assertThrows(IllegalArgumentException::class.java) {
            navigator.replace(listOf(twice, twice, Plain()))
        }
        assertEquals(listOf(root, next), navigator.screens)
    }

    @Test
    fun aStackIsRestoredOnlyWithARootAndEachScreenOnce() {
        assertThrows(IllegalArgumentException::class.java) { Navigator(emptyList(), display) }
        val twice = Plain()
        assertThrows(IllegalArgumentException::class.java) {
            Navigator(listOf(root, twice, twice), display)
        }
    }
}
