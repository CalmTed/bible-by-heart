package com.calmted.biblebyheart.account

import com.calmted.biblebyheart.ui.art.Artwork
import com.calmted.biblebyheart.ui.art.Artwork.Fill
import com.calmted.biblebyheart.ui.art.Artwork.Shape
import com.calmted.biblebyheart.ui.theme.Palette

/**
 * The picture behind the account forms: a short accent stripe at the top left and two soft
 * bands of the surface color, one across the top right and one along the bottom. It is drawn in
 * the palette's colors, so both appearances get it. Units are a 360 by 720 canvas, stretched to
 * the screen.
 */
object AccountBackdrop {
    private const val WIDTH = 360f
    private const val HEIGHT = 720f

    fun of(palette: Palette): Artwork = Artwork(WIDTH, HEIGHT, listOf(
        Shape(
            TOP_STRIPE,
            fill = Fill.Linear(
                0f, 0f, 0f, STRIPE_HEIGHT,
                listOf(withAlpha(palette.gradientTop, STRIPE_ALPHA_TOP), withAlpha(palette.gradientBottom, STRIPE_ALPHA_BOTTOM)),
                listOf(0f, 1f),
            ),
        ),
        Shape(TOP_BAND, fill = Fill.Solid(palette.surface)),
        Shape(BOTTOM_BAND, fill = Fill.Solid(palette.surface)),
    ))

    private fun withAlpha(color: Int, alpha: Int): Int = (color and 0x00FFFFFF) or (alpha shl 24)

    private const val STRIPE_HEIGHT = 34f
    private const val STRIPE_ALPHA_TOP = 0xB0
    private const val STRIPE_ALPHA_BOTTOM = 0x60

    private const val TOP_STRIPE = "M66 0H110L100 34H76Z"
    private const val TOP_BAND = "M118 0H360V40C290 58 196 46 118 0Z"
    private const val BOTTOM_BAND = "M0 640C110 622 240 636 360 668V720H0Z"
}
