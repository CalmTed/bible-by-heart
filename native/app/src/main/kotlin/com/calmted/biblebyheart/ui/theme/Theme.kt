package com.calmted.biblebyheart.ui.theme

import android.content.Context
import android.content.res.Configuration
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.util.TypedValue
import android.widget.TextView
import com.calmted.biblebyheart.data.ScriptureSize

/**
 * The look of the app for one context: the palette of its appearance plus the helpers that
 * turn the theme's values into pixels, typefaces and drawables. Every screen asks it; no screen
 * holds a color, size or radius of its own.
 */
class Theme(
    val palette: Palette,
    val isDark: Boolean,
    private val density: Float,
    private val scriptureSize: ScriptureSize = ScriptureSize.MEDIUM,
) {

    /** The appearance the person picks in settings. [code] is what is stored. */
    enum class Appearance(val code: String) {
        /** Follow the phone's dark mode. */
        SYSTEM("system"),
        LIGHT("light"),
        DARK("dark");

        fun isDark(systemIsDark: Boolean): Boolean = when (this) {
            SYSTEM -> systemIsDark
            LIGHT -> false
            DARK -> true
        }

        companion object {
            fun of(code: String): Appearance? = entries.firstOrNull { it.code == code }
        }
    }

    /** Selected text is marked by the accent at about a third of its strength. */
    val selection: Int = palette.accent and 0x00FFFFFF or (0x55 shl 24)

    /** [value] dp in whole pixels, rounded to the nearest. */
    fun dp(value: Int): Int = (value * density + 0.5f).toInt()

    /** [value] dp in pixels, for radii and other fractional sizes. */
    fun dp(value: Float): Float = value * density

    /** [style]'s text size in sp at the person's text size setting; every text is sized through here. */
    fun textSp(style: TextStyle): Float = style.sizeSp(scriptureSize)

    /**
     * Sets [view]'s typeface, size, case, spacing and color from [style]. Capitals are only ever
     * turned on: turning them off would also drop the view's transformation, such as a
     * password's masking.
     */
    fun style(view: TextView, style: TextStyle, color: Int = palette.text) {
        view.typeface = typeface(style.font)
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, textSp(style))
        if (style.allCaps) view.isAllCaps = true
        view.letterSpacing = style.letterSpacing
        view.setLineSpacing(0f, style.lineSpacing)
        view.setTextColor(color)
    }

    fun typeface(font: TextStyle.Font): Typeface = when (font) {
        TextStyle.Font.SANS -> SANS
        TextStyle.Font.SANS_MEDIUM -> SANS_MEDIUM
        TextStyle.Font.SANS_BOLD -> SANS_BOLD
    }

    /** A filled shape in [color] with corners of [radiusDp]. */
    fun rounded(color: Int, radiusDp: Float): GradientDrawable = GradientDrawable().apply {
        cornerRadius = dp(radiusDp)
        setColor(color)
    }

    /** A top-to-bottom gradient, the accent one unless given, with corners of [radiusDp]. */
    fun gradient(
        radiusDp: Float = 0f,
        top: Int = palette.gradientTop,
        bottom: Int = palette.gradientBottom,
    ): GradientDrawable = GradientDrawable(
        GradientDrawable.Orientation.TOP_BOTTOM,
        intArrayOf(top, bottom),
    ).apply { cornerRadius = dp(radiusDp) }

    /** A gradient ring of the outline width around a surface-colored inside. */
    fun gradientOutline(radiusDp: Float): LayerDrawable {
        val ring = dp(Metrics.OUTLINE)
        val inner = rounded(palette.surface, radiusDp - Metrics.OUTLINE)
        return LayerDrawable(arrayOf(gradient(radiusDp), inner)).apply {
            setLayerInset(1, ring, ring, ring, ring)
        }
    }

    companion object {
        private val SANS: Typeface = Typeface.create("sans-serif", Typeface.NORMAL)
        private val SANS_MEDIUM: Typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        private val SANS_BOLD: Typeface = Typeface.create("sans-serif", Typeface.BOLD)

        /** The theme for [context], in [appearance]. */
        fun of(
            context: Context,
            appearance: Appearance = Appearance.SYSTEM,
            scriptureSize: ScriptureSize = ScriptureSize.MEDIUM,
        ): Theme {
            val systemIsDark = context.resources.configuration.uiMode and
                Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
            val dark = appearance.isDark(systemIsDark)
            return Theme(
                palette = if (dark) Palette.DARK else Palette.LIGHT,
                isDark = dark,
                density = context.resources.displayMetrics.density,
                scriptureSize = scriptureSize,
            )
        }
    }
}
