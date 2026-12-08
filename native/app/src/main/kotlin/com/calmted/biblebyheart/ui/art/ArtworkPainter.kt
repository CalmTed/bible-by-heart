package com.calmted.biblebyheart.ui.art

import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader

/**
 * The paths and paints of [artwork], built once and drawn in the artwork's own units, so a view
 * or an animated layer can place it with its own transform.
 */
class ArtworkPainter(private val artwork: Artwork) {
    private class Drawn(val path: Path, val fill: Paint?, val stroke: Paint?)

    private val drawn = artwork.shapes.map { shape ->
        val path = Path()
        if (shape.evenOdd) path.fillType = Path.FillType.EVEN_ODD
        PathData.draw(shape.d, object : PathData.Sink {
            override fun moveTo(x: Float, y: Float) = path.moveTo(x, y)
            override fun lineTo(x: Float, y: Float) = path.lineTo(x, y)
            override fun cubicTo(x1: Float, y1: Float, x2: Float, y2: Float, x: Float, y: Float) =
                path.cubicTo(x1, y1, x2, y2, x, y)
            override fun close() = path.close()
        })
        val fill = shape.fill?.let { fill ->
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                when (fill) {
                    is Artwork.Fill.Solid -> color = fill.color
                    is Artwork.Fill.Linear -> shader = LinearGradient(
                        fill.x1, fill.y1, fill.x2, fill.y2,
                        fill.colors.toIntArray(), fill.offsets.toFloatArray(), Shader.TileMode.CLAMP,
                    )
                }
            }
        }
        val stroke = shape.stroke?.let { color ->
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                this.color = color
                strokeWidth = shape.strokeWidth
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
            }
        }
        Drawn(path, fill, stroke)
    }

    /**
     * Draws the artwork with its origin at the canvas's origin, at [alpha] from 0 (not drawn) to 1.
     * A part-transparent artwork is drawn into its own layer, so its shapes fade together.
     */
    fun draw(canvas: Canvas, alpha: Float = 1f) {
        if (alpha <= 0f) return
        val layered = alpha < 1f
        if (layered) {
            canvas.saveLayerAlpha(0f, 0f, artwork.width, artwork.height, (alpha * 255).toInt())
        }
        for (shape in drawn) {
            shape.fill?.let { canvas.drawPath(shape.path, it) }
            shape.stroke?.let { canvas.drawPath(shape.path, it) }
        }
        if (layered) canvas.restore()
    }
}
