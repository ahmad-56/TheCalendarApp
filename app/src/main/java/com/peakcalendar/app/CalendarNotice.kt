package com.peakcalendar.app

import android.animation.ValueAnimator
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
    private val badge = context.label("", 17, 0, true)
    private val message = context.label("", 15, 0, true)
    private val undoButton = android.widget.Button(context).apply {
        setText(R.string.undo_delete)
        isAllCaps = false
        typeface = resources.getFont(R.font.dm_sans_medium)
        minWidth = context.dp(56)
        minimumHeight = context.dp(48)
        visibility = GONE
    }
    private val enter = PathInterpolator(.16f, 1f, .3f, 1f)
    private val exit = PathInterpolator(.4f, 0f, 1f, 1f)
    private val hide = Runnable {
        if (ValueAnimator.areAnimatorsEnabled()) {
            animate().alpha(0f).translationY(context.dp(10).toFloat())
                .setDuration(160).setInterpolator(exit).withEndAction(::clear).start()
        } else clear()
    }

    init {
        gravity = Gravity.CENTER_VERTICAL
        setPadding(context.dp(12), context.dp(9), context.dp(17), context.dp(12))
        accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
        badge.gravity = Gravity.CENTER
        badge.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        message.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        val badgeSize = context.dp((30 * resources.configuration.fontScale.coerceAtLeast(1f)).toInt())
        addView(badge, badgeSize, badgeSize)
        addView(message, LayoutParams(-2, -2, 1f).apply { marginStart = context.dp(9) })
        addView(undoButton, LayoutParams(-2, -2).apply { marginStart = context.dp(10) })
    }

    fun show(container: FrameLayout, bottomInset: Int, palette: CalendarStyle, text: String, success: Boolean, undo: (() -> Unit)? = null, deadline: Long? = null): Long {
        removeCallbacks(hide)
        animate().withEndAction(null).cancel()
        val fill = if (undo == null) palette.surface else if (palette.dark) 0xFF732C38.toInt() else 0xFFFFDAD6.toInt()
        val ink = if (undo == null) palette.ink else if (palette.dark) 0xFFFFF1EE.toInt() else 0xFF581B22.toInt()
        background = context.panel(palette, fill, palette.radius)
        undoButton.visibility = if (undo == null) GONE else VISIBLE
        if (undo == null) undoButton.setOnClickListener(null) else {
            undoButton.setTextColor(ink)
            undoButton.background = context.ripple(palette, fill, palette.controlRadius, ink)
            undoButton.onCalendarClick { clear(); undo() }
        }
        badge.text = if (success) "✓" else if (undo != null) "−" else "!"
        badge.setTextColor(palette.ink)
        badge.background = context.shape(if (success) palette.tileOne else palette.tileTwo, 9, palette.edge)
        message.text = text
        message.setTextColor(ink)
        contentDescription = text
        if (parent != null && parent !== container) (parent as ViewGroup).removeView(this)
        val parentWasEmpty = parent == null
        if (parentWasEmpty) {
            val margin = context.dp(16)
            container.addView(this, FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply {
                setMargins(margin, 0, margin, bottomInset + margin)
            })
        }
        if (parentWasEmpty || undo != null) {
            alpha = 0f
            translationY = context.dp(20).toFloat()
        }
        if (ValueAnimator.areAnimatorsEnabled()) {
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
        undoButton.setOnClickListener(null)
        removeCallbacks(hide)
        animate().withEndAction(null).cancel()
        (parent as? ViewGroup)?.removeView(this)
    }
}
