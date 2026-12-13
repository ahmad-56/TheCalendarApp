package com.peakcalendar.app

import android.content.Context
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.widget.LinearLayout
import kotlin.math.abs

/** Intercept a deliberate sideways drag before its child can turn the release into a date tap. */
internal class CalendarSwipeLayout(context: Context, attrs: AttributeSet) : LinearLayout(context, attrs) {
    var swipe: (() -> Unit)? = null
    var journalOpen = false
    private val slop = ViewConfiguration.get(context).scaledTouchSlop
    private val edge = context.dp(24)
    private var x = 0f
    private var y = 0f
    private var tracking = false
    private var direction = 0

    override fun onInterceptTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                x = event.x
                y = event.y
                val page = findViewById<View>(if (journalOpen) R.id.journal_scroll else R.id.calendar_scroll)
                tracking = swipe != null && page.isShown && y >= page.top && y < page.bottom &&
                    x > edge && x < width - edge
                direction = if (journalOpen == (layoutDirection == LAYOUT_DIRECTION_LTR)) 1 else -1
            }
            MotionEvent.ACTION_MOVE -> if (tracking) {
                val dx = direction * (event.x - x)
                val dy = abs(event.y - y)
                if (dy > slop && dy >= abs(dx) || dx < -slop) tracking = false
                else if (dx > slop * 2 && dx > dy * 1.6f) return true
            }
            else -> tracking = false
        }
        return false
    }

    // The root handles drags only. Book and back buttons expose both actions to accessibility services.
    @android.annotation.SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!tracking) return super.onTouchEvent(event)
        when (event.actionMasked) {
            MotionEvent.ACTION_CANCEL, MotionEvent.ACTION_POINTER_DOWN -> tracking = false
            MotionEvent.ACTION_UP -> {
                tracking = false
                val distance = direction * (event.x - x)
                if (distance >= context.dp(64) && distance > abs(event.y - y) * 1.6f) {
                    calendarHaptic()
                    swipe?.invoke()
                }
            }
        }
        return true
    }
}
