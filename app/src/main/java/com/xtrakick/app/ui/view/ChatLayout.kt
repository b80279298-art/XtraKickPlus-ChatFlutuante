package com.xtrakick.app.ui.view

import android.content.Context
import android.util.AttributeSet
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.widget.FrameLayout
import android.widget.RelativeLayout
import kotlin.math.abs
import kotlin.math.roundToInt

class ChatLayout : RelativeLayout {

    constructor(context: Context) : super(context)
    constructor(context: Context, attrs: AttributeSet) : super(context, attrs)
    constructor(context: Context, attrs: AttributeSet, defStyleAttr: Int) : super(context, attrs, defStyleAttr)

    var isPortrait = false

    /**
     * Floating mode: the panel overlays the player and can be moved and resized by touch.
     * When false the view behaves exactly as before (docked chat column).
     */
    var floating = false

    /**
     * Called at the end of a move/resize gesture with the final geometry, relative to the
     * parent's padded content area, so the caller can persist it.
     */
    var onFloatingBoundsChanged: ((left: Int, top: Int, width: Int, height: Int, availableWidth: Int, availableHeight: Int) -> Unit)? = null

    private val density = resources.displayMetrics.density
    private val edgeSlop = (16 * density).roundToInt()
    private val dragHandleHeight = (44 * density).roundToInt()
    private val minPanelWidth = (220 * density).roundToInt()
    private val minPanelHeight = (140 * density).roundToInt()
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop

    private var gesture = GESTURE_NONE
    private var activePointerId = -1
    private var downRawX = 0f
    private var downRawY = 0f
    private var startLeft = 0
    private var startTop = 0
    private var startWidth = 0
    private var startHeight = 0
    private var gestureMoved = false

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        if (floating) {
            super.onMeasure(widthMeasureSpec, heightMeasureSpec)
            return
        }
        if (isPortrait &&
            MeasureSpec.getMode(widthMeasureSpec) == MeasureSpec.EXACTLY &&
            MeasureSpec.getMode(heightMeasureSpec) == MeasureSpec.EXACTLY
        ) {
            val givenWidth = MeasureSpec.getSize(widthMeasureSpec)
            val givenHeight = MeasureSpec.getSize(heightMeasureSpec)
            val playerHeight = (givenWidth / (16f / 9f)).toInt()
            super.onMeasure(
                widthMeasureSpec,
                MeasureSpec.makeMeasureSpec(givenHeight - playerHeight, MeasureSpec.EXACTLY)
            )
            return
        }
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
        if (isPortrait) {
            val playerHeight = (measuredWidth / (16f / 9f)).toInt()
            super.onMeasure(
                widthMeasureSpec,
                MeasureSpec.makeMeasureSpec(measuredHeight - playerHeight, MeasureSpec.EXACTLY)
            )
        }
    }

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        if (!floating || visibility != View.VISIBLE) return super.onInterceptTouchEvent(ev)
        if (ev.actionMasked != MotionEvent.ACTION_DOWN) {
            return gesture != GESTURE_NONE
        }
        val candidate = gestureFor(ev.x, ev.y)
        if (candidate == GESTURE_NONE) return false
        gesture = candidate
        return true
    }

    override fun onTouchEvent(ev: MotionEvent): Boolean {
        if (!floating || gesture == GESTURE_NONE) return super.onTouchEvent(ev)
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                beginGesture(ev)
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                if (ev.getPointerId(0) != activePointerId) return true
                val dx = ev.rawX - downRawX
                val dy = ev.rawY - downRawY
                if (!dx.isFinite() || !dy.isFinite()) return true
                if (!gestureMoved && abs(dx) <= touchSlop && abs(dy) <= touchSlop) return true
                gestureMoved = true
                applyGesture(dx, dy)
                return true
            }
            MotionEvent.ACTION_UP -> {
                if (gestureMoved) notifyBoundsChanged() else performClick()
                resetGesture()
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                resetGesture()
                return true
            }
        }
        return true
    }

    override fun performClick(): Boolean {
        return super.performClick()
    }

    private fun gestureFor(x: Float, y: Float): Int {
        if (width <= 0 || height <= 0) return GESTURE_NONE
        val nearLeft = x <= edgeSlop
        val nearRight = x >= width - edgeSlop
        val nearTop = y <= edgeSlop
        val nearBottom = y >= height - edgeSlop
        var flags = GESTURE_NONE
        if (nearLeft) {
            flags = flags or RESIZE_LEFT
        } else if (nearRight) {
            flags = flags or RESIZE_RIGHT
        }
        if (nearTop) {
            flags = flags or RESIZE_TOP
        } else if (nearBottom) {
            flags = flags or RESIZE_BOTTOM
        }
        if (flags != GESTURE_NONE) return flags
        if (y <= dragHandleHeight) return MOVE
        return GESTURE_NONE
    }

    private fun beginGesture(ev: MotionEvent) {
        val lp = layoutParams as? FrameLayout.LayoutParams ?: return
        downRawX = ev.rawX
        downRawY = ev.rawY
        activePointerId = ev.getPointerId(0)
        startLeft = lp.leftMargin
        startTop = lp.topMargin
        startWidth = width
        startHeight = height
        gestureMoved = false
    }

    private fun applyGesture(dx: Float, dy: Float) {
        val lp = layoutParams as? FrameLayout.LayoutParams ?: return
        val (availableWidth, availableHeight) = availableSize()
        val minWidth = minPanelWidth.coerceAtMost(availableWidth)
        val minHeight = minPanelHeight.coerceAtMost(availableHeight)

        var left = startLeft
        var top = startTop
        var right = startLeft + startWidth
        var bottom = startTop + startHeight

        if (gesture and MOVE != 0) {
            left = (startLeft + dx).roundToInt().coerceIn(0, (availableWidth - startWidth).coerceAtLeast(0))
            top = (startTop + dy).roundToInt().coerceIn(0, (availableHeight - startHeight).coerceAtLeast(0))
            right = left + startWidth
            bottom = top + startHeight
        } else {
            if (gesture and RESIZE_LEFT != 0) {
                left = (startLeft + dx).roundToInt().coerceIn(0, (right - minWidth).coerceAtLeast(0))
            }
            if (gesture and RESIZE_RIGHT != 0) {
                right = (startLeft + startWidth + dx).roundToInt().coerceIn(left + minWidth, availableWidth)
            }
            if (gesture and RESIZE_TOP != 0) {
                top = (startTop + dy).roundToInt().coerceIn(0, (bottom - minHeight).coerceAtLeast(0))
            }
            if (gesture and RESIZE_BOTTOM != 0) {
                bottom = (startTop + startHeight + dy).roundToInt().coerceIn(top + minHeight, availableHeight)
            }
        }

        lp.gravity = Gravity.TOP or Gravity.START
        lp.leftMargin = left
        lp.topMargin = top
        lp.width = right - left
        lp.height = bottom - top
        layoutParams = lp
    }

    private fun notifyBoundsChanged() {
        val callback = onFloatingBoundsChanged ?: return
        val lp = layoutParams as? FrameLayout.LayoutParams ?: return
        val (availableWidth, availableHeight) = availableSize()
        callback(lp.leftMargin, lp.topMargin, lp.width, lp.height, availableWidth, availableHeight)
    }

    private fun availableSize(): Pair<Int, Int> {
        val parentView = parent as? View
        val availableWidth = ((parentView?.width ?: width) - (parentView?.paddingLeft ?: 0) - (parentView?.paddingRight ?: 0)).coerceAtLeast(1)
        val availableHeight = ((parentView?.height ?: height) - (parentView?.paddingTop ?: 0) - (parentView?.paddingBottom ?: 0)).coerceAtLeast(1)
        return availableWidth to availableHeight
    }

    private fun resetGesture() {
        gesture = GESTURE_NONE
        activePointerId = -1
        gestureMoved = false
    }

    private companion object {
        const val GESTURE_NONE = 0
        const val RESIZE_LEFT = 1
        const val RESIZE_RIGHT = 2
        const val RESIZE_TOP = 4
        const val RESIZE_BOTTOM = 8
        const val MOVE = 16
    }
}
