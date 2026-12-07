package com.calmted.biblebyheart.ui.kit

import android.view.View
import android.view.View.MeasureSpec
import com.calmted.biblebyheart.DeviceTestRunner
import com.calmted.biblebyheart.ui.theme.Theme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Where a short screen's room, content and buttons land in the column. */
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
    fun roomOnTopPutsTheShortContentRightAboveTheButtons() {
        val column = ActionColumn(context, theme, roomOnTop = true)
        val title = block(40)
        val body = block(60)
        val button = block(56)
        column.addContent(title)
        column.addContent(body)
        column.addAction(button, ActionColumn.FIRST_ACTION_SPACE)
        laidOut(column)

        val room = column.parts().first()
        assertTrue(room is ArtRoom)
        assertEquals(listOf(room, title, body, button), column.parts())
        assertEquals(theme.dp(ActionColumn.FIRST_ACTION_SPACE), button.top - body.bottom)
        assertTrue("the room fills what the content leaves", room.height > theme.dp(400))
    }

    @Test
    fun contentAddedAfterTheButtonsStillGoesAboveThem() {
        val column = ActionColumn(context, theme, roomOnTop = true)
        val button = block(56)
        val note = block(20)
        column.addAction(button, ActionColumn.FIRST_ACTION_SPACE)
        column.addContent(note)

        assertEquals(listOf(note, button), column.parts().drop(1))
    }

    @Test
    fun byDefaultTheRoomSitsBetweenTheContentAndTheButtons() {
        val column = ActionColumn(context, theme)
        val title = block(40)
        val button = block(56)
        column.addContent(title)
        column.addAction(button, ActionColumn.FIRST_ACTION_SPACE)
        laidOut(column)

        val parts = column.parts()
        assertEquals(title, parts[0])
        assertTrue(parts[1] is ArtRoom)
        assertEquals(button, parts[2])
        assertEquals(theme.dp(ActionColumn.TOP), title.top)
    }

    @Test
    fun clearingLeavesOnlyTheRoomAndCountsButtonsAfresh() {
        val column = ActionColumn(context, theme, roomOnTop = true)
        column.addContent(block(40))
        column.addAction(block(56), ActionColumn.FIRST_ACTION_SPACE)
        column.clear()
        val title = block(40)
        val button = block(56)
        column.addAction(button, ActionColumn.FIRST_ACTION_SPACE)
        column.addContent(title)

        assertEquals(3, column.parts().size)
        assertEquals(listOf(title, button), column.parts().drop(1))
    }
}
