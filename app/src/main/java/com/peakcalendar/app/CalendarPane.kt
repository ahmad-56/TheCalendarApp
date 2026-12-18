package com.peakcalendar.app

import android.content.Context
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout

/** Outgoing content paints in the overlay, outside hit testing, focus and measurement. */
internal class CalendarPane(context: Context) : FrameLayout(context) {
    private var leaving: View? = null

    fun replace(next: View, direction: Int) {
        clearExit()
        val old = getChildAt(0)
        old?.animate()?.cancel()
        removeAllViews()
        addView(next, LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT)
        if (old == null || direction == 0 || !isLaidOut || !context.motionAllowed()) return

        val offset = context.dp(14) * direction.toFloat() *
            if (layoutDirection == LAYOUT_DIRECTION_RTL) -1 else 1
        val ease = DecelerateInterpolator()
        leaving = old
        overlay.add(old)
        old.animate().alpha(0f).translationX(-offset).setDuration(175).setInterpolator(ease)
            .withEndAction { if (leaving === old) clearExit() }.start()
        next.alpha = 0f
        next.translationX = offset
        next.animate().alpha(1f).translationX(0f).setDuration(175).setInterpolator(ease).start()
    }

    private fun clearExit() {
        val old = leaving ?: return
        leaving = null
        old.animate().cancel()
        overlay.remove(old)
    }

    override fun onDetachedFromWindow() {
        clearExit()
        super.onDetachedFromWindow()
    }
}

/** Wait for the selected section to expand, then scroll only the part outside the viewport. */
internal fun View.revealInCalendar(stillSelected: () -> Boolean) {
    val scroll = rootView.findViewById<android.widget.ScrollView>(R.id.calendar_scroll) ?: return
    val observer = scroll.viewTreeObserver
    observer.addOnPreDrawListener(object : android.view.ViewTreeObserver.OnPreDrawListener {
        override fun onPreDraw(): Boolean {
            if (observer.isAlive) observer.removeOnPreDrawListener(this)
            if (!isAttachedToWindow || !stillSelected()) return true
            val rect = android.graphics.Rect()
            getDrawingRect(rect)
            scroll.offsetDescendantRectToMyCoords(this@revealInCalendar, rect)
            val margin = context.dp(6)
            val first = (rect.top - margin).coerceAtLeast(0)
            val last = (rect.bottom + margin + scroll.paddingBottom - scroll.height).coerceIn(0, first)
            val y = scroll.scrollY.coerceIn(last, first)
            if (context.motionAllowed()) scroll.smoothScrollTo(0, y) else scroll.scrollTo(0, y)
            return true
        }
    })
    scroll.invalidate()
}
