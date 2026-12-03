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
        addView(message, LayoutParams(-2, -2).apply { marginStart = context.dp(9) })
    }

    fun show(container: FrameLayout, bottomInset: Int, palette: CalendarStyle, text: String, success: Boolean) {
        removeCallbacks(hide)
        animate().withEndAction(null).cancel()
        background = context.panel(palette, palette.surface, 13)
        badge.text = if (success) "✓" else "!"
        badge.setTextColor(palette.ink)
        badge.background = context.shape(if (success) palette.tileOne else palette.tileTwo, 9, palette.edge)
        message.text = text
        message.setTextColor(palette.ink)
        contentDescription = text
        if (parent == null) {
            val margin = context.dp(16)
            container.addView(this, FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply {
                setMargins(margin, 0, margin, bottomInset + margin)
            })
            alpha = 0f
            translationY = context.dp(20).toFloat()
        }
        if (ValueAnimator.areAnimatorsEnabled()) {
            animate().alpha(1f).translationY(0f).setDuration(240).setInterpolator(enter).start()
        } else {
            alpha = 1f
            translationY = 0f
        }
        val manager = context.getSystemService(AccessibilityManager::class.java)
        val timeout = if (Build.VERSION.SDK_INT >= 29) manager.getRecommendedTimeoutMillis(2600,
            AccessibilityManager.FLAG_CONTENT_TEXT or AccessibilityManager.FLAG_CONTENT_ICONS) else 2600
        postDelayed(hide, timeout.toLong())
    }

    fun clear() {
        removeCallbacks(hide)
        animate().withEndAction(null).cancel()
        (parent as? ViewGroup)?.removeView(this)
    }
}
