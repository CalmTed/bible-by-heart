package com.calmted.biblebyheart.ui.art

import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable

/**
 * An [Artwork] as a platform drawable, stretched over its bounds. With [size] it reports that
 * size as its intrinsic one, for a picture beside text.
 */
class ArtworkDrawable(artwork: Artwork, private val size: Int = 0) : Drawable() {
    private val painter = ArtworkPainter(artwork)
    private val width = artwork.width
    private val height = artwork.height

    override fun draw(canvas: Canvas) {
        val area = bounds
        if (area.isEmpty) return
        canvas.save()
        canvas.translate(area.left.toFloat(), area.top.toFloat())
        canvas.scale(area.width() / width, area.height() / height)
        painter.draw(canvas)
        canvas.restore()
    }

    override fun getIntrinsicWidth(): Int = size

    override fun getIntrinsicHeight(): Int = size

    override fun setAlpha(alpha: Int) = Unit

    override fun setColorFilter(colorFilter: ColorFilter?) = Unit

    /** Drawables must report their translucency; the platform marks this method deprecated but still abstract. */
    @Suppress("OVERRIDE_DEPRECATION")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}
