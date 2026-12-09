package com.calmted.biblebyheart.ui.kit

import android.view.View
import android.view.View.MeasureSpec
import com.calmted.biblebyheart.DeviceTestRunner
import com.calmted.biblebyheart.ui.theme.Theme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/** Where a screen's content and buttons land in the column. */
class ActionColumnDeviceTest {
    private val context = DeviceTestRunner.appContext
    private val theme = Theme.of(context)

    private fun block(heightDp: Int) = object : View(context) {
        override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) =
            setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), theme.dp(heightDp))
    }

    private fun laidOut(column: ActionColumn) = column.apply {
        val width = theme.dp(400)
        val height = theme.dp(800)
        measure(
            MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY),
        )
        layout(0, 0, width, height)
    }

    @Test
    fun aColumnHasNoPictureOnlyTheContentAndTheButtons() {
        val column = ActionColumn(context, theme)
        val title = block(40)
        val body = block(60)
        val button = block(56)
        column.addContent(title)
        column.addContent(body)
        column.addAction(button, ActionColumn.FIRST_ACTION_SPACE)

        assertEquals(listOf(title, body, button), column.parts())
    }

    @Test
    fun shortContentSitsLowerThanTheMiddleAndTheButtonsAtTheBottom() {
        val column = ActionColumn(context, theme)
        val title = block(40)
        val body = block(60)
        val button = block(56)
        column.addContent(title)
        column.addContent(body)
        column.addAction(button, ActionColumn.FIRST_ACTION_SPACE)
        laidOut(column)

        val above = title.top - theme.dp(ActionColumn.TOP)
        val below = button.top - theme.dp(ActionColumn.FIRST_ACTION_SPACE) - body.bottom
        assertTrue("the content is not at the top", above > theme.dp(200))
        assertTrue("the room above is twice the room below: $above against $below", abs(above - 2 * below) <= 2)
        assertTrue("the button is at the bottom", button.bottom > theme.dp(800) - theme.dp(80))
    }

    @Test
    fun contentAddedAfterTheButtonsStillGoesAboveThem() {
        val column = ActionColumn(context, theme)
        val button = block(56)
        val note = block(20)
        column.addAction(button, ActionColumn.FIRST_ACTION_SPACE)
        column.addContent(note)

        assertEquals(listOf(note, button), column.parts())
    }

    @Test
    fun clearingTakesOutTheContentAndTheButtons() {
        val column = ActionColumn(context, theme)
        column.addContent(block(40))
        column.addAction(block(56), ActionColumn.FIRST_ACTION_SPACE)
        column.clear()
        val title = block(40)
        val button = block(56)
        column.addAction(button, ActionColumn.FIRST_ACTION_SPACE)
        column.addContent(title)

        assertEquals(listOf(title, button), column.parts())
    }
}
