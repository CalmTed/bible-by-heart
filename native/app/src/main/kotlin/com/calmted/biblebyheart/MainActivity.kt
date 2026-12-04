package com.calmted.biblebyheart

import android.app.Activity
import android.os.Build
import android.os.Bundle
import android.view.WindowInsetsController
import com.calmted.biblebyheart.ui.DesignPreview
import com.calmted.biblebyheart.ui.theme.Theme

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val theme = Theme.of(this)
        setContentView(DesignPreview(this, theme))
        if (!theme.isDark && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val dark = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or
                WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
            window.insetsController?.setSystemBarsAppearance(dark, dark)
        }
    }
}
