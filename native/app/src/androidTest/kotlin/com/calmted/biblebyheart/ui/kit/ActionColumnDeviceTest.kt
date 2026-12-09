package com.calmted.biblebyheart.ui.kit

import android.view.View
import android.view.View.MeasureSpec
import com.calmted.biblebyheart.DeviceTestRunner
import com.calmted.biblebyheart.ui.art.ReportWolf
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.Theme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Where a screen's picture, content and buttons land in the column. */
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
    fun thePictureSitsAboveTheContentAndTheShortContentLeavesSpaceAboveTheButtons() {
        val column = ActionColumn(context, theme)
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
        assertEquals(theme.dp(ArtRoom.HEIGHT), room.height)
        assertEquals(theme.dp(ActionColumn.TOP), room.top)
        assertTrue("the room left over sits above the buttons", button.top - body.bottom > theme.dp(200))
    }

    @Test
    fun aPictureTakesTheHeightItIsGiven() {
        val column = ActionColumn(context, theme)
        val body = block(60)
        val button = block(56)
        column.setPicture(ReportWolf.artwork, theme.dp(400))
        column.addContent(body)
        column.addAction(button, ActionColumn.FIRST_ACTION_SPACE)
        laidOut(column)

        assertEquals(theme.dp(400), column.parts().first().height)
    }

    @Test
    fun aHeaderSitsAboveThePicture() {
        val column = ActionColumn(context, theme)
        val header = block(40)
        val body = block(60)
        val button = block(56)
        column.addHeader(header)
        column.addContent(body)
        column.addAction(button, ActionColumn.FIRST_ACTION_SPACE)
        laidOut(column)

        val parts = column.parts()
        assertEquals(header, parts[0])
        assertTrue(parts[1] is ArtRoom)
        assertEquals(listOf(body, button), parts.drop(2))
        assertEquals(theme.dp(ActionColumn.TOP), header.top)
        assertEquals(theme.dp(Metrics.SPACE_L), parts[1].top - header.bottom)
    }

    @Test
    fun contentAddedAfterTheButtonsStillGoesAboveThem() {
        val column = ActionColumn(context, theme)
        val button = block(56)
        val note = block(20)
        column.addAction(button, ActionColumn.FIRST_ACTION_SPACE)
        column.addContent(note)

        assertEquals(listOf(note, button), column.parts().drop(1))
    }

    @Test
    fun clearingLeavesOnlyThePictureAndCountsButtonsAfresh() {
        val column = ActionColumn(context, theme)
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
