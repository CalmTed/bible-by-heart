package com.calmted.biblebyheart.ui.kit

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.View
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.Theme

/**
 * The room a short screen leaves between its content and its action buttons, holding the
 * placeholder for an illustration: a rounded surface, drawn only when the room is tall enough
 * to hold a picture, so a sliver of room stays plain space.
 */
class ArtRoom(context: Context, private val theme: Theme) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = theme.palette.surface }
    private val shape = RectF()

    override fun onDraw(canvas: Canvas) {
        if (height < theme.dp(MIN_HEIGHT)) return
        shape.set(0f, 0f, width.toFloat(), height.toFloat())
        val corner = theme.dp(Metrics.CORNER)
        canvas.drawRoundRect(shape, corner, corner, paint)
    }

    private companion object {
        /** The least height, in dp, at which the room shows the placeholder. */
        const val MIN_HEIGHT = 120
    }
}
