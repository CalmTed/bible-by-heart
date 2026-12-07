package com.calmted.biblebyheart.ui.art

import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.view.View

/**
 * Draws [artwork] as large as fits, centered, never stretched. Its paths are built once; the
 * view's height is the one asked for, its width follows the artwork's own proportion.
 */
class ArtworkView(context: Context, private val artwork: Artwork, private val heightPx: Int) : View(context) {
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

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = (heightPx * artwork.width / artwork.height).toInt()
        setMeasuredDimension(resolveSize(width, widthMeasureSpec), resolveSize(heightPx, heightMeasureSpec))
    }

    override fun onDraw(canvas: Canvas) {
        val scale = minOf(width / artwork.width, height / artwork.height)
        canvas.save()
        canvas.translate((width - artwork.width * scale) / 2, (height - artwork.height * scale) / 2)
        canvas.scale(scale, scale)
        for (shape in drawn) {
            shape.fill?.let { canvas.drawPath(shape.path, it) }
            shape.stroke?.let { canvas.drawPath(shape.path, it) }
        }
        canvas.restore()
    }

    override fun hasOverlappingRendering() = false
}
