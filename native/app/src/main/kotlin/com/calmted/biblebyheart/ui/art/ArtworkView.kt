package com.calmted.biblebyheart.ui.art

import android.content.Context
import android.graphics.Canvas
import android.view.View

/**
 * Draws [artwork] as large as fits, centered, never stretched. Its paths are built once; the
 * view's height is the one asked for, its width follows the artwork's own proportion.
 */
class ArtworkView(context: Context, private val artwork: Artwork, private val heightPx: Int) : View(context) {
    private val painter = ArtworkPainter(artwork)

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = (heightPx * artwork.width / artwork.height).toInt()
        setMeasuredDimension(resolveSize(width, widthMeasureSpec), resolveSize(heightPx, heightMeasureSpec))
    }

    override fun onDraw(canvas: Canvas) {
        val scale = minOf(width / artwork.width, height / artwork.height)
        canvas.save()
        canvas.translate((width - artwork.width * scale) / 2, (height - artwork.height * scale) / 2)
        canvas.scale(scale, scale)
        painter.draw(canvas)
        canvas.restore()
    }

    override fun hasOverlappingRendering() = false
}
