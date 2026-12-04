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
        override fun createView(context: Context): View = error("not built in these tests")
    }

    private val root = Plain()
    private val shown = mutableListOf<Screen>()
    private val canGoBackChanges = mutableListOf<Boolean>()
    private val navigator = Navigator(root) { shown.add(it) }.apply {
        onCanGoBackChanged = { canGoBackChanges.add(it) }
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
    fun aScreenAlreadyOnTheStackCannotBePushedAgain() {
        val next = Plain()
        navigator.push(next)
        assertThrows(IllegalArgumentException::class.java) { navigator.push(next) }
        assertThrows(IllegalArgumentException::class.java) { navigator.push(root) }
        assertEquals(listOf(root, next), shown)
    }
}
