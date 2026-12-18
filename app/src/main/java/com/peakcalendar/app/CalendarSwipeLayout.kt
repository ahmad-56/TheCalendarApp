package com.peakcalendar.app

import android.animation.ValueAnimator
import android.content.Context
import android.os.Build
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowInsets
import android.view.animation.PathInterpolator
import android.widget.LinearLayout
import kotlin.math.abs

/** Two live pages share one viewport. Position 0 is Calendar and position 1 is Journal. */
internal class CalendarSwipeLayout(context: Context, attrs: AttributeSet) : LinearLayout(context, attrs) {
    var swipe: (() -> Unit)? = null
    var prepareJournal: (() -> Unit)? = null
    var cancelPreview: (() -> Unit)? = null
    private val viewport by lazy { findViewById<View>(R.id.pages) }
    private val calendar by lazy { findViewById<View>(R.id.calendar_page) }
    private val journal by lazy { findViewById<View>(R.id.journal_page) }
    private val slop = ViewConfiguration.get(context).scaledTouchSlop
    private val edge = context.dp(24)
    private val pageGap = context.dp(6)
    private val curve = PathInterpolator(.19f, .83f, .26f, 1f)
    private var x = 0f
    private var y = 0f
    private var tracking = false
    private var dragging = false
    private var direction = 0
    private var onSecondPage = false
    private var position = 0f
    private var settle: ValueAnimator? = null
    private val destination get() = if (onSecondPage) 1f else 0f

    override fun onApplyWindowInsets(insets: WindowInsets): WindowInsets {
        if (Build.VERSION.SDK_INT < 30) return super.onApplyWindowInsets(insets)
        // The paper fills the window. Keep both pages, including the Now bar, inside the safe area.
        val bars = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout() or
            WindowInsets.Type.ime())
        val gesture = insets.getInsets(WindowInsets.Type.mandatorySystemGestures())
        setPadding(bars.left, bars.top, bars.right, maxOf(bars.bottom, gesture.bottom))
        return WindowInsets.CONSUMED
    }

    fun selectPage(second: Boolean, animate: Boolean) {
        tracking = false
        dragging = false
        onSecondPage = second
        calendar.importantForAccessibility = if (second) IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS else IMPORTANT_FOR_ACCESSIBILITY_AUTO
        journal.importantForAccessibility = if (second) IMPORTANT_FOR_ACCESSIBILITY_AUTO else IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        if (animate && viewport.isLaidOut && context.motionAllowed()) settlePage() else finish()
    }

    private fun moveTo(value: Float) {
        position = value
        val travel = (viewport.width + pageGap) * if (layoutDirection == LAYOUT_DIRECTION_RTL) -1f else 1f
        calendar.translationX = -value * travel
        journal.translationX = (1f - value) * travel
        calendar.alpha = 1f - .24f * value
        journal.alpha = .76f + .24f * value
    }

    private fun settlePage() {
        settle?.cancel()
        val remaining = abs(destination - position)
        if (remaining < .001f || !context.motionAllowed()) return finish()
        calendar.visibility = VISIBLE
        journal.visibility = VISIBLE
        moveTo(position)
        settle = ValueAnimator.ofFloat(position, destination).apply {
            duration = (140 + 170 * remaining).toLong()
            interpolator = curve
            addUpdateListener { animation ->
                moveTo(animation.animatedValue as Float)
                if (animation.animatedFraction >= 1f) finish()
            }
        }
        settle?.start()
    }

    private fun finish() {
        settle?.cancel()
        settle = null
        position = destination
        calendar.visibility = if (onSecondPage) GONE else VISIBLE
        journal.visibility = if (onSecondPage) VISIBLE else GONE
        calendar.translationX = 0f
        journal.translationX = 0f
        calendar.alpha = 1f
        journal.alpha = 1f
    }

    override fun onDetachedFromWindow() {
        finish()
        super.onDetachedFromWindow()
    }

    override fun onInterceptTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                if (settle != null) finish()
                x = event.x
                y = event.y
                tracking = swipe != null && y >= viewport.top && y < viewport.bottom &&
                    x > edge && x < width - edge
                direction = if (onSecondPage == (layoutDirection == LAYOUT_DIRECTION_LTR)) 1 else -1
            }
            MotionEvent.ACTION_MOVE -> if (tracking) return startDrag(event)
            else -> tracking = false
        }
        return false
    }

    private fun startDrag(event: MotionEvent): Boolean {
        val dx = direction * (event.x - x)
        val dy = abs(event.y - y)
        if ((dy > slop && dy >= abs(dx)) || dx < -slop) tracking = false
        if (!tracking || dx <= slop * 2 || dx <= dy * 1.6f) return false
        if (context.motionAllowed()) {
            dragging = true
            if (!onSecondPage) prepareJournal?.invoke()
            val incoming = if (onSecondPage) calendar else journal
            incoming.importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
            incoming.visibility = VISIBLE
            drag(dx)
        }
        return true
    }

    private fun drag(distance: Float) {
        val fraction = (distance / viewport.width.coerceAtLeast(1)).coerceIn(0f, 1f)
        moveTo(if (onSecondPage) 1f - fraction else fraction)
    }

    // The book and back controls offer the same actions without a gesture.
    @android.annotation.SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!tracking) return super.onTouchEvent(event)
        val distance = direction * (event.x - x)
        when (event.actionMasked) {
            // A swipe over blank paper may start on this layout without a child to intercept.
            MotionEvent.ACTION_MOVE -> if (dragging) drag(distance) else startDrag(event)
            MotionEvent.ACTION_CANCEL, MotionEvent.ACTION_POINTER_DOWN, MotionEvent.ACTION_UP -> {
                tracking = false
                val complete = event.actionMasked == MotionEvent.ACTION_UP &&
                    distance >= context.dp(64) && distance > abs(event.y - y) * 1.6f
                if (complete) {
                    calendarHaptic()
                    swipe?.invoke()
                } else if (dragging) {
                    if (!onSecondPage) cancelPreview?.invoke()
                    settlePage()
                }
                dragging = false
            }
        }
        return true
    }
}
