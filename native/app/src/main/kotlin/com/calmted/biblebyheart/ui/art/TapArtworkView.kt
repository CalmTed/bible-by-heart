package com.calmted.biblebyheart.ui.art

import android.content.Context
import android.graphics.Canvas
import android.view.View
import com.calmted.biblebyheart.ui.motion.FrameClock

/**
 * A picture that plays [effect] over itself on each tap; a new tap starts it again. [onTap] runs
 * as each play starts. The frames come from [clock] while it plays and stop when it is still.
 * The picture fills the view and keeps the artwork's own proportion, centered.
 */
class TapArtworkView(
    context: Context,
    private val clock: FrameClock,
    private val effect: TapEffect,
    private val onTap: () -> Unit,
) : View(context) {
    private val base = ArtworkPainter(effect.base)
    private val layers = effect.layers.map { ArtworkPainter(it.art) }
    private val frames = FrameClock.Listener { onFrame(it) }

    /** When the current play began, in the clock's time; null until its first frame. */
    private var startNanos: Long? = null

    /** How far the current play has gone, 0 to 1; null when the picture is still. */
    private var progress: Float? = null

    init {
        isClickable = true
        setOnClickListener { play() }
    }

    private fun play() {
        onTap()
        startNanos = null
        progress = 0f
        clock.add(frames)
        invalidate()
    }

    private fun onFrame(frameTimeNanos: Long) {
        val start = startNanos ?: frameTimeNanos.also { startNanos = it }
        val elapsed = progressAt(start, frameTimeNanos, effect.durationMs)
        if (elapsed >= 1f) {
            progress = null
            clock.remove(frames)
        } else {
            progress = elapsed
        }
        invalidate()
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        clock.remove(frames)
        progress = null
        startNanos = null
    }

    override fun onDraw(canvas: Canvas) {
        val scale = minOf(width / effect.width, height / effect.height)
        canvas.save()
        canvas.translate((width - effect.width * scale) / 2, (height - effect.height * scale) / 2)
        canvas.scale(scale, scale)
        val t = progress
        if (t == null) {
            base.draw(canvas)
        } else {
            effect.layers.forEachIndexed { i, layer -> if (layer.behind) drawLayer(canvas, layer, layers[i], t) }
            base.draw(canvas)
            effect.layers.forEachIndexed { i, layer -> if (!layer.behind) drawLayer(canvas, layer, layers[i], t) }
        }
        canvas.restore()
    }

    /** Turns, scales and moves one layer about its pivot, in the artwork's units, then draws it faded by its alpha. */
    private fun drawLayer(canvas: Canvas, layer: TapEffect.Layer, painter: ArtworkPainter, t: Float) {
        canvas.save()
        canvas.translate(layer.x.at(t), layer.y.at(t))
        canvas.translate(layer.pivotX, layer.pivotY)
        canvas.rotate(layer.rotation.at(t))
        canvas.scale(layer.scaleX.at(t), layer.scaleY.at(t))
        canvas.translate(-layer.pivotX, -layer.pivotY)
        painter.draw(canvas, layer.alpha.at(t).coerceIn(0f, 1f))
        canvas.restore()
    }

    override fun hasOverlappingRendering() = false

    companion object {
        /** The share of [durationMs] that has passed from [startNanos] to [nowNanos], from 0 to 1. */
        fun progressAt(startNanos: Long, nowNanos: Long, durationMs: Int): Float {
            val elapsedMs = (nowNanos - startNanos) / 1_000_000f
            return (elapsedMs / durationMs).coerceIn(0f, 1f)
        }
    }
}
