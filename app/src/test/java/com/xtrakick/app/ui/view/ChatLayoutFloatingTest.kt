package com.xtrakick.app.ui.view

import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import kotlin.math.roundToInt

@RunWith(RobolectricTestRunner::class)
class ChatLayoutFloatingTest {

    private lateinit var parent: FrameLayout
    private lateinit var chat: ChatLayout

    @Before
    fun setUp() {
        val context = RuntimeEnvironment.getApplication()
        parent = FrameLayout(context)
        chat = ChatLayout(context)
        chat.floating = true
        parent.addView(chat, FrameLayout.LayoutParams(400, 300))
        parent.measure(
            View.MeasureSpec.makeMeasureSpec(1000, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(600, View.MeasureSpec.EXACTLY),
        )
        parent.layout(0, 0, 1000, 600)
    }

    private fun params(): FrameLayout.LayoutParams = chat.layoutParams as FrameLayout.LayoutParams

    private fun touch(action: Int, x: Float, y: Float) {
        val now = SystemClock.uptimeMillis()
        val event = MotionEvent.obtain(now, now, action, x, y, 0)
        chat.dispatchTouchEvent(event)
        event.recycle()
    }

    private fun gesture(fromX: Float, fromY: Float, toX: Float, toY: Float) {
        touch(MotionEvent.ACTION_DOWN, fromX, fromY)
        touch(MotionEvent.ACTION_MOVE, toX, toY)
        touch(MotionEvent.ACTION_UP, toX, toY)
    }

    @Test
    fun dragMovesPanelAndStaysInsidePlayerBounds() {
        gesture(200f, 30f, 260f, 90f)
        assertEquals(60, params().leftMargin)
        assertEquals(60, params().topMargin)
        assertEquals(400, params().width)
        assertEquals(300, params().height)

        gesture(200f, 30f, -800f, 900f)
        assertEquals(0, params().leftMargin)
        assertEquals(300, params().topMargin)
        assertEquals(400, params().width)
        assertEquals(300, params().height)
    }

    @Test
    fun rightEdgeResizesWidthIndependently() {
        gesture(395f, 150f, 475f, 150f)
        assertEquals(480, params().width)
        assertEquals(300, params().height)
        assertEquals(0, params().leftMargin)
        assertEquals(0, params().topMargin)
    }

    @Test
    fun bottomEdgeResizesHeightIndependently() {
        gesture(200f, 295f, 200f, 375f)
        assertEquals(400, params().width)
        assertEquals(380, params().height)
        assertEquals(0, params().leftMargin)
        assertEquals(0, params().topMargin)
    }

    @Test
    fun leftEdgeMovesLeftAndShrinksWidth() {
        gesture(5f, 150f, 55f, 150f)
        assertEquals(50, params().leftMargin)
        assertEquals(350, params().width)
        assertEquals(300, params().height)
    }

    @Test
    fun topEdgeMovesTopAndShrinksHeight() {
        gesture(200f, 5f, 200f, 45f)
        assertEquals(40, params().topMargin)
        assertEquals(260, params().height)
        assertEquals(400, params().width)
    }

    @Test
    fun resizeRespectsMinimumSize() {
        val minWidth = (220 * chat.resources.displayMetrics.density).roundToInt()
        gesture(395f, 150f, -500f, 150f)
        assertEquals(minWidth, params().width)
    }

    @Test
    fun reportsFinalGeometryForPersistence() {
        var reported: IntArray? = null
        chat.onFloatingBoundsChanged = { left, top, width, height, availableWidth, availableHeight ->
            reported = intArrayOf(left, top, width, height, availableWidth, availableHeight)
        }
        gesture(395f, 295f, 455f, 355f)
        assertArrayEquals(intArrayOf(0, 0, 460, 360, 1000, 600), reported)
    }

    @Test
    fun dockedChatIgnoresDragGestures() {
        chat.floating = false
        gesture(200f, 10f, 260f, 70f)
        assertEquals(0, params().leftMargin)
        assertEquals(0, params().topMargin)
        assertEquals(400, params().width)
        assertEquals(300, params().height)
    }
}
