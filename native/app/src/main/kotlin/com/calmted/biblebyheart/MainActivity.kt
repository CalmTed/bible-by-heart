package com.calmted.biblebyheart

import android.annotation.TargetApi
import android.app.Activity
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import android.view.View
import android.view.WindowInsetsController
import android.window.BackEvent
import android.window.OnBackAnimationCallback
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher
import com.calmted.biblebyheart.ui.AppLanguage
import com.calmted.biblebyheart.ui.DesignPreview
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.nav.Navigator
import com.calmted.biblebyheart.ui.nav.NavigatorView
import com.calmted.biblebyheart.ui.nav.SavedStack
import com.calmted.biblebyheart.ui.nav.Screen
import com.calmted.biblebyheart.ui.theme.Theme

class MainActivity : Activity() {
    private lateinit var navigator: Navigator

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLanguage.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val theme = Theme.of(this)
        val root = NavigatorView(this, FrameClock.forApp())
        val restored = savedInstanceState?.getBundle(STACK)?.let { saved ->
            SavedStack.restore(saved) { kind, _ -> if (kind == PREVIEW) preview(theme) else null }
        }
        navigator = Navigator(restored ?: listOf(preview(theme)), root)
        setContentView(root)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            // Registered only while there is a screen to go back to. At the root screen the
            // system handles back itself and can show its own leave-the-app animation.
            val callback = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                backGesture(root)
            } else {
                OnBackInvokedCallback { navigator.back() }
            }
            val dispatcher = onBackInvokedDispatcher
            val follow = { canGoBack: Boolean ->
                if (canGoBack) {
                    dispatcher.registerOnBackInvokedCallback(
                        OnBackInvokedDispatcher.PRIORITY_DEFAULT, callback,
                    )
                } else {
                    dispatcher.unregisterOnBackInvokedCallback(callback)
                }
            }
            navigator.onCanGoBackChanged = follow
            if (navigator.canGoBack) follow(true)
        }
        if (!theme.isDark && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val dark = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or
                WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
            window.insetsController?.setSystemBarsAppearance(dark, dark)
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBundle(STACK, SavedStack.save(navigator.screens))
    }

    /**
     * Back from Android 14 on: the gesture drags the top screen to the right by the distance the
     * finger has travelled away from the edge it started at, whichever edge that is, so the
     * screen always leaves the way it came in. The system decides on release whether it goes
     * back.
     */
    @TargetApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    private fun backGesture(root: View) = object : OnBackAnimationCallback {
        private var startX = 0f
        private var fromRight = false

        override fun onBackStarted(event: BackEvent) {
            startX = event.touchX
            fromRight = event.swipeEdge == BackEvent.EDGE_RIGHT
        }

        override fun onBackProgressed(event: BackEvent) {
            val width = root.width
            if (width <= 0) return
            val away = if (fromRight) startX - event.touchX else event.touchX - startX
            navigator.dragBack(away.coerceAtLeast(0f) / width)
        }

        override fun onBackCancelled() = navigator.cancelBack()

        override fun onBackInvoked() {
            navigator.back()
        }
    }

    /** The demo screen; its appearance row opens another one on top. */
    private fun preview(theme: Theme): Screen = object : Screen() {
        private var view: DesignPreview? = null

        override val kind = PREVIEW

        override fun createView(context: Context): View =
            DesignPreview(context, theme) { navigator.push(preview(theme)) }.also { view = it }

        override fun parts(): List<View> = view?.parts.orEmpty()
    }

    /**
     * Back before Android 13, where button and gesture both arrive as the back key. From 13 on
     * the system calls the registered callback instead. A key whose press was cancelled (the
     * system took it) does not go back.
     */
    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU &&
            keyCode == KeyEvent.KEYCODE_BACK && event.isTracking && !event.isCanceled &&
            navigator.back()
        ) {
            return true
        }
        return super.onKeyUp(keyCode, event)
    }

    private companion object {
        const val STACK = "navigator"
        const val PREVIEW = "preview"
    }
}
