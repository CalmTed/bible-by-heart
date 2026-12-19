package com.calmted.biblebyheart.ui.nav

import android.content.Context
import android.graphics.Color
import android.os.Parcelable
import android.os.SystemClock
import android.util.SparseArray
import android.view.MotionEvent
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.FrameLayout
import com.calmted.biblebyheart.ui.kit.Entrance
import com.calmted.biblebyheart.ui.motion.FrameClock

/**
 * The one root view of the app: it holds the view of the [Navigator]'s top screen, and during
 * a transition also the screen below it, shaded, with the top one sliding over it. Screens not
 * on the display stay out of the view tree, so they cost no layout, drawing or accessibility
 * work, while their views are kept by their [Screen]s.
 *
 * Touches go to the top screen only, also while it is still moving in: the user never waits
 * for a transition to end. A screen that stops being the top in the middle of a touch gets the
 * touch cancelled.
 */
class NavigatorView(context: Context, clock: FrameClock) : FrameLayout(context), Navigator.Display {

    private val host = StageHost()
    private val stage = Stage(clock, host)

    /** Shades the screen below during a transition; it has no children, so fading it is cheap. */
    private val scrim = object : View(context) {
        override fun hasOverlappingRendering() = false
    }.apply {
        setBackgroundColor(Color.BLACK)
        alpha = 0f
        visibility = GONE
    }

    private var touchTarget: View? = null

    init {
        addView(scrim, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
    }

    override fun show(screen: Screen, opens: Boolean) = stage.show(screen, opens)

    override fun push(screen: Screen) = stage.push(screen)

    override fun pop(to: Screen) = stage.pop(to)

    override fun drag(to: Screen, share: Float) = stage.drag(to, share)

    override fun cancelDrag() = stage.cancelDrag()

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN) {
            touchTarget = stage.top?.view(context)
        }
        val target = touchTarget ?: return false
        val dx = scrollX - target.left - target.translationX
        val dy = scrollY - target.top - target.translationY
        if (event.actionMasked == MotionEvent.ACTION_DOWN) {
            // A finger on the part of the display the top screen has not reached yet touches
            // nothing, while the screen it lands on is already being left.
            val x = event.x + dx
            val y = event.y + dy
            if (x < 0f || y < 0f || x >= target.width || y >= target.height) {
                touchTarget = null
                return true
            }
        }
        event.offsetLocation(dx, dy)
        val handled = target.dispatchTouchEvent(event)
        event.offsetLocation(-dx, -dy)
        if (event.actionMasked == MotionEvent.ACTION_UP ||
            event.actionMasked == MotionEvent.ACTION_CANCEL
        ) {
            touchTarget = null
        }
        return handled
    }

    // The screens' view state is saved and restored per screen by SavedStack, where the ids of
    // one screen cannot meet another's. The window's own pass stops here, so the screens on
    // display during a transition never mix their state.
    override fun dispatchSaveInstanceState(container: SparseArray<Parcelable>) =
        dispatchFreezeSelfOnly(container)

    override fun dispatchRestoreInstanceState(container: SparseArray<Parcelable>) =
        dispatchThawSelfOnly(container)

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        // Offsets are in pixels of the width, so a transition running through a resize
        // follows the new width at once instead of at its next frame.
        host.replace()
    }

    private inner class StageHost : Stage.Host {
        private var placed: Placement? = null

        override fun attach(screen: Screen, below: Boolean) {
            val view = screen.view(context)
            val params = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
            if (below) addView(view, 0, params) else addView(view, params)
        }

        override fun opened(screen: Screen) = Entrance.open(screen)

        override fun detach(screen: Screen) {
            val view = screen.view(context)
            view.translationX = 0f
            screen.parts().forEach { it.translationX = 0f }
            view.importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_AUTO
            removeView(view)
            if (touchTarget === view) cancelTouch(view)
        }

        override fun place(over: Screen, under: Screen?, progress: Float) {
            placed = Placement(over, under, progress)
            val width = width
            val overView = over.view(context)
            overView.translationX = ScreenSlide.overOffset(progress, width)
            over.parts().forEachIndexed { i, part ->
                part.translationX = ScreenSlide.partOffset(progress, i, width)
            }
            if (under == null) {
                scrim.visibility = GONE
                return
            }
            val underView = under.view(context)
            underView.translationX = ScreenSlide.underOffset(progress, width)
            // The shade sits right above the screen below and under the one sliding over it.
            if (indexOfChild(scrim) != indexOfChild(overView) - 1) {
                removeView(scrim)
                addView(scrim, indexOfChild(overView))
            }
            scrim.visibility = VISIBLE
            scrim.alpha = ScreenSlide.scrimAlpha(progress)
        }

        override fun focus(screen: Screen) {
            val view = screen.view(context)
            // A keyboard opened for a field on the screen being left would cover the next one.
            if (findFocus()?.onCheckIsTextEditor() == true) {
                context.getSystemService(InputMethodManager::class.java)
                    ?.hideSoftInputFromWindow(windowToken, 0)
            }
            for (i in 0 until childCount) {
                val child = getChildAt(i)
                if (child === scrim) continue
                if (child === view) {
                    child.importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_AUTO
                } else {
                    child.importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
                    // Keys from a hardware keyboard follow focus; they belong to the top screen.
                    child.findFocus()?.clearFocus()
                }
            }
            touchTarget?.let { if (it !== view) cancelTouch(it) }
        }

        fun replace() {
            placed?.let { place(it.over, it.under, it.progress) }
        }
    }

    private class Placement(val over: Screen, val under: Screen?, val progress: Float)

    private fun cancelTouch(view: View) {
        touchTarget = null
        val now = SystemClock.uptimeMillis()
        val cancel = MotionEvent.obtain(now, now, MotionEvent.ACTION_CANCEL, 0f, 0f, 0)
        view.dispatchTouchEvent(cancel)
        cancel.recycle()
    }
}
