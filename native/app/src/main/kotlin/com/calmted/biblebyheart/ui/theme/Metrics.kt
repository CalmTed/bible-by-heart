package com.calmted.biblebyheart.ui.theme

/** Corner radii, line widths, sizes and spacing, in dp. */
object Metrics {
    // Spacing runs on a scale of four.
    const val SPACE_XS = 4
    const val SPACE_S = 8
    const val SPACE_M = 12
    const val SPACE_L = 16
    const val SPACE_XL = 20
    const val SPACE_XXL = 24
    const val SPACE_XXXL = 32

    /** Between the screen's edge and its content, and inside a card. */
    const val SCREEN_EDGE = SPACE_XL

    /** Cards and buttons. */
    const val CORNER = 20f

    /** Inputs, rounder than cards so the eye tells them apart. */
    const val CORNER_INPUT = 22f

    /** Large enough to make any short element a pill. */
    const val CORNER_PILL = 100f

    /** The gradient outline of secondary buttons and inputs. */
    const val OUTLINE = 2

    /** The height of a button, above the platform's minimum touch target. */
    const val BUTTON_HEIGHT = 52

    /** The smallest height of a list row, so a one-line row is still an easy target. */
    const val ROW_HEIGHT = 56

    /** How see-through a control is while it cannot be used. */
    const val DISABLED_ALPHA = 0.5f
}
