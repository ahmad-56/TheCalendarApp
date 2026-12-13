package com.peakcalendar.app

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.widget.ImageButton
import android.widget.LinearLayout

internal fun Context.journalIcon(style: CalendarStyle, icon: Int, label: Int, fill: Int, action: () -> Unit) =
    ImageButton(this).apply {
        setImageResource(icon)
        setColorFilter(style.ink)
        contentDescription = context.getString(label)
        tooltipText = contentDescription
        background = ripple(style, fill, style.controlRadius, style.edge)
        useAgendaPress()
        onCalendarClick(action)
    }

/** Keep text readable on light photographs without altering the saved image. */
internal fun Context.memoryOverlay(item: Memory, compact: Boolean): LinearLayout = stack().apply {
    background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
        intArrayOf(Color.TRANSPARENT, 0xBC000000.toInt(), 0xED000000.toInt()))
    val side = dp(if (compact) 14 else 18)
    setPadding(side, dp(if (compact) 34 else 52), side, side)
    gravity = Gravity.BOTTOM
    if (compact) importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
    addView(label(calendarDate(item.day, year = !compact), if (compact) 17 else 20, Color.WHITE, true).apply {
        id = if (compact) View.NO_ID else R.id.memory_date
        setShadowLayer(4f, 0f, 1f, Color.BLACK)
        if (android.os.Build.VERSION.SDK_INT >= 29) {
            breakStrategy = android.graphics.text.LineBreaker.BREAK_STRATEGY_BALANCED
        }
        maxLines = 2
        ellipsize = TextUtils.TruncateAt.END
    })
    if (item.caption.isNotBlank()) below(label(item.caption, if (compact) 14 else 16, Color.WHITE).apply {
        id = if (compact) View.NO_ID else R.id.memory_caption
        setShadowLayer(3f, 0f, 1f, Color.BLACK)
        maxLines = if (compact) 2 else 3
        ellipsize = TextUtils.TruncateAt.END
    }, 4)
}
