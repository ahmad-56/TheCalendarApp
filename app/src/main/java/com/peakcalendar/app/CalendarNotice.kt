package com.peakcalendar.app

import android.content.Context
import android.os.Build
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.accessibility.AccessibilityManager
import android.view.animation.PathInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout

/** One transient message per screen. A later message updates this same view. */
internal class CalendarNotice(context: Context) : LinearLayout(context) {
    private val badge = StatusBadge(context)
    private val scout = ScoutFace(context)
    private val message = context.label("", 14, 0, true)
    private val undoButton = android.widget.Button(context).apply {
        setText(R.string.undo_delete)
        isAllCaps = false
        typeface = resources.getFont(R.font.dm_sans_medium)
        minWidth = context.dp(48)
        minimumWidth = context.dp(48)
        textSize = 14f
        stateListAnimator = null
        setPadding(context.dp(6), 0, context.dp(6), 0)
        minimumHeight = context.dp(48)
        visibility = GONE
    }
    private val enter = PathInterpolator(.16f, 1f, .3f, 1f)
    private val exit = PathInterpolator(.4f, 0f, 1f, 1f)
    private val hide = Runnable {
        if (context.motionAllowed()) {
            animate().alpha(0f).translationY(context.dp(10).toFloat())
                .setDuration(160).setInterpolator(exit).withEndAction(::clear).start()
        } else clear()
    }

    init {
        gravity = Gravity.CENTER_VERTICAL
        setPadding(context.dp(12), context.dp(9), context.dp(17), context.dp(12))
        accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
        message.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        val badgeSize = context.dp(22)
        addView(scout, context.dp(30), context.dp(30))
        addView(message, LayoutParams(-2, -2, 1f).apply { marginStart = context.dp(6) })
        addView(badge, LayoutParams(badgeSize, badgeSize).apply { marginStart = context.dp(8) })
        addView(undoButton, LayoutParams(-2, -2).apply { marginStart = context.dp(6) })
    }

    fun show(container: FrameLayout, bottomInset: Int, palette: CalendarStyle, text: String, success: Boolean, undo: (() -> Unit)? = null, deadline: Long? = null, busy: Boolean = false, event: Boolean = false): Long {
        removeCallbacks(hide)
        animate().withEndAction(null).cancel()
        val fill = if (undo == null) palette.surface else if (palette.dark) 0xFF732C38.toInt() else 0xFFFFDAD6.toInt()
        val ink = if (undo == null) palette.ink else if (palette.dark) 0xFFFFF1EE.toInt() else 0xFF581B22.toInt()
        val pad = context.dp(if (event) 7 else 12)
        val vertical = context.dp(if (undo != null) 1 else 6)
        setPadding(pad, vertical, pad + context.dp(2), vertical + context.dp(2))
        background = context.panel(palette, fill, palette.radius, 2)
        scout.visibility = if (event) VISIBLE else GONE
        scout.happy = success
        badge.visibility = if (event && undo != null) GONE else VISIBLE
        undoButton.visibility = if (undo == null) GONE else VISIBLE
        if (undo == null) undoButton.setOnClickListener(null) else {
            undoButton.setTextColor(ink)
            undoButton.background = android.graphics.drawable.InsetDrawable(
                context.ripple(palette, fill, palette.controlRadius, ink), 0, context.dp(7), 0, context.dp(7))
            undoButton.onCalendarClick { clear(); undo() }
        }
        val replacing = parent === container
        val changed = !replacing || !message.text.contentEquals(text)
        badge.bind(palette, success, undo != null, changed && deadline == null, busy)
        badge.background = context.shape(if (success || busy) palette.tileOne else palette.tileTwo, 9, palette.edge)
        if (replacing) message.swapText(text) else message.text = text
        message.setTextColor(ink)
        contentDescription = text
        if (parent != null && parent !== container) (parent as ViewGroup).removeView(this)
        val parentWasEmpty = parent == null
        if (parentWasEmpty) {
            val margin = context.dp(16)
            container.addView(this, FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply {
                val inset = if (container.id == R.id.calendar_feedback) context.dp(6) else margin
                setMargins(margin, if (container.id == R.id.calendar_feedback) inset else 0, margin, bottomInset + inset)
            })
        }
        if (parentWasEmpty) {
            alpha = 0f
            translationY = context.dp(20).toFloat()
        }
        if (context.motionAllowed()) {
            animate().alpha(1f).translationY(0f).setDuration(240).setInterpolator(enter).start()
        } else {
            alpha = 1f
            translationY = 0f
        }
        val duration = if (undo != null) 7000 else if (success) 2600 else 4500
        val timeout = if (Build.VERSION.SDK_INT >= 29) {
            val manager = context.getSystemService(AccessibilityManager::class.java)
            val controls = if (undo == null) 0 else AccessibilityManager.FLAG_CONTENT_CONTROLS
            manager.getRecommendedTimeoutMillis(duration,
                AccessibilityManager.FLAG_CONTENT_TEXT or AccessibilityManager.FLAG_CONTENT_ICONS or controls)
        } else duration
        val now = android.os.SystemClock.elapsedRealtime()
        val expires = deadline ?: (now + timeout)
        postDelayed(hide, (expires - now).coerceAtLeast(0))
        return expires
    }

    fun clear() {
        badge.finish()
        message.animate().cancel()
        message.alpha = 1f
        message.translationY = 0f
        undoButton.setOnClickListener(null)
        removeCallbacks(hide)
        animate().withEndAction(null).cancel()
        (parent as? ViewGroup)?.removeView(this)
    }
}
